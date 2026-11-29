package com.nexora.repository;

import com.nexora.entity.UniversityEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface UniversityJpaRepository extends JpaRepository<UniversityEntity, Long> {
    List<UniversityEntity> findByActiveTrueOrderByNameAsc();
}
