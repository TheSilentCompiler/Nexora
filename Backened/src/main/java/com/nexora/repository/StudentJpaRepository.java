package com.nexora.repository;

import com.nexora.entity.StudentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface StudentJpaRepository extends JpaRepository<StudentEntity, Long> {
    Optional<StudentEntity> findByEmailIgnoreCase(String email);
    Optional<StudentEntity> findByUniversityIdAndRegistrationIdIgnoreCase(Long universityId, String registrationId);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUniversityIdAndRegistrationIdIgnoreCase(Long universityId, String registrationId);
}
