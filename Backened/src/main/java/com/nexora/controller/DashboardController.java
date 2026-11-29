package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.service.AcademicManagementService;
import com.nexora.util.FeatureSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@RestController
@RequestMapping("/api/v1/students/me")
public class DashboardController {
    private final JdbcTemplate db;
    private final AcademicManagementService academics;
    private final AttendanceController attendance;
    private final WorkController work;
    private final NotificationController notifications;
    private final HabitController habits;

    public DashboardController(JdbcTemplate db, AcademicManagementService academics,
                               AttendanceController attendance, WorkController work,
                               NotificationController notifications, HabitController habits) {
        this.db = db;
        this.academics = academics;
        this.attendance = attendance;
        this.work = work;
        this.notifications = notifications;
        this.habits = habits;
    }

    @GetMapping("/dashboard")
    public ApiResponse<?> dashboard(Authentication authentication) {
        long student = FeatureSupport.student(authentication);
        Map<String,Object> data = new LinkedHashMap<>();

        var current = FeatureSupport.rows(db, """
            SELECT id, name, start_date startDate, end_date endDate
            FROM semesters WHERE student_id=? AND is_current=1 ORDER BY id DESC LIMIT 1
            """, student);
        Map<String,Object> semester = current.isEmpty() ? null : current.getFirst();
        data.put("currentSemester", semester);

        var gpa = new LinkedHashMap<String,Object>();
        gpa.put("semesterGpa", semester == null ? null :
                academics.semesterGpa(student, ((Number)semester.get("id")).longValue()).get("gpa"));
        gpa.put("cgpa", academics.cgpa(student).get("cgpa"));
        gpa.put("targetCgpa", db.queryForObject("SELECT target_cgpa FROM students WHERE id=?",
                BigDecimal.class, student));
        data.put("gpa", gpa);

        Integer courses = db.queryForObject("SELECT COUNT(*) FROM courses WHERE student_id=?", Integer.class, student);
        data.put("courseCount", courses == null ? 0 : courses);

        Object attendanceData = attendance.all(authentication).data();
        var attendanceSummary = attendanceData instanceof Map<?,?> m ? m : Map.of();
        List<Map<String,Object>> atRisk = new ArrayList<>();
        if (attendanceSummary.get("courses") instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Map<?,?> row && Boolean.TRUE.equals(row.get("atRisk"))) {
                    var risk = new LinkedHashMap<String,Object>();
                    risk.put("courseId", row.get("courseId"));
                    risk.put("courseCode", row.get("courseCode"));
                    risk.put("percent", row.get("attendancePercent"));
                    risk.put("minPercent", row.get("minPercent"));
                    atRisk.add(risk);
                }
            }
        }
        var attendanceOut = new LinkedHashMap<String,Object>();
        attendanceOut.put("overallPercent", attendanceSummary.get("overallPercent"));
        attendanceOut.put("atRiskCourses", atRisk);
        data.put("attendance", attendanceOut);

        List<Map<String,Object>> upcomingAssignments = new ArrayList<>();
        Object queueData = work.scheduler(authentication, 100).data();
        if (queueData instanceof List<?> queue) {
            for (Object item : queue) {
                if (item instanceof Map<?,?> row && "ASSIGNMENT".equals(row.get("type"))) {
                    var entry = new LinkedHashMap<String,Object>();
                    for (String key : List.of("type","id","title","courseCode","dueAt", "importance","effectiveStatus","priorityScore")) {
                        entry.put(key, row.get(key));
                    }
                    upcomingAssignments.add(entry);
                    if (upcomingAssignments.size() == 5) break;
                }
            }
        }
        data.put("upcomingAssignments", upcomingAssignments);
        Integer pending = db.queryForObject("""
            SELECT COUNT(*) FROM personal_tasks WHERE student_id=? AND status<>'COMPLETED'
            """, Integer.class, student);
        data.put("pendingTaskCount", pending == null ? 0 : pending);
        data.put("upcomingQuizzes", FeatureSupport.rows(db, """
            SELECT q.id, c.course_code courseCode,q.title,
            COALESCE(q.scheduled_at,q.deadline_at) scheduledAt
            FROM quizzes q JOIN courses c ON c.id=q.course_id
            WHERE q.student_id=? AND q.is_completed=0 AND COALESCE(q.scheduled_at,q.deadline_at)>=UTC_TIMESTAMP()
            ORDER BY COALESCE(q.scheduled_at,q.deadline_at) ASC LIMIT 3
            """, student));

        String zone = db.queryForObject("SELECT timezone FROM students WHERE id=?", String.class, student);
        LocalDate today = LocalDate.now(ZoneId.of(zone == null ? "Asia/Karachi" : zone));
        var todayHabits = FeatureSupport.rows(db, """
            SELECT h.id habitId,h.name,COALESCE(l.completed,0) completedToday
            FROM habits h LEFT JOIN habit_logs l ON l.habit_id=h.id AND l.log_date=?
            WHERE h.student_id=? AND h.is_active=1 ORDER BY h.name
            """, today, student);
        for (var habit : todayHabits) {
            Object completed = habit.get("completedToday");
            habit.put("completedToday", Boolean.TRUE.equals(completed) ||
                    (completed instanceof Number n && n.intValue() != 0));
            long id = ((Number)habit.get("habitId")).longValue();
            Object progress = habits.progress(authentication, id).data();
            habit.put("currentStreak", progress instanceof Map<?,?> m ? m.get("currentStreak") : 0);
        }
        data.put("habitsToday", todayHabits);

        LocalDate start = today.minusDays(6);
        var fitness = FeatureSupport.first(db, """
            SELECT COALESCE(SUM(duration_minutes),0) weekMinutes, COUNT(*) activitiesThisWeek
            FROM fitness_activities WHERE student_id=? AND activity_date BETWEEN ? AND ?
            """, student, start, today);
        data.put("fitness", fitness);

        Object unread = notifications.unread(authentication).data();
        var notificationOut = new LinkedHashMap<String,Object>();
        notificationOut.put("unreadCount", unread instanceof Map<?,?> m ? m.get("unreadCount") : 0);
        Object recent = notifications.all(authentication, false, 0, 3).data();
        notificationOut.put("latest", recent instanceof Map<?,?> m ? m.get("items") : List.of());
        data.put("notifications", notificationOut);

        return ApiResponse.ok("Student dashboard", data);
    }
}
