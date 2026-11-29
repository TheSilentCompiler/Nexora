package com.nexora.controller;

import com.nexora.service.TaskPriorityService;
import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class WorkController {
    private final JdbcTemplate db;
    public WorkController(JdbcTemplate db){this.db=db;}
    public record WorkInput(Long courseId,String title,String description,String dueAt,String importance,String status){}
    public record ChangeInput(String status,String importance){}
    private static String table(boolean assignment){return assignment?"assignments":"personal_tasks";}
    private static String kind(boolean assignment){return assignment?"ASSIGNMENT":"PERSONAL_TASK";}
    private Map<String,Object> item(long student,long id, boolean assignment){
        String sql=assignment?"""
            SELECT w.id,w.course_id courseId,c.course_code courseCode,w.title,w.description,w.due_at dueAt,
            w.importance,w.status,w.completed_at completedAt,w.created_at createdAt,w.source,w.is_manually_edited isManuallyEdited
            FROM assignments w JOIN courses c ON c.id=w.course_id AND c.student_id=w.student_id WHERE w.student_id=? AND w.id=?
            """:"""
            SELECT w.id,w.title,w.description,w.due_at dueAt,w.importance,w.status,w.completed_at completedAt,w.created_at createdAt
            FROM personal_tasks w WHERE w.student_id=? AND w.id=?
            """;
        var result=FeatureSupport.first(db,sql,student,id);
        result.put("effectiveStatus",FeatureSupport.status((String)result.get("status"),(String)result.get("dueAt")));
        return result;
    }
    private void check(WorkInput v,boolean assignment,long student){
        FeatureSupport.value(v.title(),"Title",200);
        if(v.description()!=null && v.description().length()>10000)throw FeatureSupport.bad("Description too long");
        if(assignment){if(v.courseId()==null)throw FeatureSupport.bad("Assignment course required");FeatureSupport.require(db,"courses",student,v.courseId());}
        FeatureSupport.choice(v.importance(),"MEDIUM","LOW","MEDIUM","HIGH","CRITICAL");
        FeatureSupport.choice(v.status(),"PENDING","PENDING","IN_PROGRESS","COMPLETED");
        FeatureSupport.stamp(v.dueAt());
    }
    private List<Map<String,Object>> raw(long student,boolean assignment){
        String sql=assignment?"""
            SELECT w.id,w.course_id courseId,c.course_code courseCode,w.title,w.description,w.due_at dueAt,
                w.importance,w.status,w.completed_at completedAt,w.created_at createdAt,w.source,w.is_manually_edited isManuallyEdited
            FROM assignments w JOIN courses c ON c.id=w.course_id AND c.student_id=w.student_id WHERE w.student_id=? ORDER BY w.created_at DESC
            """:"""
            SELECT w.id,w.title,w.description,w.due_at dueAt,w.importance,w.status,w.completed_at completedAt,w.created_at createdAt
            FROM personal_tasks w WHERE w.student_id=? ORDER BY w.created_at DESC
            """;
        var result=new ArrayList<>(FeatureSupport.rows(db,sql,student));
        for(var row:result) row.put("effectiveStatus",FeatureSupport.status((String)row.get("status"),(String)row.get("dueAt")));
        return result;
    }
    private ApiResponse<?> list(Authentication a, boolean assignment,String status,int page,int size){
        var rows=raw(FeatureSupport.student(a),assignment);
        if(status!=null && !status.isBlank())rows.removeIf(item->!status.equals(item.get("effectiveStatus")) && !status.equals(item.get("status")));
        return ApiResponse.ok("Work items",FeatureSupport.page(rows,page,size));
    }
    @GetMapping("/assignments") public ApiResponse<?> assignments(Authentication a,@RequestParam(required=false) String status,
      @RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return list(a,true,status,page,size);}
    @GetMapping("/personal-tasks") public ApiResponse<?> tasks(Authentication a,@RequestParam(required=false)String status,
      @RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){return list(a,false,status,page,size);}
    @GetMapping("/assignments/{id}")public ApiResponse<?> assignment(Authentication a,@PathVariable long id){return ApiResponse.ok("Assignment",item(FeatureSupport.student(a),id,true));}
    @GetMapping("/personal-tasks/{id}")public ApiResponse<?> task(Authentication a,@PathVariable long id){return ApiResponse.ok("Task",item(FeatureSupport.student(a),id,false));}
    @Transactional private Map<String,Object> create(long student,WorkInput v,boolean assignment){
        check(v,assignment,student);
        String importance=FeatureSupport.choice(v.importance(),"MEDIUM","LOW","MEDIUM","HIGH","CRITICAL");
        String status=FeatureSupport.choice(v.status(),"PENDING","PENDING","IN_PROGRESS","COMPLETED");
        long id;
        if(assignment){id=FeatureSupport.insert(db,"""
           INSERT INTO assignments(student_id,course_id,title,description,due_at,importance,status,completed_at,source)
           VALUES(?,?,?,?,?,?,?,?,'MANUAL')
           """,student,v.courseId(),v.title().trim(),v.description(),FeatureSupport.stamp(v.dueAt()),importance,status,
            status.equals("COMPLETED")?Timestamp.from(Instant.now()):null);
        }else{id=FeatureSupport.insert(db,"""
           INSERT INTO personal_tasks(student_id,title,description,due_at,importance,status,completed_at)
           VALUES(?,?,?,?,?,?,?)
           """,student,v.title().trim(),v.description(),FeatureSupport.stamp(v.dueAt()),importance,status,
           status.equals("COMPLETED")?Timestamp.from(Instant.now()):null);}
        return item(student,id,assignment);
    }
    @PostMapping("/assignments") @Transactional public ResponseEntity<?> createAssignment(Authentication a,@RequestBody WorkInput v){return ResponseEntity.status(201).body(ApiResponse.ok("Assignment created",create(FeatureSupport.student(a),v,true)));}
    @PostMapping("/personal-tasks") @Transactional public ResponseEntity<?> createTask(Authentication a,@RequestBody WorkInput v){return ResponseEntity.status(201).body(ApiResponse.ok("Personal task created",create(FeatureSupport.student(a),v,false)));}
    @Transactional private Map<String,Object> update(long student,long id,WorkInput v,boolean assignment){
        var prior=item(student,id,assignment);
        if(assignment && !"MANUAL".equals(prior.get("source")))throw FeatureSupport.rule("Imported assignments cannot be changed this way");
        check(v,assignment,student);
        String status=FeatureSupport.choice(v.status(),"PENDING","PENDING","IN_PROGRESS","COMPLETED");
        String imp=FeatureSupport.choice(v.importance(),"MEDIUM","LOW","MEDIUM","HIGH","CRITICAL");
        Object completed=status.equals("COMPLETED")?(prior.get("completedAt")==null?Timestamp.from(Instant.now()):FeatureSupport.stamp((String)prior.get("completedAt"))):null;
        if(assignment) db.update("UPDATE assignments SET course_id=?,title=?,description=?,due_at=?,importance=?,status=?,completed_at=?,is_manually_edited=1 WHERE id=? AND student_id=?",
            v.courseId(),v.title().trim(),v.description(),FeatureSupport.stamp(v.dueAt()),imp,status,completed,id,student);
        else db.update("UPDATE personal_tasks SET title=?,description=?,due_at=?,importance=?,status=?,completed_at=? WHERE id=? AND student_id=?",
            v.title().trim(),v.description(),FeatureSupport.stamp(v.dueAt()),imp,status,completed,id,student);
        return item(student,id,assignment);
    }
    @PutMapping("/assignments/{id}") public ApiResponse<?> editAssignment(Authentication a,@PathVariable long id,@RequestBody WorkInput v){return ApiResponse.ok("Assignment updated",update(FeatureSupport.student(a),id,v,true));}
    @PutMapping("/personal-tasks/{id}") public ApiResponse<?> editTask(Authentication a,@PathVariable long id,@RequestBody WorkInput v){return ApiResponse.ok("Task updated",update(FeatureSupport.student(a),id,v,false));}
    @Transactional private void remove(long student,long id,boolean assignment){
        var prior=item(student,id,assignment);
        if(assignment && !"MANUAL".equals(prior.get("source")))throw FeatureSupport.rule("Imported assignments cannot be deleted");
        db.update("DELETE FROM "+table(assignment)+" WHERE id=? AND student_id=?",id,student);
    }
    @DeleteMapping("/assignments/{id}")public ApiResponse<?> removeAssignment(Authentication a,@PathVariable long id){remove(FeatureSupport.student(a),id,true);return ApiResponse.ok("Assignment deleted",null);}
    @DeleteMapping("/personal-tasks/{id}")public ApiResponse<?> removeTask(Authentication a,@PathVariable long id){remove(FeatureSupport.student(a),id,false);return ApiResponse.ok("Task deleted",null);}
    @Transactional private Map<String,Object> change(long student,long id,boolean assignment,ChangeInput v,boolean importanceOnly){
        var old=item(student,id,assignment);
        if(importanceOnly){String imp=FeatureSupport.choice(v.importance(),"","LOW","MEDIUM","HIGH","CRITICAL");
            db.update("UPDATE "+table(assignment)+" SET importance=? WHERE id=? AND student_id=?",imp,id,student);}
        else{String status=FeatureSupport.choice(v.status(),"","PENDING","IN_PROGRESS","COMPLETED");
            Object completed=status.equals("COMPLETED")?(old.get("completedAt")==null?Timestamp.from(Instant.now()):FeatureSupport.stamp((String)old.get("completedAt"))):null;
            db.update("UPDATE "+table(assignment)+" SET status=?,completed_at=? WHERE id=? AND student_id=?",status,completed,id,student);}
        return item(student,id,assignment);
    }
    @PatchMapping("/assignments/{id}/status")public ApiResponse<?> statusAssignment(Authentication a,@PathVariable long id,@RequestBody ChangeInput v){return ApiResponse.ok("Status updated",change(FeatureSupport.student(a),id,true,v,false));}
    @PatchMapping("/personal-tasks/{id}/status")public ApiResponse<?> statusTask(Authentication a,@PathVariable long id,@RequestBody ChangeInput v){return ApiResponse.ok("Status updated",change(FeatureSupport.student(a),id,false,v,false));}
    @PatchMapping("/scheduler/items/{type}/{id}/importance")public ApiResponse<?> importance(Authentication a,@PathVariable String type,@PathVariable long id,@RequestBody ChangeInput v){
        if(!"ASSIGNMENT".equals(type)&&!"PERSONAL_TASK".equals(type))throw FeatureSupport.bad("Invalid type");
        return ApiResponse.ok("Importance updated",change(FeatureSupport.student(a),id,type.equals("ASSIGNMENT"),v,true));
    }
    public List<Map<String,Object>> queue(long student,int limit){
        if(limit<1||limit>1000)throw FeatureSupport.bad("Limit must be 1..1000");
        List<Map<String,Object>> candidates=new ArrayList<>();
        for(boolean assignment:new boolean[]{true,false}) for(var item:raw(student,assignment)) {
            if("COMPLETED".equals(item.get("status")))continue;
            Map<String,Object> r=new LinkedHashMap<>(item);
            r.put("type",kind(assignment));r.put("urgencyBucket",FeatureSupport.bucket((String)item.get("dueAt")));
            r.put("priorityScore",FeatureSupport.score((String)item.get("importance"),(String)item.get("dueAt")));
            candidates.add(r);
        }
        return new TaskPriorityService().order(candidates,limit);
    }
    @GetMapping("/scheduler/queue")public ApiResponse<?> scheduler(Authentication a,@RequestParam(defaultValue="50")int limit){return ApiResponse.ok("Priority queue",queue(FeatureSupport.student(a),limit));}
    @GetMapping("/scheduler/next")public ApiResponse<?> next(Authentication a){var list=queue(FeatureSupport.student(a),1);return ApiResponse.ok("Next item",list.isEmpty()?null:list.getFirst());}
}
