package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import java.math.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class QuizController {
    private final JdbcTemplate db;
    public QuizController(JdbcTemplate db){this.db=db;}
    public record QuizInput(Long courseId,String title,String scheduledAt,String deadlineAt,BigDecimal marksObtained,BigDecimal totalMarks,Integer attemptNumber,String notes) {}
    public record QuizCompletionInput(Boolean completed) {}
    private void check(QuizInput v,long student){
        if(v.courseId()==null)throw FeatureSupport.bad("Course required");
        FeatureSupport.require(db,"courses",student,v.courseId());
        FeatureSupport.value(v.title(),"Title",200);
        FeatureSupport.stamp(v.scheduledAt());FeatureSupport.stamp(v.deadlineAt());
        if(v.attemptNumber()!=null&&v.attemptNumber()<1)throw FeatureSupport.bad("Attempt must be >=1");
        if((v.marksObtained()==null)!=(v.totalMarks()==null))throw FeatureSupport.bad("Provide both marks or neither");
        if(v.marksObtained()!=null&&(v.totalMarks().signum()<=0||v.marksObtained().signum()<0||v.marksObtained().compareTo(v.totalMarks())>0))throw FeatureSupport.bad("Invalid marks");
        if(v.notes()!=null&&v.notes().length()>500)throw FeatureSupport.bad("Notes too long");
    }
    private Map<String,Object> normalize(Map<String,Object> r){
        if(r.get("totalMarks")!=null&&((BigDecimal)r.get("totalMarks")).signum()>0){
            r.put("percentage",((BigDecimal)r.get("marksObtained")).multiply(BigDecimal.valueOf(100)).divide((BigDecimal)r.get("totalMarks"),2,RoundingMode.HALF_UP));
        }else r.put("percentage",null);
        return r;
    }
    private String select(){return """
        SELECT q.id,q.course_id courseId,c.course_code courseCode,q.title,q.scheduled_at scheduledAt,q.deadline_at deadlineAt,
        q.marks_obtained marksObtained,q.total_marks totalMarks,q.attempt_number attemptNumber,q.notes,q.source,q.is_manually_edited isManuallyEdited,
        q.is_completed isCompleted
        FROM quizzes q JOIN courses c ON c.id=q.course_id AND c.student_id=q.student_id
        WHERE q.student_id=?
        """;}
    private Map<String,Object> one(long student,long id){return normalize(FeatureSupport.first(db,select()+" AND q.id=?",student,id));}
    @GetMapping("/quizzes")public ApiResponse<?> all(Authentication a,@RequestParam(required=false)Long courseId,
         @RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size){
        long student=FeatureSupport.student(a);if(courseId!=null)FeatureSupport.require(db,"courses",student,courseId);
        String sql=select()+(courseId==null?"":" AND q.course_id=?")+" ORDER BY q.scheduled_at ASC,q.id DESC";
        List<Map<String,Object>> rows=new ArrayList<>(courseId==null?FeatureSupport.rows(db,sql,student):FeatureSupport.rows(db,sql,student,courseId));
        rows.forEach(this::normalize);return ApiResponse.ok("Quizzes",FeatureSupport.page(rows,page,size));
    }
    @GetMapping("/quizzes/{id}")public ApiResponse<?> one(Authentication a,@PathVariable long id){return ApiResponse.ok("Quiz",one(FeatureSupport.student(a),id));}
    @PostMapping("/quizzes") @Transactional public ResponseEntity<?> create(Authentication a,@RequestBody QuizInput v){
        long student=FeatureSupport.student(a);check(v,student);
        long id=FeatureSupport.insert(db,"""
            INSERT INTO quizzes(student_id,course_id,title,scheduled_at,deadline_at,marks_obtained,total_marks,attempt_number,notes,source)
            VALUES(?,?,?,?,?,?,?,?,?,'MANUAL')
            """,student,v.courseId(),v.title().trim(),FeatureSupport.stamp(v.scheduledAt()),FeatureSupport.stamp(v.deadlineAt()),v.marksObtained(),v.totalMarks(),v.attemptNumber()==null?1:v.attemptNumber(),v.notes());
        return ResponseEntity.status(201).body(ApiResponse.ok("Quiz created",one(student,id)));
    }
    @PutMapping("/quizzes/{id}")@Transactional public ApiResponse<?> update(Authentication a,@PathVariable long id,@RequestBody QuizInput v){
        long student=FeatureSupport.student(a);var old=one(student,id);if(!"MANUAL".equals(old.get("source")))throw FeatureSupport.rule("Imported quizzes are read-only");check(v,student);
        db.update("""
            UPDATE quizzes SET course_id=?,title=?,scheduled_at=?,deadline_at=?,marks_obtained=?,total_marks=?,attempt_number=?,notes=?,is_manually_edited=1
            WHERE id=? AND student_id=?
            """,v.courseId(),v.title().trim(),FeatureSupport.stamp(v.scheduledAt()),FeatureSupport.stamp(v.deadlineAt()),v.marksObtained(),v.totalMarks(),v.attemptNumber()==null?1:v.attemptNumber(),v.notes(),id,student);
        return ApiResponse.ok("Quiz updated",one(student,id));
    }
    @PatchMapping("/quizzes/{id}/completion") @Transactional
    public ApiResponse<?> markCompletion(Authentication a,@PathVariable long id,@RequestBody QuizCompletionInput request){
        long student=FeatureSupport.student(a);
        one(student,id); // Checks ownership; never expose other students' quizzes.
        if(request==null||request.completed()==null)throw FeatureSupport.bad("completed must be true or false");
        db.update("UPDATE quizzes SET is_completed=?,is_manually_edited=1 WHERE id=? AND student_id=?",
                request.completed()?1:0,id,student);
        return ApiResponse.ok(request.completed()?"Quiz completed":"Quiz reopened",one(student,id));
    }
    @DeleteMapping("/quizzes/{id}")@Transactional public ApiResponse<?> remove(Authentication a,@PathVariable long id){
        long student=FeatureSupport.student(a);if(!"MANUAL".equals(one(student,id).get("source")))throw FeatureSupport.rule("Imported quizzes cannot be deleted");
        db.update("DELETE FROM quizzes WHERE id=? AND student_id=?",id,student);return ApiResponse.ok("Quiz deleted",null);
    }
}
