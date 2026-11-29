package com.nexora.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CourseResultRequest(
        @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal percentage,
        @Size(max = 3) String letterGrade,
        boolean isFinal) {}
