package com.nexora.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CourseRequest(
        @NotNull @Positive Long semesterId,
        @NotBlank @Size(max = 30) String courseCode,
        @NotBlank @Size(max = 150) String title,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) @DecimalMax("12.0") BigDecimal creditHours,
        @Size(max = 100) String instructorName,
        @Positive Integer expectedTotalSessions,
        @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal minAttendancePercent,
        String status,
        Long repeatOfCourseId,
        @Pattern(regexp = "#[A-Fa-f0-9]{6}") String color) {}
