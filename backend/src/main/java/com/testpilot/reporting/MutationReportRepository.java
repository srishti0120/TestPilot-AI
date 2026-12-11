package com.testpilot.reporting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MutationReportRepository extends JpaRepository<MutationReportEntity, UUID> {

    Optional<MutationReportEntity> findByExecutionId(UUID executionId);

    boolean existsByExecutionId(UUID executionId);

    void deleteByExecutionId(UUID executionId);
}
