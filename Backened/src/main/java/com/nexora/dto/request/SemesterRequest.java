package com.nexora.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record SemesterRequest(
        @NotBlank @Size(max = 80) String name,
        @Min(1) @Max(20) Integer semesterNumber,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @DecimalMin("0.0") @DecimalMax("4.0") BigDecimal targetGpa,
        Boolean isCurrent) {}
