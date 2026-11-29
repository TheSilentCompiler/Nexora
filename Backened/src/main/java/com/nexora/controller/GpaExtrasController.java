package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.repository.AcademicRepository;
import com.nexora.service.AcademicManagementService;
import com.nexora.util.FeatureSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@RestController
@RequestMapping("/api/v1/gpa")
public class GpaExtrasController {
    private final AcademicManagementService academics;
    private final AcademicRepository repository;
    private final JdbcTemplate db;
    public GpaExtrasController(AcademicManagementService academics, AcademicRepository repository, JdbcTemplate db) {
        this.academics=academics;this.repository=repository;this.db=db;
    }
    public record HypotheticalCourse(BigDecimal creditHours, String letterGrade) {}
    public record ProjectionRequest(List<HypotheticalCourse> hypotheticalCourses) {}
    private long student(Authentication auth) { return Long.parseLong(auth.getName()); }
    private static BigDecimal decimal(Object value) {
        return value==null ? BigDecimal.ZERO : value instanceof BigDecimal n ? n : new BigDecimal(value.toString());
    }
    private static BigDecimal round(BigDecimal n) { return n.setScale(2,RoundingMode.HALF_UP); }
    private static BigDecimal average(BigDecimal quality,BigDecimal credits) {
        return credits.signum()==0?null:round(quality.divide(credits,12,RoundingMode.HALF_UP));
    }

    @GetMapping("/summary")
    public ApiResponse<?> summary(Authentication auth) {
        long sid=student(auth);
        Map<String,Object> cgpa=academics.cgpa(sid);
        BigDecimal target=db.queryForObject("SELECT target_cgpa FROM students WHERE id=?",BigDecimal.class,sid);
        List<Map<String,Object>> items=new ArrayList<>();
        for(Map<String,Object> semester:academics.semesters(sid)) {
            long semesterId=((Number)semester.get("id")).longValue();
            Map<String,Object> calculation=academics.semesterGpa(sid,semesterId);
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("semesterId",semesterId);
            row.put("name",semester.get("name"));
            row.put("gpa",calculation.get("gpa"));
            row.put("credits",calculation.get("countedCredits"));
            items.add(row);
        }
        Map<String,Object> data=new LinkedHashMap<>();
        data.put("cgpa",cgpa.get("cgpa"));
        data.put("targetCgpa",target);
        data.put("semesters",items);
        return ApiResponse.ok("GPA summary",data);
    }

    @PostMapping("/projection")
    public ApiResponse<?> projection(Authentication auth,@RequestBody ProjectionRequest input) {
        long sid=student(auth);
        if(input==null||input.hypotheticalCourses()==null||input.hypotheticalCourses().isEmpty()
                ||input.hypotheticalCourses().size()>25) {
            throw FeatureSupport.bad("Provide 1 to 25 hypothetical courses");
        }
        Map<String,BigDecimal> gradePoints=new HashMap<>();
        for(Map<String,Object> mapping:repository.gradeMappings(sid)) {
            gradePoints.put(((String)mapping.get("letterGrade")).toUpperCase(Locale.ROOT),decimal(mapping.get("gradePoints")));
        }
        if(gradePoints.isEmpty())throw FeatureSupport.rule("No grading scale is configured for this student");
        BigDecimal extraCredits=BigDecimal.ZERO,extraQuality=BigDecimal.ZERO;
        for(HypotheticalCourse course:input.hypotheticalCourses()) {
            if(course==null||course.creditHours()==null||course.creditHours().compareTo(BigDecimal.ZERO)<=0
                    ||course.creditHours().compareTo(BigDecimal.valueOf(12))>0)
                throw FeatureSupport.bad("Hypothetical creditHours must be greater than 0 and at most 12");
            String letter=course.letterGrade()==null?"":course.letterGrade().trim().toUpperCase(Locale.ROOT);
            BigDecimal points=gradePoints.get(letter);
            if(points==null)throw FeatureSupport.rule("Grade '"+letter+"' is not in the configured grading scale");
            extraCredits=extraCredits.add(course.creditHours());
            extraQuality=extraQuality.add(course.creditHours().multiply(points));
        }
        Map<String,Object> current=academics.cgpa(sid);
        BigDecimal countedCredits=decimal(current.get("totalCredits"));
        BigDecimal countedQuality=decimal(current.get("qualityPoints"));
        BigDecimal projectedCgpa=average(countedQuality.add(extraQuality),countedCredits.add(extraCredits));

        BigDecimal semesterCredits=BigDecimal.ZERO,semesterQuality=BigDecimal.ZERO;
        for(Map<String,Object> semester:academics.semesters(sid)) {
            if(Boolean.TRUE.equals(semester.get("isCurrent"))) {
                Map<String,Object> calculation=academics.semesterGpa(sid,((Number)semester.get("id")).longValue());
                semesterCredits=decimal(calculation.get("countedCredits"));
                semesterQuality=decimal(calculation.get("qualityPoints"));
                break;
            }
        }
        BigDecimal projectedSemester=average(semesterQuality.add(extraQuality),semesterCredits.add(extraCredits));
        Map<String,Object> response=new LinkedHashMap<>();
        response.put("isProjection",true);
        response.put("projectedCgpa",projectedCgpa);
        response.put("projectedSemesterGpa",projectedSemester);
        return ApiResponse.ok("GPA projection (estimate)",response);
    }
}
