package com.nexora.dto.request;

import jakarta.validation.constraints.*;

public record EmailRequest(@NotBlank @Email String email) {}
