package com.nexora.service;

import com.nexora.dto.request.*;
import com.nexora.dto.response.StudentResponse;
import com.nexora.entity.*;
import com.nexora.exception.ApiException;
import com.nexora.repository.*;
import com.nexora.security.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.*;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {
    private final StudentJpaRepository students;
    private final UniversityJpaRepository universities;
    private final AuthTokenJpaRepository authTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptTracker attempts;
    private final JdbcTemplate jdbc;
    private final boolean localDevTokenDelivery;
    private final String dummyHash;
    private final SecureRandom random = new SecureRandom();

    public AuthService(StudentJpaRepository students, UniversityJpaRepository universities,
                       AuthTokenJpaRepository authTokens, PasswordEncoder passwordEncoder,
                       JwtService jwtService, LoginAttemptTracker attempts, JdbcTemplate jdbc,
                       @Value("${nexora.dev.log-tokens:false}") boolean localDevTokenDelivery) {
        this.students = students;
        this.universities = universities;
        this.authTokens = authTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.attempts = attempts;
        this.jdbc = jdbc;
        this.localDevTokenDelivery = localDevTokenDelivery;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public Map<String, Object> register(RegisterRequest req) {
        requireDeliveryForLocalDemo();
        validatePassword(req.password());
        String email = normalizeEmail(req.email());
        String registration = req.registrationId().trim();
        if (students.existsByEmailIgnoreCase(email)) {
            throw fail(HttpStatus.CONFLICT, "DUPLICATE_RESOURCE", "Email is already registered");
        }
        if (students.existsByUniversityIdAndRegistrationIdIgnoreCase(req.universityId(), registration)) {
            throw fail(HttpStatus.CONFLICT, "DUPLICATE_RESOURCE", "Registration ID is already used for this university");
        }
        UniversityEntity university = universities.findById(req.universityId())
                .filter(UniversityEntity::isActive)
                .orElseThrow(() -> fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Select a supported university"));
        validateDepartmentAndProgram(university.getId(), req.departmentId(), req.degreeProgramId());

        StudentEntity student = new StudentEntity();
        student.setFullName(req.fullName().trim());
        student.setEmail(email);
        student.setPasswordHash(passwordEncoder.encode(req.password()));
        student.setUniversityId(university.getId());
        student.setRegistrationId(registration);
        student.setDepartmentId(req.departmentId());
        student.setDegreeProgramId(req.degreeProgramId());
        student.setTimezone(normalizeTimezone(req.timezone()));
        students.saveAndFlush(student);
        issueToken(student, AuthTokenEntity.Type.EMAIL_VERIFICATION);
        return Map.of("studentId", student.getId(), "email", student.getEmail(),
                "emailVerificationRequired", true);
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        AuthTokenEntity token = validToken(rawToken, AuthTokenEntity.Type.EMAIL_VERIFICATION);
        StudentEntity student = students.findById(token.getStudentId())
                .orElseThrow(() -> fail(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Invalid or expired token"));
        student.setEmailVerified(true);
        token.setUsedAt(LocalDateTime.now(ZoneOffset.UTC));
    }

    @Transactional
    public void resendVerification(String email) {
        Optional<StudentEntity> found = students.findByEmailIgnoreCase(normalizeEmail(email));
        if (found.isPresent() && !found.get().isEmailVerified()) {
            requireDeliveryForLocalDemo();
            issueToken(found.get(), AuthTokenEntity.Type.EMAIL_VERIFICATION);
        }
    }

    @Transactional
    public Map<String, Object> login(LoginRequest req) {
        boolean emailLogin = req.email() != null && !req.email().isBlank();
        if (emailLogin == (req.universityId() != null || (req.registrationId() != null && !req.registrationId().isBlank()))) {
            throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Provide either email or universityId with registrationId");
        }
        if (req.password() == null || req.password().isBlank()) {
            throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Password is required");
        }
        String key;
        Optional<StudentEntity> lookup;
        if (emailLogin) {
            String email = normalizeEmail(req.email());
            key = "email:" + email;
            lookup = students.findByEmailIgnoreCase(email);
        } else {
            if (req.universityId() == null || req.universityId() <= 0 || req.registrationId() == null || req.registrationId().isBlank()) {
                throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "University and registration ID are required");
            }
            key = "reg:" + req.universityId() + ":" + req.registrationId().trim().toLowerCase();
            lookup = students.findByUniversityIdAndRegistrationIdIgnoreCase(req.universityId(), req.registrationId().trim());
        }
        Instant now = Instant.now();
        attempts.checkAllowed(key, now);
        String hash = lookup.map(StudentEntity::getPasswordHash).orElse(dummyHash);
        if (!passwordEncoder.matches(req.password(), hash) || lookup.isEmpty() || !lookup.get().isActive()) {
            attempts.recordFailure(key, now);
            throw fail(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials");
        }
        StudentEntity student = lookup.get();
        if (!student.isEmailVerified()) {
            throw fail(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Verify your email before signing in");
        }
        attempts.reset(key);
        student.setLastLoginAt(LocalDateTime.now(ZoneOffset.UTC));
        String universityName = universities.findById(student.getUniversityId())
                .map(UniversityEntity::getName).orElse("Unknown university");
        return Map.of("accessToken", jwtService.createToken(student.getId()),
                "tokenType", "Bearer", "expiresInSeconds", JwtService.EXPIRES_SECONDS,
                "student", StudentResponse.from(student, universityName));
    }

    @Transactional
    public void forgotPassword(String email) {
        Optional<StudentEntity> found = students.findByEmailIgnoreCase(normalizeEmail(email));
        if (found.isPresent()) {
            requireDeliveryForLocalDemo();
            issueToken(found.get(), AuthTokenEntity.Type.PASSWORD_RESET);
        }
    }

    @Transactional
    public void resetPassword(String rawToken, String password) {
        validatePassword(password);
        AuthTokenEntity token = validToken(rawToken, AuthTokenEntity.Type.PASSWORD_RESET);
        StudentEntity student = students.findById(token.getStudentId())
                .orElseThrow(() -> fail(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Invalid or expired token"));
        student.setPasswordHash(passwordEncoder.encode(password));
        token.setUsedAt(LocalDateTime.now(ZoneOffset.UTC));
    }

    @Transactional
    public void changePassword(Long studentId, String oldPassword, String newPassword) {
        StudentEntity student = students.findById(studentId)
                .orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "NOT_FOUND", "Student not found"));
        if (oldPassword == null || !passwordEncoder.matches(oldPassword, student.getPasswordHash())) {
            throw fail(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Current password is incorrect");
        }
        validatePassword(newPassword);
        if (oldPassword.equals(newPassword)) {
            throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "New password must differ from current password");
        }
        student.setPasswordHash(passwordEncoder.encode(newPassword));
    }

    @Transactional(readOnly = true)
    public StudentResponse studentProfile(Long studentId) {
        StudentEntity student = students.findById(studentId)
                .orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "NOT_FOUND", "Student not found"));
        String universityName = universities.findById(student.getUniversityId())
                .map(UniversityEntity::getName).orElse("Unknown university");
        return StudentResponse.from(student, universityName);
    }

    private void validateDepartmentAndProgram(Long universityId, Long deptId, Long programId) {
        if (deptId != null) {
            var found = jdbc.queryForList("SELECT university_id FROM departments WHERE id = ?", Long.class, deptId);
            if (found.isEmpty() || !found.get(0).equals(universityId)) {
                throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Department does not belong to selected university");
            }
        }
        if (programId != null) {
            var found = jdbc.queryForList("SELECT d.university_id FROM degree_programs p JOIN departments d ON p.department_id = d.id WHERE p.id = ?" +
                    (deptId == null ? "" : " AND p.department_id = ?"), Long.class,
                    deptId == null ? new Object[]{programId} : new Object[]{programId, deptId});
            if (found.isEmpty() || !found.get(0).equals(universityId)) {
                throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Degree program does not belong to the selected university/department");
            }
        }
    }

    private void issueToken(StudentEntity student, AuthTokenEntity.Type type) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (AuthTokenEntity older : authTokens.findByStudentIdAndTokenTypeAndUsedAtIsNull(student.getId(), type)) {
            older.setUsedAt(now);
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        AuthTokenEntity token = new AuthTokenEntity();
        token.setStudentId(student.getId());
        token.setTokenHash(hash(raw));
        token.setTokenType(type);
        token.setExpiresAt(now.plus(type == AuthTokenEntity.Type.EMAIL_VERIFICATION ? Duration.ofHours(24) : Duration.ofHours(1)));
        authTokens.save(token);
        if (localDevTokenDelivery) {
            System.out.println("NEXORA LOCAL DEV ONLY - " + type + " token for " + student.getEmail() + ": " + raw);
        }
    }

    private AuthTokenEntity validToken(String raw, AuthTokenEntity.Type expected) {
        if (raw == null || raw.isBlank()) throw fail(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Invalid or expired token");
        AuthTokenEntity token = authTokens.findByTokenHash(hash(raw.trim()))
                .orElseThrow(() -> fail(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Invalid or expired token"));
        if (token.getTokenType() != expected || token.getUsedAt() != null ||
                !token.getExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            throw fail(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Invalid or expired token");
        }
        return token;
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
    private void requireDeliveryForLocalDemo() {
        if (!localDevTokenDelivery) {
            throw fail(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                    "Email delivery is not configured. Enable NEXORA_DEV_LOG_TOKENS=true for local development only.");
        }
    }
    private void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 128) {
            throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Password must contain 8-128 characters");
        }
        boolean letter = false, digit = false;
        for (char c : password.toCharArray()) {
            if (Character.isLetter(c)) letter = true;
            if (Character.isDigit(c)) digit = true;
        }
        if (!letter || !digit) throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Password needs a letter and a digit");
    }
    private String normalizeEmail(String email) { return email.trim().toLowerCase(java.util.Locale.ROOT); }
    private String normalizeTimezone(String zone) {
        try { return ZoneId.of(zone == null || zone.isBlank() ? "Asia/Karachi" : zone.trim()).getId(); }
        catch (DateTimeException ex) { throw fail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid timezone"); }
    }
    private ApiException fail(HttpStatus status, String code, String message) { return new ApiException(status, code, message); }
}
