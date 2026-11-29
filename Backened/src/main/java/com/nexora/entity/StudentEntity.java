package com.nexora.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(name = "students")
public class StudentEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "university_id", nullable = false) private Long universityId;
    @Column(name = "department_id") private Long departmentId;
    @Column(name = "degree_program_id") private Long degreeProgramId;
    @Column(name = "registration_id", nullable = false) private String registrationId;
    @Column(name = "full_name", nullable = false) private String fullName;
    @Column(name = "email", nullable = false) private String email;
    @Column(name = "password_hash", nullable = false) private String passwordHash;
    @Column(name = "email_verified", nullable = false) private boolean emailVerified;
    @Column(name = "enrollment_verified", nullable = false) private boolean enrollmentVerified;
    @Column(name = "timezone", nullable = false) private String timezone = "Asia/Karachi";
    @Column(name = "is_active", nullable = false) private boolean active = true;
    @Column(name = "last_login_at") private LocalDateTime lastLoginAt;
    @Column(name = "target_cgpa") private BigDecimal targetCgpa;
    @Column(name = "email_notifications_enabled") private boolean emailNotificationsEnabled;

    public Long getId() { return id; }
    public Long getUniversityId() { return universityId; }
    public void setUniversityId(Long universityId) { this.universityId = universityId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public Long getDegreeProgramId() { return degreeProgramId; }
    public void setDegreeProgramId(Long degreeProgramId) { this.degreeProgramId = degreeProgramId; }
    public String getRegistrationId() { return registrationId; }
    public void setRegistrationId(String registrationId) { this.registrationId = registrationId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public boolean isEmailVerified() { return emailVerified; }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }
    public boolean isEnrollmentVerified() { return enrollmentVerified; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public boolean isActive() { return active; }
    public BigDecimal getTargetCgpa() { return targetCgpa; }
    public void setTargetCgpa(BigDecimal targetCgpa) { this.targetCgpa = targetCgpa; }
    public boolean isEmailNotificationsEnabled() { return emailNotificationsEnabled; }
    public void setEmailNotificationsEnabled(boolean emailNotificationsEnabled) { this.emailNotificationsEnabled = emailNotificationsEnabled; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(LocalDateTime lastLoginAt) { this.lastLoginAt = lastLoginAt; }
}
