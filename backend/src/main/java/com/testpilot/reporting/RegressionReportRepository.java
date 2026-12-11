package com.testpilot.reporting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RegressionReportRepository extends JpaRepository<RegressionReportEntity, UUID> {

    List<RegressionReportEntity> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
