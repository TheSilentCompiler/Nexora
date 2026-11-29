package com.nexora.repository;

import com.nexora.dto.request.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.*;

@Repository
public class AcademicRepository {
    private final JdbcTemplate db;

    public AcademicRepository(JdbcTemplate db) { this.db = db; }

    public List<Map<String, Object>> semesters(long studentId) {
        return db.queryForList("""
                SELECT id, name, semester_number AS semesterNumber, start_date AS startDate,
                       end_date AS endDate, target_gpa AS targetGpa, is_current AS isCurrent
                FROM semesters WHERE student_id = ? ORDER BY start_date DESC, id DESC
                """, studentId);
    }

    public Optional<Map<String, Object>> semester(long studentId, long id) {
        return db.queryForList("""
                SELECT id, name, semester_number AS semesterNumber, start_date AS startDate,
                       end_date AS endDate, target_gpa AS targetGpa, is_current AS isCurrent
                FROM semesters WHERE id = ? AND student_id = ?
                """, id, studentId).stream().findFirst();
    }

    public long insertSemester(long studentId, SemesterRequest value) {
        KeyHolder key = new GeneratedKeyHolder();
        db.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO semesters (student_id, name, semester_number, start_date, end_date, target_gpa, is_current)
                    VALUES (?, ?, ?, ?, ?, ?, 0)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, studentId);
            ps.setString(2, value.name().trim());
            ps.setObject(3, value.semesterNumber());
            ps.setObject(4, value.startDate());
            ps.setObject(5, value.endDate());
            ps.setBigDecimal(6, value.targetGpa());
            return ps;
        }, key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    public void updateSemester(long studentId, long id, SemesterRequest value) {
        db.update("""
                UPDATE semesters SET name = ?, semester_number = ?, start_date = ?, end_date = ?, target_gpa = ?
                WHERE id = ? AND student_id = ?
                """, value.name().trim(), value.semesterNumber(), value.startDate(),
                value.endDate(), value.targetGpa(), id, studentId);
    }

    public void setCurrent(long studentId, long semesterId) {
        db.update("UPDATE semesters SET is_current = 0 WHERE student_id = ?", studentId);
        db.update("UPDATE semesters SET is_current = 1 WHERE id = ? AND student_id = ?", semesterId, studentId);
    }

    public void deleteSemester(long studentId, long id) {
        db.update("DELETE FROM semesters WHERE id = ? AND student_id = ?", id, studentId);
    }

    public List<Map<String, Object>> courses(long studentId, Long semesterId) {
        String sql = """
                SELECT c.id, c.semester_id AS semesterId, c.course_code AS courseCode,
                  c.title, c.credit_hours AS creditHours, c.instructor_name AS instructorName,
                  c.expected_total_sessions AS expectedTotalSessions,
                  c.min_attendance_percent AS minAttendancePercent, c.status,
                  c.repeat_of_course_id AS repeatOfCourseId, c.color,
                  r.percentage, r.is_final AS isFinal,
                  gm.letter_grade AS letterGrade, gm.grade_points AS gradePoints,
                  s.start_date AS semesterStartDate, s.semester_number AS semesterNumber
                FROM courses c JOIN semesters s ON s.id = c.semester_id AND s.student_id = c.student_id
                LEFT JOIN course_results r ON r.course_id = c.id
                LEFT JOIN grade_mappings gm ON gm.id = r.grade_mapping_id
                WHERE c.student_id = ?
                """ + (semesterId == null ? "" : " AND c.semester_id = ?") + " ORDER BY s.start_date DESC, c.course_code ASC";
        return semesterId == null ? db.queryForList(sql, studentId) : db.queryForList(sql, studentId, semesterId);
    }

    public Optional<Map<String, Object>> course(long studentId, long courseId) {
        return courses(studentId, null).stream().filter(c -> ((Number)c.get("id")).longValue() == courseId).findFirst();
    }

    public long insertCourse(long studentId, CourseRequest value) {
        KeyHolder key = new GeneratedKeyHolder();
        db.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO courses (student_id, semester_id, course_code, title, credit_hours,
                      instructor_name, expected_total_sessions, min_attendance_percent, status, repeat_of_course_id, color)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, studentId);
            ps.setLong(2, value.semesterId());
            ps.setString(3, value.courseCode().trim());
            ps.setString(4, value.title().trim());
            ps.setBigDecimal(5, value.creditHours());
            ps.setString(6, value.instructorName());
            ps.setObject(7, value.expectedTotalSessions());
            ps.setBigDecimal(8, value.minAttendancePercent());
            ps.setString(9, value.status() == null ? "ACTIVE" : value.status());
            ps.setObject(10, value.repeatOfCourseId());
            ps.setString(11, value.color());
            return ps;
        }, key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    public void updateCourse(long studentId, long id, CourseRequest value) {
        db.update("""
                UPDATE courses SET semester_id = ?, course_code = ?, title = ?, credit_hours = ?,
                  instructor_name = ?, expected_total_sessions = ?, min_attendance_percent = ?,
                  status = ?, repeat_of_course_id = ?, color = ? WHERE id = ? AND student_id = ?
                """, value.semesterId(), value.courseCode().trim(), value.title().trim(), value.creditHours(),
                value.instructorName(), value.expectedTotalSessions(), value.minAttendancePercent(),
                value.status() == null ? "ACTIVE" : value.status(), value.repeatOfCourseId(), value.color(), id, studentId);
    }

    public void deleteCourse(long studentId, long id) {
        db.update("DELETE FROM courses WHERE id = ? AND student_id = ?", id, studentId);
    }

    public List<Map<String, Object>> gradeMappings(long studentId) {
        return db.queryForList("""
                SELECT gm.id, gm.letter_grade AS letterGrade, gm.grade_points AS gradePoints,
                    gm.min_percentage AS minPercentage, gm.max_percentage AS maxPercentage
                FROM students st
                JOIN grading_scales gs ON gs.id = COALESCE(st.grading_scale_id,
                    (SELECT id FROM grading_scales WHERE university_id = st.university_id AND is_default = 1 ORDER BY id LIMIT 1))
                JOIN grade_mappings gm ON gm.grading_scale_id = gs.id
                WHERE st.id = ? ORDER BY gm.grade_points DESC
                """, studentId);
    }

    public void saveCourseResult(long courseId, Long mappingId, java.math.BigDecimal percentage, boolean finalResult) {
        db.update("""
                INSERT INTO course_results (course_id, grade_mapping_id, percentage, is_final)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE grade_mapping_id = VALUES(grade_mapping_id),
                        percentage = VALUES(percentage), is_final = VALUES(is_final)
                """, courseId, mappingId, percentage, finalResult);
    }

    public String repeatPolicy(long studentId) {
        var found = db.queryForList("""
                SELECT gs.repeat_policy FROM students st
                JOIN grading_scales gs ON gs.id = COALESCE(st.grading_scale_id,
                    (SELECT id FROM grading_scales WHERE university_id = st.university_id AND is_default = 1 ORDER BY id LIMIT 1))
                WHERE st.id = ?
                """, String.class, studentId);
        return found.isEmpty() ? "LATEST" : found.getFirst();
    }
}
