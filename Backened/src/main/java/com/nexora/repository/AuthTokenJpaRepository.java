package com.nexora.repository;

import com.nexora.entity.AuthTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AuthTokenJpaRepository extends JpaRepository<AuthTokenEntity, Long> {
    Optional<AuthTokenEntity> findByTokenHash(String tokenHash);
    List<AuthTokenEntity> findByStudentIdAndTokenTypeAndUsedAtIsNull(Long studentId, AuthTokenEntity.Type tokenType);
}
