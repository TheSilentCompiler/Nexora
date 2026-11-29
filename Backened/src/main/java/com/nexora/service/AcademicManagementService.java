package com.nexora.service;

import com.nexora.dto.request.*;
import com.nexora.exception.ApiException;
import com.nexora.repository.AcademicRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.LocalDate;
import java.util.*;

@Service
public class AcademicManagementService {
    private final AcademicRepository db;

    public AcademicManagementService(AcademicRepository db) { this.db = db; }

    private ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message); }
    private ApiException missing() { return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Academic record not found"); }

    private Map<String, Object> requireSemester(long studentId, long id) {
        return db.semester(studentId, id).orElseThrow(this::missing);
    }

    private Map<String, Object> requireCourse(long studentId, long id) {
        return db.course(studentId, id).orElseThrow(this::missing);
    }

    private boolean yes(Object value) {
        return value instanceof Boolean b ? b : value instanceof Number n && n.intValue() != 0;
    }

    private BigDecimal number(Object value) {
        if (value == null) return null;
        return value instanceof BigDecimal b ? b : new BigDecimal(value.toString());
    }

    private Map<String, Object> semesterResponse(Map<String, Object> raw) {
        LinkedHashMap<String, Object> result = new LinkedHashMap<>(raw);
        result.put("isCurrent", yes(raw.get("isCurrent")));
        return result;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> semesters(long studentId) {
        return db.semesters(studentId).stream().map(this::semesterResponse).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> semester(long studentId, long id) {
        return semesterResponse(requireSemester(studentId, id));
    }

    private void checkSemester(SemesterRequest request) {
        if (request.startDate().isAfter(request.endDate())) throw invalid("End date must not be before start date");
    }

    @Transactional
    public Map<String, Object> createSemester(long studentId, SemesterRequest request) {
        checkSemester(request);
        long id = db.insertSemester(studentId, request);
        if (Boolean.TRUE.equals(request.isCurrent())) db.setCurrent(studentId, id);
        return semester(studentId, id);
    }

    @Transactional
    public Map<String, Object> updateSemester(long studentId, long id, SemesterRequest request) {
        requireSemester(studentId, id);
        checkSemester(request);
        db.updateSemester(studentId, id, request);
        if (Boolean.TRUE.equals(request.isCurrent())) db.setCurrent(studentId, id);
        return semester(studentId, id);
    }

    @Transactional
    public Map<String, Object> setCurrent(long studentId, long id) {
        requireSemester(studentId, id);
        db.setCurrent(studentId, id);
        return semester(studentId, id);
    }

    @Transactional
    public void deleteSemester(long studentId, long id) {
        requireSemester(studentId, id);
        db.deleteSemester(studentId, id);
    }

    private Map<String, Object> courseResponse(Map<String, Object> raw) {
        LinkedHashMap<String, Object> result = new LinkedHashMap<>();
        for (String key : List.of("id", "semesterId", "courseCode", "title", "creditHours", "instructorName",
                "expectedTotalSessions", "minAttendancePercent", "status", "repeatOfCourseId", "color")) {
            result.put(key, raw.get(key));
        }
        if (raw.get("percentage") == null && raw.get("letterGrade") == null && raw.get("isFinal") == null) {
            result.put("result", null);
        } else {
            LinkedHashMap<String, Object> grade = new LinkedHashMap<>();
            grade.put("percentage", raw.get("percentage"));
            grade.put("letterGrade", raw.get("letterGrade"));
            grade.put("gradePoints", raw.get("gradePoints"));
            grade.put("isFinal", yes(raw.get("isFinal")));
            result.put("result", grade);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> courses(long studentId, Long semesterId) {
        if (semesterId != null) requireSemester(studentId, semesterId);
        return db.courses(studentId, semesterId).stream().map(this::courseResponse).toList();
    }

    // Finds a course by code using the team's custom HashTable.
    // Only the signed-in student's selected semester is loaded from MySQL.
    @Transactional(readOnly = true)
    public Map<String, Object> findCourseByCode(long studentId, long semesterId, String code) {
        requireSemester(studentId, semesterId);
        if (code == null || code.isBlank()) throw invalid("Enter a course code");
        if (code.trim().length() > 30) throw invalid("Course code is too long");

        List<Map<String, Object>> rows = db.courses(studentId, semesterId);
        CourseLookup lookup = new HashTableCourseLookup(rows);
        // To use an array later, change the line above to:
        // CourseLookup lookup = new ArrayCourseLookup(rows);
        Map<String, Object> found = lookup.findByCode(code);
        if (found == null) throw missing();
        return courseResponse(found);
    }

    // Search only the logged-in student's selected semester.
    // Hash Table handles exact codes; partial course names/codes use a list scan.
    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchCourses(long studentId, long semesterId, String query) {
        requireSemester(studentId, semesterId);
        if (query == null || query.isBlank()) throw invalid("Enter a course code or name");
        if (query.length() > 100) throw invalid("Search text is too long");

        List<Map<String, Object>> rows = db.courses(studentId, semesterId);
        CourseLookup lookup = new HashTableCourseLookup(rows);
        // Alternative for a future array-only version:
        // CourseLookup lookup = new ArrayCourseLookup(rows);
        return lookup.search(query).stream().map(this::courseResponse).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> course(long studentId, long id) {
        return courseResponse(requireCourse(studentId, id));
    }

    private void checkCourse(long studentId, CourseRequest request, Long editingId) {
        requireSemester(studentId, request.semesterId());
        String status = request.status() == null ? "ACTIVE" : request.status();
        if (!List.of("ACTIVE", "COMPLETED", "WITHDRAWN", "INCOMPLETE").contains(status)) {
            throw invalid("Course status must be ACTIVE, COMPLETED, WITHDRAWN, or INCOMPLETE");
        }
        if (request.repeatOfCourseId() != null) {
            if (request.repeatOfCourseId().equals(editingId)) throw invalid("A course cannot repeat itself");
            requireCourse(studentId, request.repeatOfCourseId());
        }
    }

    @Transactional
    public Map<String, Object> createCourse(long studentId, CourseRequest request) {
        checkCourse(studentId, request, null);
        return course(studentId, db.insertCourse(studentId, request));
    }

    @Transactional
    public Map<String, Object> updateCourse(long studentId, long id, CourseRequest request) {
        requireCourse(studentId, id);
        checkCourse(studentId, request, id);
        db.updateCourse(studentId, id, request);
        return course(studentId, id);
    }

    @Transactional
    public void deleteCourse(long studentId, long id) {
        requireCourse(studentId, id);
        db.deleteCourse(studentId, id);
    }

    @Transactional(readOnly = true)
    public Object courseResult(long studentId, long id) {
        return course(studentId, id).get("result");
    }

    @Transactional
    public Object setResult(long studentId, long courseId, CourseResultRequest request) {
        requireCourse(studentId, courseId);
        String letter = request.letterGrade() == null ? null : request.letterGrade().trim().toUpperCase(Locale.ROOT);
        if ((letter == null || letter.isBlank()) && request.percentage() == null) {
            throw invalid("Provide a letter grade or percentage");
        }
        var mappings = db.gradeMappings(studentId);
        if (mappings.isEmpty()) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "BUSINESS_RULE_VIOLATION", "No university grading scale is configured");
        Map<String, Object> selected = null;
        if (letter != null && !letter.isBlank()) {
            for (var mapping : mappings) {
                if (letter.equals(mapping.get("letterGrade"))) {
                    selected = mapping;
                    break;
                }
            }
        } else {
            for (var mapping : mappings) {
                BigDecimal min = number(mapping.get("minPercentage"));
                BigDecimal max = number(mapping.get("maxPercentage"));
                if (min != null && max != null && request.percentage().compareTo(min) >= 0 && request.percentage().compareTo(max) <= 0) {
                    selected = mapping;
                    break;
                }
            }
        }
        if (selected == null) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "BUSINESS_RULE_VIOLATION", "Grade is not found in the configured grading scale");
        db.saveCourseResult(courseId, ((Number) selected.get("id")).longValue(), request.percentage(), request.isFinal());
        return courseResult(studentId, courseId);
    }

    private boolean counted(Map<String, Object> course) {
        return !List.of("WITHDRAWN", "INCOMPLETE").contains(course.get("status"))
                && yes(course.get("isFinal")) && course.get("gradePoints") != null;
    }

    private BigDecimal points(Map<String, Object> course) {
        return number(course.get("creditHours")).multiply(number(course.get("gradePoints")));
    }

    private BigDecimal output(BigDecimal input) {
        return input.setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> semesterGpa(long studentId, long semesterId) {
        requireSemester(studentId, semesterId);
        var courses = db.courses(studentId, semesterId);
        BigDecimal totalCredits = BigDecimal.ZERO, included = BigDecimal.ZERO, quality = BigDecimal.ZERO;
        List<Map<String, Object>> details = new ArrayList<>();
        for (var course : courses) {
            BigDecimal credits = number(course.get("creditHours"));
            totalCredits = totalCredits.add(credits);
            boolean counts = counted(course);
            if (counts) {
                included = included.add(credits);
                quality = quality.add(points(course));
            }
            LinkedHashMap<String, Object> entry = new LinkedHashMap<>();
            for (String key : List.of("courseCode", "creditHours", "letterGrade", "gradePoints")) entry.put(key, course.get(key));
            entry.put("courseId", course.get("id"));
            entry.put("counted", counts);
            entry.put("reason", counts ? null : course.get("status").equals("WITHDRAWN") || course.get("status").equals("INCOMPLETE")
                    ? course.get("status") : "NO_FINAL_RESULT");
            details.add(entry);
        }
        LinkedHashMap<String, Object> response = new LinkedHashMap<>();
        response.put("semesterId", semesterId);
        response.put("gpa", included.signum() == 0 ? null : output(quality.divide(included, 12, RoundingMode.HALF_UP)));
        response.put("totalCredits", totalCredits);
        response.put("countedCredits", included);
        response.put("qualityPoints", quality);
        response.put("courses", details);
        return response;
    }

    private Long group(long id, Map<Long, Map<String, Object>> byId) {
        Set<Long> seen = new HashSet<>();
        Long cursor = id;
        while (seen.add(cursor) && byId.containsKey(cursor)) {
            Object parent = byId.get(cursor).get("repeatOfCourseId");
            if (!(parent instanceof Number n)) break;
            cursor = n.longValue();
        }
        return cursor;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> cgpa(long studentId) {
        var all = db.courses(studentId, null);
        Map<Long, Map<String, Object>> byId = new HashMap<>();
        for (var course : all) byId.put(((Number) course.get("id")).longValue(), course);
        Map<Long, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (var course : all) {
            long id = ((Number) course.get("id")).longValue();
            groups.computeIfAbsent(group(id, byId), unused -> new ArrayList<>()).add(course);
        }
        String policy = db.repeatPolicy(studentId);
        BigDecimal totalCredits = BigDecimal.ZERO, quality = BigDecimal.ZERO;
        for (var attempts : groups.values()) {
            List<Map<String, Object>> valid = attempts.stream().filter(this::counted).toList();
            if (valid.isEmpty()) continue;
            Map<String, Object> selected = valid.getFirst();
            BigDecimal gradePoints;
            if ("BEST".equals(policy)) {
                selected = valid.stream().max(Comparator.comparing(c -> number(c.get("gradePoints")))).orElseThrow();
                gradePoints = number(selected.get("gradePoints"));
            } else if ("AVERAGE".equals(policy)) {
                BigDecimal sum = BigDecimal.ZERO;
                for (var attempt : valid) sum = sum.add(number(attempt.get("gradePoints")));
                gradePoints = sum.divide(BigDecimal.valueOf(valid.size()), 12, RoundingMode.HALF_UP);
            } else {
                selected = valid.stream().max(Comparator
                        .comparing((Map<String, Object> c) -> ((java.sql.Date) c.get("semesterStartDate")).toLocalDate())
                        .thenComparing(c -> ((Number) c.get("id")).longValue())).orElseThrow();
                gradePoints = number(selected.get("gradePoints"));
            }
            BigDecimal credits = number(selected.get("creditHours"));
            totalCredits = totalCredits.add(credits);
            quality = quality.add(gradePoints.multiply(credits));
        }
        LinkedHashMap<String, Object> response = new LinkedHashMap<>();
        response.put("cgpa", totalCredits.signum() == 0 ? null : output(quality.divide(totalCredits, 12, RoundingMode.HALF_UP)));
        response.put("totalCredits", totalCredits);
        response.put("qualityPoints", quality);
        response.put("repeatPolicy", policy);
        return response;
    }
}
