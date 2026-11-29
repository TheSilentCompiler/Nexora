package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.exception.ApiException;
import com.nexora.util.FeatureSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class AssessmentController {
    private final JdbcTemplate db;
    public AssessmentController(JdbcTemplate db) { this.db = db; }
    public record AssessmentInput(
        @NotBlank @Size(max=150) String title,
        @NotNull String category,
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal weightPercent,
        @DecimalMin("0.0") BigDecimal marksObtained,
        @NotNull @DecimalMin(value="0.0", inclusive=false) BigDecimal totalMarks
    ) {}
    private long student(Authentication auth) { return Long.parseLong(auth.getName()); }
    private ApiException missing() { return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Assessment or course not found"); }
    private void requireCourse(long sid,long cid) {
        Integer count=db.queryForObject("SELECT COUNT(*) FROM courses WHERE id=? AND student_id=?",Integer.class,cid,sid);
        if(count==null || count==0) throw missing();
    }
    private void requireItem(long sid,long id) {
        Integer count=db.queryForObject("SELECT COUNT(*) FROM assessment_items a JOIN courses c ON a.course_id=c.id WHERE a.id=? AND c.student_id=?",Integer.class,id,sid);
        if(count==null || count==0)throw missing();
    }
    private void validate(AssessmentInput in) {
        if(!Set.of("ASSIGNMENT","QUIZ","MIDTERM","FINAL","PROJECT","LAB","OTHER").contains(in.category()))
            throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","Invalid assessment category");
        if(in.marksObtained()!=null && in.marksObtained().compareTo(in.totalMarks())>0)
            throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","Marks obtained cannot exceed total marks");
    }
    private Map<String,Object> item(long sid,long id) {
        requireItem(sid,id);
        return db.queryForMap("""
            SELECT a.id, a.course_id AS courseId, a.title, a.category,
                   a.weight_percent AS weightPercent, a.marks_obtained AS marksObtained,
                   a.total_marks AS totalMarks
              FROM assessment_items a JOIN courses c ON c.id=a.course_id
             WHERE a.id=? AND c.student_id=?
            """,id,sid);
    }
    @GetMapping("/courses/{courseId}/assessment-items")
    public ApiResponse<?> list(Authentication auth,@PathVariable long courseId){
        long sid=student(auth);requireCourse(sid,courseId);
        return ApiResponse.ok("Assessment items",db.queryForList("""
            SELECT a.id,a.course_id AS courseId,a.title,a.category,
                   a.weight_percent AS weightPercent,a.marks_obtained AS marksObtained,
                   a.total_marks AS totalMarks
              FROM assessment_items a WHERE a.course_id=? ORDER BY a.id DESC
            """,courseId));
    }
    @PostMapping("/courses/{courseId}/assessment-items")
    @Transactional
    public ResponseEntity<?> create(Authentication auth,@PathVariable long courseId,@Valid @RequestBody AssessmentInput in){
        long sid=student(auth);requireCourse(sid,courseId);validate(in);
        long id=FeatureSupport.insert(db,
            "INSERT INTO assessment_items(course_id,title,category,weight_percent,marks_obtained,total_marks) VALUES(?,?,?,?,?,?)",
            courseId,in.title().trim(),in.category(),in.weightPercent(),in.marksObtained(),in.totalMarks());
        return ResponseEntity.status(201).body(ApiResponse.ok("Assessment created",item(sid,id)));
    }
    @PutMapping("/assessment-items/{id}")
    @Transactional
    public ApiResponse<?> update(Authentication auth,@PathVariable long id,@Valid @RequestBody AssessmentInput in){
        long sid=student(auth);requireItem(sid,id);validate(in);
        db.update("UPDATE assessment_items SET title=?,category=?,weight_percent=?,marks_obtained=?,total_marks=? WHERE id=?",
            in.title().trim(),in.category(),in.weightPercent(),in.marksObtained(),in.totalMarks(),id);
        return ApiResponse.ok("Assessment updated",item(sid,id));
    }
    @DeleteMapping("/assessment-items/{id}")
    @Transactional
    public ApiResponse<?> delete(Authentication auth,@PathVariable long id){
        requireItem(student(auth),id);
        db.update("DELETE FROM assessment_items WHERE id=?",id);
        return ApiResponse.ok("Assessment deleted",null);
    }
}
