package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import com.nexora.service.AcademicManagementService;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import java.math.*;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {
    private final JdbcTemplate db;
    private final AcademicManagementService academics;
    private final AttendanceController attendance;
    private final HabitController habitController;
    public AnalyticsController(JdbcTemplate db, AcademicManagementService academics,
                               AttendanceController attendance, HabitController habitController) {
        this.db=db;this.academics=academics;this.attendance=attendance;this.habitController=habitController;
    }
    @GetMapping("/gpa-trend")public ApiResponse<?> gpa(Authentication a){
        long student=FeatureSupport.student(a);
        var semesters=FeatureSupport.rows(db,"SELECT id,name FROM semesters WHERE student_id=? ORDER BY start_date,id",student);
        List<Map<String,Object>> points=new ArrayList<>();BigDecimal credits=BigDecimal.ZERO,quality=BigDecimal.ZERO;
        for(var sem:semesters){long id=((Number)sem.get("id")).longValue();var gpa=academics.semesterGpa(student,id);
            BigDecimal counted=(BigDecimal)gpa.get("countedCredits"), q=(BigDecimal)gpa.get("qualityPoints");
            credits=credits.add(counted);quality=quality.add(q);
            Map<String,Object> p=new LinkedHashMap<>();p.put("semesterId",id);p.put("name",sem.get("name"));p.put("gpa",gpa.get("gpa"));
            p.put("cgpaAfter",credits.signum()==0?null:quality.divide(credits,2,RoundingMode.HALF_UP));points.add(p);
        }return ApiResponse.ok("GPA trend",Map.of("points",points,"isEstimate",false));
    }
    @GetMapping("/attendance")public ApiResponse<?> attendance(Authentication a){
        long student=FeatureSupport.student(a);
        var data=FeatureSupport.rows(db,"SELECT id,course_code courseCode FROM courses WHERE student_id=?",student);
        List<Map<String,Object>> result=new ArrayList<>();
        for(var course:data){long id=((Number)course.get("id")).longValue();
            var summary=attendance.byCourse(a,id).data();
            if(summary instanceof Map<?,?> s){Map<String,Object> item=new LinkedHashMap<>();item.put("courseCode",course.get("courseCode"));
                item.put("percent",s.get("attendancePercent"));item.put("minPercent",s.get("minPercent"));result.add(item);}
        }return ApiResponse.ok("Attendance analytics",Map.of("courses",result,"isEstimate",false));
    }
    @GetMapping("/assignments")public ApiResponse<?> assignments(Authentication a){
        long student=FeatureSupport.student(a);
        var rows=FeatureSupport.rows(db,"""
           SELECT a.id,a.status,a.due_at dueAt,c.course_code courseCode FROM assignments a
           JOIN courses c ON c.id=a.course_id WHERE a.student_id=?
           """,student);
        int completed=0,overdue=0;Map<String,int[]> byCourse=new LinkedHashMap<>();
        for(var row:rows){String status=(String)row.get("status"),code=(String)row.get("courseCode");
            if(status.equals("COMPLETED"))completed++;
            if(FeatureSupport.status(status,(String)row.get("dueAt")).equals("OVERDUE"))overdue++;
            int[] counts=byCourse.computeIfAbsent(code,k->new int[2]);counts[0]++;if(status.equals("COMPLETED"))counts[1]++;
        }
        List<Map<String,Object>> groups=new ArrayList<>();for(var e:byCourse.entrySet())groups.add(Map.of("courseCode",e.getKey(),"total",e.getValue()[0],"completed",e.getValue()[1]));
        Map<String,Object> data=new LinkedHashMap<>();data.put("total",rows.size());data.put("completed",completed);data.put("overdue",overdue);
        data.put("completionRate",rows.isEmpty()?null:BigDecimal.valueOf(completed*100.0/rows.size()).setScale(2,RoundingMode.HALF_UP));
        data.put("byCourse",groups);data.put("isEstimate",false);return ApiResponse.ok("Assignment analytics",data);
    }
    @GetMapping("/quizzes")public ApiResponse<?> quizzes(Authentication a,@RequestParam(required=false)Long courseId){
        long student=FeatureSupport.student(a);if(courseId!=null)FeatureSupport.require(db,"courses",student,courseId);
        var rows=courseId==null?FeatureSupport.rows(db,"""
            SELECT id,title,scheduled_at scheduledAt,marks_obtained obtained,total_marks total FROM quizzes
            WHERE student_id=? ORDER BY scheduled_at
            """,student):FeatureSupport.rows(db,"""
            SELECT id,title,scheduled_at scheduledAt,marks_obtained obtained,total_marks total FROM quizzes
            WHERE student_id=? AND course_id=? ORDER BY scheduled_at
            """,student,courseId);
        List<Map<String,Object>> points=new ArrayList<>();BigDecimal sum=BigDecimal.ZERO;int count=0;
        for(var row:rows){BigDecimal obtained=(BigDecimal)row.get("obtained"),total=(BigDecimal)row.get("total");if(obtained==null||total==null||total.signum()==0)continue;
            var percent=obtained.multiply(BigDecimal.valueOf(100)).divide(total,2,RoundingMode.HALF_UP);
            sum=sum.add(percent);count++;Map<String,Object> point=new LinkedHashMap<>();point.put("quizId",row.get("id"));
            point.put("title",row.get("title"));point.put("percentage",percent);point.put("scheduledAt",row.get("scheduledAt"));points.add(point);
        }Map<String,Object> out=new LinkedHashMap<>();out.put("average",count==0?null:sum.divide(BigDecimal.valueOf(count),2,RoundingMode.HALF_UP));
        out.put("points",points);out.put("isEstimate",false);return ApiResponse.ok("Quiz analytics",out);
    }
    @GetMapping("/habits")public ApiResponse<?> habits(Authentication a){
        long student=FeatureSupport.student(a);var habits=FeatureSupport.rows(db,"SELECT id,name FROM habits WHERE student_id=?",student);
        List<Map<String,Object>> result=new ArrayList<>();
        for(var habit:habits){long id=((Number)habit.get("id")).longValue();var counts=FeatureSupport.first(db,"""
           SELECT COUNT(*) total,COALESCE(SUM(completed),0) done FROM habit_logs WHERE habit_id=?
           """,id);
           int total=((Number)counts.get("total")).intValue(),done=((Number)counts.get("done")).intValue();
           Map<String,Object> item=new LinkedHashMap<>();item.put("habitId",id);item.put("name",habit.get("name"));
           item.put("completionRate",total==0?null:BigDecimal.valueOf(done*100.0/total).setScale(2,RoundingMode.HALF_UP));
           Object progress = habitController.progress(a, id).data();
           if (progress instanceof Map<?,?> stats) {
               item.put("currentStreak", stats.get("currentStreak"));
               item.put("longestStreak", stats.get("longestStreak"));
           } else {
               item.put("currentStreak", 0);
               item.put("longestStreak", 0);
           }
           result.add(item);
        }return ApiResponse.ok("Habit analytics",Map.of("habits",result,"isEstimate",false));
    }

    @GetMapping("/course-performance")
    public ApiResponse<?> coursePerformance(Authentication a, @RequestParam(required=false) Long semesterId) {
        long student = FeatureSupport.student(a);
        if (semesterId != null) {
            Integer count=db.queryForObject("SELECT COUNT(*) FROM semesters WHERE student_id=? AND id=?",
                Integer.class, student, semesterId);
            if (count==null || count==0) throw FeatureSupport.missing();
        }
        var rows = semesterId==null ? FeatureSupport.rows(db, """
            SELECT c.id, c.course_code courseCode, r.percentage,
                gm.letter_grade letterGrade
            FROM courses c LEFT JOIN course_results r ON r.course_id=c.id
            LEFT JOIN grade_mappings gm ON gm.id=r.grade_mapping_id
            WHERE c.student_id=? ORDER BY c.course_code
            """,student) : FeatureSupport.rows(db, """
            SELECT c.id, c.course_code courseCode, r.percentage,
                gm.letter_grade letterGrade
            FROM courses c LEFT JOIN course_results r ON r.course_id=c.id
            LEFT JOIN grade_mappings gm ON gm.id=r.grade_mapping_id
            WHERE c.student_id=? AND c.semester_id=? ORDER BY c.course_code
            """,student,semesterId);
        List<Map<String,Object>> courses=new ArrayList<>();
        for (var row:rows) {
            long id=((Number)row.get("id")).longValue();
            Map<String,Object> summary=FeatureSupport.first(db,"""
                SELECT COUNT(*) total,COALESCE(SUM(CASE WHEN marks_obtained IS NOT NULL THEN 1 ELSE 0 END),0) marked
                FROM assessment_items WHERE course_id=?
                """,id);
            int total=((Number)summary.get("total")).intValue();
            int marked=((Number)summary.get("marked")).intValue();
            Map<String,Object> item=new LinkedHashMap<>();
            item.put("courseId",id);
            item.put("courseCode",row.get("courseCode"));
            item.put("percentage",row.get("percentage"));
            item.put("letterGrade",row.get("letterGrade"));
            item.put("assessmentCompletion",total==0?null:
                BigDecimal.valueOf(marked*100L).divide(BigDecimal.valueOf(total),2,RoundingMode.HALF_UP));
            courses.add(item);
        }
        return ApiResponse.ok("Course performance",Map.of("courses",courses,"isEstimate",false));
    }

    @GetMapping("/fitness")
    public ApiResponse<?> fitness(Authentication a, @RequestParam(required=false) LocalDate from,
                                  @RequestParam(required=false) LocalDate to) {
        long student=FeatureSupport.student(a);
        String timezone=db.queryForObject("SELECT timezone FROM students WHERE id=?",String.class,student);
        LocalDate today=LocalDate.now(ZoneId.of(timezone==null?"Asia/Karachi":timezone));
        LocalDate start=from==null?today.minusDays(83):from;
        LocalDate end=to==null?today:to;
        if(end.isBefore(start) || start.plusYears(2).isBefore(end)) throw FeatureSupport.bad("Invalid fitness date range");
        SortedMap<LocalDate,Integer> weeks=new TreeMap<>();
        LocalDate firstMonday=start.with(DayOfWeek.MONDAY);
        for(LocalDate cursor=firstMonday;!cursor.isAfter(end);cursor=cursor.plusWeeks(1))weeks.put(cursor,0);
        var activities=FeatureSupport.rows(db,"""
            SELECT activity_date activityDate,duration_minutes durationMinutes
            FROM fitness_activities WHERE student_id=? AND activity_date BETWEEN ? AND ?
            """,student,start,end);
        for (var item:activities) {
            LocalDate day=LocalDate.parse(item.get("activityDate").toString());
            LocalDate monday=day.with(DayOfWeek.MONDAY);
            weeks.merge(monday,((Number)item.get("durationMinutes")).intValue(),Integer::sum);
        }
        List<Map<String,Object>> points=new ArrayList<>();
        for(var week:weeks.entrySet())points.add(Map.of("weekStart",week.getKey().toString(),"minutes",week.getValue()));
        return ApiResponse.ok("Fitness analytics",Map.of("weeks",points,"isEstimate",false));
    }
}
