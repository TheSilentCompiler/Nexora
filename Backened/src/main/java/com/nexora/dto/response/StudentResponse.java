package com.nexora.dto.response;

import com.nexora.entity.StudentEntity;
import java.math.BigDecimal;

public record StudentResponse(
    Long id, String fullName, String email,
    Long universityId, String universityName, String registrationId,
    Long departmentId, Long degreeProgramId,
    String timezone, boolean emailVerified, boolean enrollmentVerified,
    BigDecimal targetCgpa, boolean emailNotificationsEnabled
) {
    public static StudentResponse from(StudentEntity student, String universityName) {
        return new StudentResponse(student.getId(), student.getFullName(), student.getEmail(),
                student.getUniversityId(), universityName, student.getRegistrationId(),
                student.getDepartmentId(), student.getDegreeProgramId(),
                student.getTimezone(), student.isEmailVerified(), student.isEnrollmentVerified(),
                student.getTargetCgpa(), student.isEmailNotificationsEnabled());
    }
}
