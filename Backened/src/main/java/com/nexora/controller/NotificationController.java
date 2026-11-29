package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.algorithm.CustomQueue;
import com.nexora.util.FeatureSupport;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class NotificationController {
    private final JdbcTemplate db;
    public NotificationController(JdbcTemplate db){this.db=db;}
    private List<Map<String,Object>> all(long student){return FeatureSupport.rows(db,"""
        SELECT id,type,title,message,related_entity_type relatedEntityType,related_entity_id relatedEntityId,
        channel,delivery_status deliveryStatus,is_read isRead,created_at createdAt
        FROM notifications WHERE student_id=? AND channel='IN_APP' ORDER BY created_at DESC
        """,student);}
    @GetMapping("/notifications")public ApiResponse<?> all(Authentication a,@RequestParam(defaultValue="false")boolean unreadOnly,
        @RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){
        var list=new ArrayList<>(all(FeatureSupport.student(a)));if(unreadOnly)list.removeIf(r->Boolean.TRUE.equals(r.get("isRead")));
        return ApiResponse.ok("Notifications",FeatureSupport.page(list,page,size));
    }
    @GetMapping("/notifications/unread-count")public ApiResponse<?> unread(Authentication a){
        var n=db.queryForObject("SELECT COUNT(*) FROM notifications WHERE student_id=? AND channel='IN_APP' AND is_read=0",Integer.class,FeatureSupport.student(a));
        return ApiResponse.ok("Unread count",Map.of("unreadCount",n==null?0:n));
    }
    @PatchMapping("/notifications/{id}/read")public ApiResponse<?> read(Authentication a,@PathVariable long id){
        long student=FeatureSupport.student(a);FeatureSupport.require(db,"notifications",student,id);
        db.update("UPDATE notifications SET is_read=1 WHERE student_id=? AND id=?",student,id);
        return ApiResponse.ok("Notification read",null);
    }
    @PostMapping("/notifications/read-all")public ApiResponse<?> readAll(Authentication a){
        db.update("UPDATE notifications SET is_read=1 WHERE student_id=? AND channel='IN_APP'",FeatureSupport.student(a));
        return ApiResponse.ok("Notifications read",null);
    }
    @DeleteMapping("/notifications/{id}")public ApiResponse<?> remove(Authentication a,@PathVariable long id){
        long student=FeatureSupport.student(a);FeatureSupport.require(db,"notifications",student,id);
        db.update("DELETE FROM notifications WHERE id=? AND student_id=?",id,student);
        return ApiResponse.ok("Notification deleted",null);
    }
}

@Component
class NotificationJob {
    private final JdbcTemplate db;
    NotificationJob(JdbcTemplate db){this.db=db;}
    private record PendingNotification(Map<String,Object> row, String type, String heading, String entity) {}

    @Scheduled(fixedDelay=900000,initialDelay=30000)
    public void refresh(){
        Timestamp now=Timestamp.from(Instant.now());
        Timestamp until=Timestamp.from(Instant.now().plus(Duration.ofHours(24)));

        // Store discovered reminders in our custom linked-list queue.
        CustomQueue<PendingNotification> pending=new CustomQueue<>();

        var assignments=FeatureSupport.rows(db,"""
            SELECT student_id studentId,id,title,due_at dueAt FROM assignments
            WHERE status<>'COMPLETED' AND due_at BETWEEN ? AND ?
            ORDER BY due_at, id
            """,now,until);
        enqueueAll(pending,assignments,"ASSIGNMENT_DUE","Assignment due","ASSIGNMENT");

        var overdue=FeatureSupport.rows(db,"""
            SELECT student_id studentId,id,title,due_at dueAt FROM assignments
            WHERE status<>'COMPLETED' AND due_at < ?
            ORDER BY due_at, id
            """,now);
        enqueueAll(pending,overdue,"ASSIGNMENT_OVERDUE","Assignment overdue","ASSIGNMENT");

        var tasks=FeatureSupport.rows(db,"""
            SELECT student_id studentId,id,title,due_at dueAt FROM personal_tasks
            WHERE status<>'COMPLETED' AND due_at BETWEEN ? AND ?
            ORDER BY due_at, id
            """,now,until);
        enqueueAll(pending,tasks,"TASK_REMINDER","Task reminder","PERSONAL_TASK");

        var quizzes=FeatureSupport.rows(db,"""
            SELECT student_id studentId,id,title,COALESCE(scheduled_at,deadline_at) dueAt FROM quizzes
            WHERE is_completed=0 AND COALESCE(scheduled_at,deadline_at) BETWEEN ? AND ?
            ORDER BY dueAt, id
            """,now,until);
        enqueueAll(pending,quizzes,"QUIZ_UPCOMING","Upcoming quiz","QUIZ");

        // Dequeue in the same order as enqueue: First In, First Out (FIFO).
        while(!pending.isEmpty()){
            PendingNotification next=pending.dequeue();
            notify(next.row(),now,next.type(),next.heading(),next.entity());
        }
    }

    private void enqueueAll(CustomQueue<PendingNotification> queue,
                            List<Map<String,Object>> rows,String type,String heading,String entity){
        for(Map<String,Object> row:rows){
            queue.enqueue(new PendingNotification(row,type,heading,entity));
        }
    }
    private void notify(Map<String,Object> row,Timestamp now,String type,String heading,String entity){
        long student=((Number)row.get("studentId")).longValue(),id=((Number)row.get("id")).longValue();
        String date=LocalDate.now(ZoneOffset.UTC).toString();
        String key=type.equals("ASSIGNMENT_OVERDUE") ? type+":"+id : type+":"+id+":"+date;
        db.update("""
            INSERT IGNORE INTO notifications(student_id,type,title,message,related_entity_type,related_entity_id,
              channel,delivery_status,dedupe_key,scheduled_for,sent_at)
            VALUES(?,?,?,?,?,?,'IN_APP','SENT',?,?,?)
            """,student,type,heading,row.get("title")+" — "+row.get("dueAt"),entity,id,key,now,now);
    }
}
