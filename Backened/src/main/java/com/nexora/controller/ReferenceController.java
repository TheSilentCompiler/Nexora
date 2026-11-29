package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.repository.UniversityJpaRepository;
import com.nexora.util.FeatureSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class ReferenceController {
    private final UniversityJpaRepository universities;
    private final JdbcTemplate jdbc;

    public ReferenceController(UniversityJpaRepository universities, JdbcTemplate jdbc) {
        this.universities = universities;
        this.jdbc = jdbc;
    }

    @GetMapping("/universities")
    public ApiResponse<?> universities() {
        var result = universities.findByActiveTrueOrderByNameAsc().stream()
                .map(u -> Map.of("id", u.getId(), "code", u.getCode(), "name", u.getName())).toList();
        return ApiResponse.ok("Operation completed successfully", result);
    }

    @GetMapping("/universities/{id}/departments")
    public ApiResponse<?> departments(@PathVariable long id) {
        return ApiResponse.ok("Departments", FeatureSupport.rows(jdbc,
                "SELECT id, name, code FROM departments WHERE university_id = ? ORDER BY name", id));
    }

    @GetMapping("/departments/{id}/degree-programs")
    public ApiResponse<?> degreePrograms(@PathVariable long id) {
        return ApiResponse.ok("Degree programs", FeatureSupport.rows(jdbc,
                "SELECT id, name, duration_semesters AS durationSemesters FROM degree_programs WHERE department_id = ? ORDER BY name", id));
    }

    @GetMapping("/universities/{id}/grading-scale")
    public ApiResponse<?> gradingScale(@PathVariable long id) {
        var scale = FeatureSupport.first(jdbc, """
            SELECT id, name, max_grade_points maxGradePoints, repeat_policy repeatPolicy
            FROM grading_scales WHERE university_id=?
            ORDER BY is_default DESC,id ASC LIMIT 1
            """, id);
        var mappings = FeatureSupport.rows(jdbc, """
            SELECT id,letter_grade letterGrade,grade_points gradePoints,
            min_percentage minPercentage,max_percentage maxPercentage,is_pass isPass
            FROM grade_mappings WHERE grading_scale_id=? ORDER BY grade_points DESC
            """, scale.get("id"));
        scale.put("mappings", mappings);
        return ApiResponse.ok("University grading scale", scale);
    }

    @GetMapping("/universities/{id}/attendance-policy")
    public ApiResponse<?> attendancePolicy(@PathVariable long id) {
        return ApiResponse.ok("University attendance policy", FeatureSupport.first(jdbc, """
            SELECT min_attendance_percent minAttendancePercent,
            late_weight lateWeight,excused_enabled excusedEnabled
            FROM attendance_policies WHERE university_id=?
            """, id));
    }
}
