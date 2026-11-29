package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.dto.response.StudentResponse;
import com.nexora.entity.StudentEntity;
import com.nexora.repository.StudentJpaRepository;
import com.nexora.service.AuthService;
import com.nexora.util.FeatureSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.ZoneId;

@RestController
@RequestMapping("/api/v1/students")
public class StudentController {
    private final AuthService auth;
    private final StudentJpaRepository students;
    private final JdbcTemplate db;

    public StudentController(AuthService auth, StudentJpaRepository students, JdbcTemplate db) {
        this.auth = auth;
        this.students = students;
        this.db = db;
    }

    public record ProfileUpdate(String fullName, Long departmentId, Long degreeProgramId,
                                String registrationId, String timezone, BigDecimal targetCgpa,
                                Boolean emailNotificationsEnabled) {}

    @GetMapping("/me")
    public ApiResponse<StudentResponse> me(Authentication authentication) {
        return ApiResponse.ok("Operation completed successfully",
                auth.studentProfile(FeatureSupport.student(authentication)));
    }

    @PutMapping("/me")
    @Transactional
    public ApiResponse<StudentResponse> update(Authentication authentication, @RequestBody ProfileUpdate input) {
        if (input == null) throw FeatureSupport.bad("Profile information is required");
        long studentId = FeatureSupport.student(authentication);
        StudentEntity student = students.findById(studentId).orElseThrow(FeatureSupport::missing);

        if (input.fullName() != null) {
            student.setFullName(FeatureSupport.value(input.fullName(), "Full name", 150));
        }
        if (input.registrationId() != null) {
            student.setRegistrationId(FeatureSupport.value(input.registrationId(), "Registration ID", 40));
        }
        if (input.timezone() != null) {
            String zone = FeatureSupport.value(input.timezone(), "Timezone", 50);
            try { ZoneId.of(zone); } catch (DateTimeException ex) { throw FeatureSupport.bad("Timezone must be a valid IANA zone"); }
            student.setTimezone(zone);
        }
        if (input.departmentId() != null) {
            Integer match = db.queryForObject("SELECT COUNT(*) FROM departments WHERE id=? AND university_id=?",
                    Integer.class, input.departmentId(), student.getUniversityId());
            if (match == null || match == 0) throw FeatureSupport.bad("Department is not part of your university");
            student.setDepartmentId(input.departmentId());
        }
        if (input.degreeProgramId() != null) {
            Integer match = db.queryForObject("""
                SELECT COUNT(*) FROM degree_programs p
                JOIN departments d ON d.id=p.department_id
                WHERE p.id=? AND d.university_id=? AND (? IS NULL OR d.id=?)
                """, Integer.class, input.degreeProgramId(), student.getUniversityId(),
                student.getDepartmentId(), student.getDepartmentId());
            if (match == null || match == 0) throw FeatureSupport.bad("Degree program does not match your department");
            student.setDegreeProgramId(input.degreeProgramId());
        }
        if (input.targetCgpa() != null) {
            BigDecimal max = db.queryForObject("""
                SELECT COALESCE((SELECT MAX(max_grade_points) FROM grading_scales WHERE university_id=?),4.00)
                """, BigDecimal.class, student.getUniversityId());
            if (input.targetCgpa().signum() < 0 || input.targetCgpa().compareTo(max) > 0) {
                throw FeatureSupport.bad("Target CGPA must be between 0 and the university grade scale maximum");
            }
            student.setTargetCgpa(input.targetCgpa());
        }
        if (input.emailNotificationsEnabled() != null) {
            student.setEmailNotificationsEnabled(input.emailNotificationsEnabled());
        }
        students.saveAndFlush(student);
        return ApiResponse.ok("Profile updated", auth.studentProfile(studentId));
    }
}
