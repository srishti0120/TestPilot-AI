package com.testpilot.reporting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CoverageReportRepository extends JpaRepository<CoverageReportEntity, UUID> {

    List<CoverageReportEntity> findByExecutionId(UUID executionId);

    boolean existsByExecutionId(UUID executionId);

    void deleteByExecutionId(UUID executionId);
}
