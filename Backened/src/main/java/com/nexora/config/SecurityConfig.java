package com.nexora.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexora.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Configuration
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtFilter,
                                                    ObjectMapper mapper) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/v1/health", "/api/v1/universities",
                    "/api/v1/universities/*/departments", "/api/v1/departments/*/degree-programs",
                    "/api/v1/universities/*/grading-scale", "/api/v1/universities/*/attendance-policy").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/verify-email",
                    "/api/v1/auth/resend-verification", "/api/v1/auth/login",
                    "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password").permitAll()
                .requestMatchers("/api/v1/semesters", "/api/v1/semesters/**",
                    "/api/v1/courses", "/api/v1/courses/**", "/api/v1/assessment-items/**", "/api/v1/gpa/**",
                    "/api/v1/attendance-sessions", "/api/v1/attendance-sessions/**", "/api/v1/attendance/**",
                    "/api/v1/assignments", "/api/v1/assignments/**", "/api/v1/personal-tasks", "/api/v1/personal-tasks/**",
                    "/api/v1/scheduler/**", "/api/v1/quizzes", "/api/v1/quizzes/**", "/api/v1/habits", "/api/v1/habits/**",
                    "/api/v1/calendar/**", "/api/v1/notifications", "/api/v1/notifications/**", "/api/v1/dsa/**",
                    "/api/v1/fitness-activities", "/api/v1/fitness-activities/**", "/api/v1/fitness/**", "/api/v1/analytics/**",
                    "/api/v1/integrations", "/api/v1/integrations/**").authenticated()
                .requestMatchers("/api/v1/students/me", "/api/v1/students/me/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/change-password", "/api/v1/auth/logout").authenticated()
                .anyRequest().denyAll())
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((req, res, ex) -> writeError(res, mapper, 401, "UNAUTHENTICATED", "Authentication required"))
                .accessDeniedHandler((req, res, ex) -> writeError(res, mapper, 403, "FORBIDDEN", "Access denied")))
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable())
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private void writeError(HttpServletResponse response, ObjectMapper mapper, int status,
                            String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        mapper.writeValue(response.getWriter(), Map.of("success", false, "message", message,
                "errorCode", code, "errors", List.of(), "timestamp", Instant.now().toString()));
    }
}
