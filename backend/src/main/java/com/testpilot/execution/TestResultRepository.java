package com.testpilot.execution;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface TestResultRepository extends JpaRepository<TestResultEntity, UUID> {

    @Query("SELECT r FROM TestResultEntity r WHERE r.execution.id = :executionId ORDER BY r.createdAt ASC")
    List<TestResultEntity> findByExecutionIdOrderByCreatedAtAsc(UUID executionId);

    @Query("SELECT r FROM TestResultEntity r WHERE r.execution.id = :executionId AND r.status IN ('FAILED', 'ERROR')")
    List<TestResultEntity> findFailedResultsByExecutionId(UUID executionId);
}