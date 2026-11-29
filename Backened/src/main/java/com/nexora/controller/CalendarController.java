package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class CalendarController {
    private final JdbcTemplate db;
    public CalendarController(JdbcTemplate db){this.db=db;}
    private List<Map<String,Object>> events(long student,Instant from,Instant to){
        List<Map<String,Object>> events=new ArrayList<>();
        var assignments=FeatureSupport.rows(db,"""
            SELECT a.id,a.title,a.course_id courseId,c.course_code courseCode,a.due_at dueAt,a.status,a.importance
            FROM assignments a JOIN courses c ON c.id=a.course_id AND c.student_id=a.student_id
            WHERE a.student_id=? AND a.due_at IS NOT NULL
            """,student);
        for(var r:assignments)add(events,"ASSIGNMENT",r,"dueAt",from,to);
        var tasks=FeatureSupport.rows(db,"""
            SELECT id,title,due_at dueAt,status,importance FROM personal_tasks WHERE student_id=? AND due_at IS NOT NULL
            """,student);
        for(var r:tasks)add(events,"PERSONAL_TASK",r,"dueAt",from,to);
        var quizzes=FeatureSupport.rows(db,"""
            SELECT q.id,q.title,q.course_id courseId,c.course_code courseCode,
                COALESCE(q.scheduled_at,q.deadline_at) dueAt
            FROM quizzes q JOIN courses c ON c.id=q.course_id AND c.student_id=q.student_id
            WHERE q.student_id=? AND (q.scheduled_at IS NOT NULL OR q.deadline_at IS NOT NULL)
            """,student);
        for(var r:quizzes)add(events,"QUIZ",r,"dueAt",from,to);
        events.sort(Comparator.comparing(r->(String)r.get("startAt")));
        return events;
    }
    private void add(List<Map<String,Object>> dest,String type,Map<String,Object> row,String dateKey,Instant from,Instant to){
        String dt=(String)row.get(dateKey);if(dt==null)return;
        Instant at=Instant.parse(dt);if(at.isBefore(from)||at.isAfter(to))return;
        Map<String,Object> event=new LinkedHashMap<>();event.put("eventType",type);event.put("sourceId",row.get("id"));
        event.put("title",row.get("title"));event.put("courseId",row.get("courseId"));event.put("courseCode",row.get("courseCode"));
        event.put("startAt",dt);event.put("allDay",false);event.put("status",row.get("status"));event.put("importance",row.get("importance"));
        event.put("effectiveStatus",type.equals("QUIZ")?null:FeatureSupport.status((String)row.get("status"),dt));dest.add(event);
    }
    @GetMapping("/calendar/events")public ApiResponse<?> list(Authentication a,@RequestParam LocalDate from,@RequestParam LocalDate to,
        @RequestParam(required=false)String types){
        if(to.isBefore(from)||to.isAfter(from.plusYears(2)))throw FeatureSupport.bad("Invalid date range");
        ZoneId tz=ZoneId.of("Asia/Karachi");
        var list=events(FeatureSupport.student(a),from.atStartOfDay(tz).toInstant(),to.plusDays(1).atStartOfDay(tz).toInstant().minusNanos(1));
        if(types!=null&&!types.isBlank()){Set<String> allowed=Set.of(types.split(","));list.removeIf(e->!allowed.contains(e.get("eventType")));}
        return ApiResponse.ok("Calendar events",list);
    }
    @GetMapping("/calendar/upcoming")public ApiResponse<?> upcoming(Authentication a,@RequestParam(defaultValue="7")int days){
        if(days<1||days>60)throw FeatureSupport.bad("Days must be 1..60");
        Instant now=Instant.now();return ApiResponse.ok("Upcoming events",events(FeatureSupport.student(a),now,now.plus(Duration.ofDays(days))));
    }
}
