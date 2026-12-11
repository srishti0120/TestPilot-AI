package com.testpilot.analyzer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AnalyzedMethodRepository extends JpaRepository<AnalyzedMethodEntity, UUID> {
    List<AnalyzedMethodEntity> findByAnalyzedClassIdOrderByStartLineAsc(UUID classId);
}
