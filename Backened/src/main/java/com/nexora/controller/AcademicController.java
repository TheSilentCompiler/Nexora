package com.nexora.controller;

import com.nexora.dto.request.*;
import com.nexora.dto.response.ApiResponse;
import com.nexora.service.AcademicManagementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AcademicController {
    private final AcademicManagementService academics;
    public AcademicController(AcademicManagementService academics) { this.academics = academics; }
    private long student(Authentication authentication) { return Long.parseLong(authentication.getName()); }

    @GetMapping("/semesters") public ApiResponse<?> semesters(Authentication auth) { return ApiResponse.ok("Operation completed successfully", academics.semesters(student(auth))); }
    @GetMapping("/semesters/{id}") public ApiResponse<?> semester(Authentication auth, @PathVariable long id) { return ApiResponse.ok("Operation completed successfully", academics.semester(student(auth), id)); }
    @PostMapping("/semesters") public ResponseEntity<?> createSemester(Authentication auth, @Valid @RequestBody SemesterRequest value) { return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Semester created", academics.createSemester(student(auth), value))); }
    @PutMapping("/semesters/{id}") public ApiResponse<?> editSemester(Authentication auth, @PathVariable long id, @Valid @RequestBody SemesterRequest value) { return ApiResponse.ok("Semester updated", academics.updateSemester(student(auth), id, value)); }
    @DeleteMapping("/semesters/{id}") public ApiResponse<?> removeSemester(Authentication auth, @PathVariable long id) { academics.deleteSemester(student(auth), id); return ApiResponse.ok("Semester deleted", null); }
    @PostMapping("/semesters/{id}/set-current") public ApiResponse<?> currentSemester(Authentication auth, @PathVariable long id) { return ApiResponse.ok("Current semester updated", academics.setCurrent(student(auth), id)); }

    @GetMapping("/courses") public ApiResponse<?> courses(Authentication auth, @RequestParam(required = false) Long semesterId) { return ApiResponse.ok("Operation completed successfully", academics.courses(student(auth), semesterId)); }
    // Authenticated, semester-scoped course search. No database changes.
    @GetMapping("/courses/find-by-code")
    public ApiResponse<?> findCourseByCode(Authentication auth, @RequestParam long semesterId,
                                           @RequestParam String code) {
        return ApiResponse.ok("Course found", academics.findCourseByCode(student(auth), semesterId, code));
    }
    @GetMapping("/courses/search")
    public ApiResponse<?> searchCourses(Authentication auth, @RequestParam long semesterId,
                                        @RequestParam String query) {
        return ApiResponse.ok("Course search completed", academics.searchCourses(student(auth), semesterId, query));
    }
    @GetMapping("/courses/{id}") public ApiResponse<?> course(Authentication auth, @PathVariable long id) { return ApiResponse.ok("Operation completed successfully", academics.course(student(auth), id)); }
    @PostMapping("/courses") public ResponseEntity<?> createCourse(Authentication auth, @Valid @RequestBody CourseRequest value) { return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Course created", academics.createCourse(student(auth), value))); }
    @PutMapping("/courses/{id}") public ApiResponse<?> editCourse(Authentication auth, @PathVariable long id, @Valid @RequestBody CourseRequest value) { return ApiResponse.ok("Course updated", academics.updateCourse(student(auth), id, value)); }
    @DeleteMapping("/courses/{id}") public ApiResponse<?> removeCourse(Authentication auth, @PathVariable long id) { academics.deleteCourse(student(auth), id); return ApiResponse.ok("Course deleted", null); }
    @GetMapping("/courses/{id}/result") public ApiResponse<?> result(Authentication auth, @PathVariable long id) { return ApiResponse.ok("Operation completed successfully", academics.courseResult(student(auth), id)); }
    @PutMapping("/courses/{id}/result") public ApiResponse<?> saveResult(Authentication auth, @PathVariable long id, @Valid @RequestBody CourseResultRequest value) { return ApiResponse.ok("Course result saved", academics.setResult(student(auth), id, value)); }
    @GetMapping("/gpa/semesters/{id}") public ApiResponse<?> gpa(Authentication auth, @PathVariable long id) { return ApiResponse.ok("Operation completed successfully", academics.semesterGpa(student(auth), id)); }
    @GetMapping("/gpa/cgpa") public ApiResponse<?> cgpa(Authentication auth) { return ApiResponse.ok("Operation completed successfully", academics.cgpa(student(auth))); }
}
