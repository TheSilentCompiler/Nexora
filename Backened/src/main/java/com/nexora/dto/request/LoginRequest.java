package com.nexora.dto.request;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(String email, Long universityId, String registrationId, @NotBlank String password) {}
