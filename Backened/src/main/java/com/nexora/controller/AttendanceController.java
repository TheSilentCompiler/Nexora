package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import com.nexora.service.AttendanceUndoStack;
import com.nexora.service.AttendanceCalculator;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import java.time.*;
import java.util.*;
import java.math.*;

@RestController
@RequestMapping("/api/v1")
public class AttendanceController {
    private final JdbcTemplate db;
    private final AttendanceUndoStack history;
    private final AttendanceCalculator calculator = new AttendanceCalculator();
    public AttendanceController(JdbcTemplate db, AttendanceUndoStack history) {
        this.db = db;
        this.history = history;
    }
    public record Entry(Long courseId, LocalDate sessionDate, Integer sessionNumber, String status,String note) {}
    private void validate(Entry v) {
        if(v.courseId()==null || v.sessionDate()==null) throw FeatureSupport.bad("Course and session date required");
        if(v.sessionNumber()!=null && v.sessionNumber()<1) throw FeatureSupport.bad("Session number must be positive");
        FeatureSupport.choice(v.status(),"", "PRESENT","ABSENT","LATE","EXCUSED");
        if(v.note()!=null && v.note().length()>255) throw FeatureSupport.bad("Note too long");
    }
    private Map<String,Object> one(long student,long id){
        return FeatureSupport.first(db,"""
                SELECT a.id,a.course_id courseId,c.course_code courseCode,a.session_date sessionDate,
                a.session_number sessionNumber,a.status,a.source,a.is_manually_edited isManuallyEdited,a.note
                FROM attendance_sessions a JOIN courses c ON c.id=a.course_id AND c.student_id=a.student_id
                WHERE a.student_id=? AND a.id=?
                """,student,id);
    }
    @GetMapping("/attendance-sessions") public ApiResponse<?> list(Authentication a,@RequestParam(required=false) Long courseId,
         @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){
        long student=FeatureSupport.student(a);
        if(courseId!=null) FeatureSupport.require(db,"courses",student,courseId);
        String sql="""
                SELECT a.id,a.course_id courseId,c.course_code courseCode,a.session_date sessionDate,
                a.session_number sessionNumber,a.status,a.source,a.is_manually_edited isManuallyEdited,a.note
                FROM attendance_sessions a JOIN courses c ON c.id=a.course_id AND c.student_id=a.student_id
                WHERE a.student_id=?
                """+(courseId==null?"":" AND a.course_id=?")+" ORDER BY a.session_date DESC,a.session_number DESC";
        var rows=courseId==null?FeatureSupport.rows(db,sql,student):FeatureSupport.rows(db,sql,student,courseId);
        return ApiResponse.ok("Attendance sessions",FeatureSupport.page(rows,page,size));
    }
    @PostMapping("/attendance-sessions") @Transactional public ResponseEntity<?> create(Authentication a,@RequestBody Entry v){
        validate(v); long student=FeatureSupport.student(a); FeatureSupport.require(db,"courses",student,v.courseId());
        db.update("""
            INSERT INTO attendance_sessions(student_id,course_id,session_date,session_number,status,source,note)
            VALUES (?,?,?,?,?,'MANUAL',?)
            """,student,v.courseId(),v.sessionDate(),v.sessionNumber()==null?1:v.sessionNumber(),v.status(),v.note());
        long id=db.queryForObject("SELECT id FROM attendance_sessions WHERE course_id=? AND session_date=? AND session_number=?",
            Long.class,v.courseId(),v.sessionDate(),v.sessionNumber()==null?1:v.sessionNumber());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Attendance recorded",one(student,id)));
    }
    @PutMapping("/attendance-sessions/{id}") @Transactional public ApiResponse<?> update(Authentication a,@PathVariable long id,@RequestBody Entry v){
        long student=FeatureSupport.student(a);
        FeatureSupport.require(db,"attendance_sessions",student,id);
        String status=FeatureSupport.choice(v.status(),"","PRESENT","ABSENT","LATE","EXCUSED");
        if(v.note()!=null && v.note().length()>255) throw FeatureSupport.bad("Note too long");

        Map<String,Object> before=one(student,id);
        String oldStatus=before.get("status").toString();
        String oldNote=(String)before.get("note");
        db.update("UPDATE attendance_sessions SET status=?,note=?,is_manually_edited=1 WHERE id=? AND student_id=?",
            status,v.note(),id,student);
        Map<String,Object> after=one(student,id);

        // Push the previous value onto our custom Stack for this student.
        if(!oldStatus.equals(status) || !Objects.equals(oldNote,v.note())) {
            history.push(student,new AttendanceUndoStack.Change(id,oldStatus,oldNote,status,v.note()));
        }
        return ApiResponse.ok("Attendance updated",after);
    }

