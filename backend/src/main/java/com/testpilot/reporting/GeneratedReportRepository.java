package com.testpilot.reporting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GeneratedReportRepository extends JpaRepository<GeneratedReportEntity, UUID> {

    List<GeneratedReportEntity> findByExecutionIdOrderByCreatedAtDesc(UUID executionId);

    void deleteByExecutionId(UUID executionId);
}
