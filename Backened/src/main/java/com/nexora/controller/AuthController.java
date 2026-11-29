package com.nexora.controller;

import com.nexora.dto.request.*;
import com.nexora.dto.response.ApiResponse;
import com.nexora.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.ok("Registration successful. Please verify your email.", auth.register(request)));
    }
    @PostMapping("/verify-email")
    public ApiResponse<Void> verify(@Valid @RequestBody TokenRequest request) {
        auth.verifyEmail(request.token());
        return ApiResponse.ok("Email verified successfully", null);
    }
    @PostMapping("/resend-verification")
    public ApiResponse<Void> resend(@Valid @RequestBody EmailRequest request) {
        auth.resendVerification(request.email());
        return ApiResponse.ok("If the account exists and is unverified, verification instructions were sent", null);
    }
    @PostMapping("/login")
    public ApiResponse<?> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok("Login successful", auth.login(request));
    }
    @PostMapping("/forgot-password")
    public ApiResponse<Void> forgot(@Valid @RequestBody EmailRequest request) {
        auth.forgotPassword(request.email());
        return ApiResponse.ok("If the account exists, reset instructions were sent", null);
    }
    @PostMapping("/reset-password")
    public ApiResponse<Void> reset(@Valid @RequestBody ResetPasswordRequest request) {
        auth.resetPassword(request.token(), request.newPassword());
        return ApiResponse.ok("Password reset successfully", null);
    }
    @PostMapping("/change-password")
    public ApiResponse<Void> change(@Valid @RequestBody ChangePasswordRequest request, Authentication authentication) {
        auth.changePassword(Long.valueOf(authentication.getName()), request.currentPassword(), request.newPassword());
        return ApiResponse.ok("Password changed successfully", null);
    }
    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.ok("Signed out. Please discard your token on the client.", null);
    }
}