    @PostMapping("/attendance/undo-last-edit") @Transactional public ApiResponse<?> undoLastEdit(Authentication a){
        long student=FeatureSupport.student(a);
        AttendanceUndoStack.Change change=history.peek(student);
        if(change==null) throw FeatureSupport.rule("No attendance edit to undo. Edit a session first.");

        // Never modify another student's attendance or an already deleted row.
        Integer count=db.queryForObject(
            "SELECT COUNT(*) FROM attendance_sessions WHERE id=? AND student_id=?",
            Integer.class,change.attendanceId(),student);
        if(count==null || count==0) {
            history.clear(student);
            throw FeatureSupport.rule("Attendance record no longer exists. Undo history cleared.");
        }
        Map<String,Object> current=one(student,change.attendanceId());
        if(!Objects.equals(current.get("status"),change.newStatus()) ||
           !Objects.equals(current.get("note"),change.newNote())) {
            history.clear(student);
            throw FeatureSupport.rule("Attendance was changed elsewhere. Undo history cleared.");
        }
        db.update("UPDATE attendance_sessions SET status=?,note=?,is_manually_edited=1 WHERE id=? AND student_id=?",
            change.oldStatus(),change.oldNote(),change.attendanceId(),student);
        history.pop(student); // LIFO: undo the most recent edit first.
        return ApiResponse.ok("Last attendance edit undone",one(student,change.attendanceId()));
    }

    @DeleteMapping("/attendance-sessions/{id}") @Transactional public ApiResponse<?> remove(Authentication a,@PathVariable long id){
        long student=FeatureSupport.student(a);
        FeatureSupport.require(db,"attendance_sessions",student,id);
        db.update("DELETE FROM attendance_sessions WHERE id=? AND student_id=?",id,student);
        history.clear(student); // A deleted row can no longer be safely restored by an edit-only undo.
        return ApiResponse.ok("Attendance removed",null);
    }
    private AttendanceCalculator.Result summary(long student, long courseId) {
        // 1. Read policy and attendance counts from MySQL.
        var row = FeatureSupport.first(db, """
            SELECT c.id,c.course_code courseCode,c.expected_total_sessions expectedTotalSessions,
            COALESCE(c.min_attendance_percent,ap.min_attendance_percent,75.00) minPercent,
            COALESCE(ap.late_weight,1.0) lateWeight,COALESCE(ap.excused_enabled,1) excusedEnabled
            FROM courses c JOIN students st ON st.id=c.student_id
            LEFT JOIN attendance_policies ap ON ap.university_id=st.university_id
            WHERE c.student_id=? AND c.id=?
            """, student, courseId);
        var counts = FeatureSupport.rows(db, """
            SELECT status,COUNT(*) total FROM attendance_sessions
            WHERE student_id=? AND course_id=? GROUP BY status
            """, student, courseId);

        Map<String,Integer> n = new HashMap<>();
        for (var count : counts) {
            n.put(count.get("status").toString(), ((Number)count.get("total")).intValue());
        }
        int present = n.getOrDefault("PRESENT", 0);
        int absent = n.getOrDefault("ABSENT", 0);
        int late = n.getOrDefault("LATE", 0);
        int excused = n.getOrDefault("EXCUSED", 0);
        boolean excludeExcused = ((Number)row.get("excusedEnabled")).intValue() != 0;
        Integer expected = row.get("expectedTotalSessions") == null
                ? null : ((Number)row.get("expectedTotalSessions")).intValue();

        // 2. All arithmetic lives in plain Java, so it is easy to test and explain.
        return calculator.calculate(courseId, row.get("courseCode").toString(),
                present, absent, late, excused,
                (BigDecimal)row.get("minPercent"), (BigDecimal)row.get("lateWeight"),
                excludeExcused, expected);
    }

    @GetMapping("/attendance/courses/{courseId}/summary")
    public ApiResponse<?> byCourse(Authentication a, @PathVariable long courseId) {
        long student = FeatureSupport.student(a);
        FeatureSupport.require(db, "courses", student, courseId);
        return ApiResponse.ok("Attendance summary", summary(student, courseId).details());
    }

    @GetMapping("/attendance/summary")
    public ApiResponse<?> all(Authentication a) {
        long student = FeatureSupport.student(a);
        var courses = FeatureSupport.rows(db,
                "SELECT id FROM courses WHERE student_id=? ORDER BY id", student);
        List<AttendanceCalculator.Result> calculated = new ArrayList<>();
        List<Map<String,Object>> summaries = new ArrayList<>();
        for (var course : courses) {
            var result = summary(student, ((Number)course.get("id")).longValue());
            calculated.add(result);
            summaries.add(result.details());
        }
        Map<String,Object> output = new LinkedHashMap<>();
        output.put("overallPercent", calculator.overallPercentage(calculated));
        output.put("courses", summaries);
        return ApiResponse.ok("Attendance summary", output);
    }

}
