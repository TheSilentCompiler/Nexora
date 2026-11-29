package com.nexora.dto.request;

import jakarta.validation.constraints.*;

public record RegisterRequest(
    @NotBlank @Size(max = 150) String fullName,
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank String password,
    @NotNull @Positive Long universityId,
    @NotBlank @Size(max = 40) String registrationId,
    @Positive Long departmentId,
    @Positive Long degreeProgramId,
    String timezone
) {}
