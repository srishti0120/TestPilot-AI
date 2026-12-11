package com.testpilot.execution;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface ExecutionLogRepository extends JpaRepository<ExecutionLogEntity, UUID> {

    @Query("SELECT l FROM ExecutionLogEntity l WHERE l.execution.id = :executionId ORDER BY l.seqNo ASC")
    List<ExecutionLogEntity> findByExecutionIdOrderBySeqNoAsc(UUID executionId);

    @Query("SELECT l FROM ExecutionLogEntity l WHERE l.execution.id = :executionId AND l.seqNo > :seqNo ORDER BY l.seqNo ASC")
    List<ExecutionLogEntity> findByExecutionIdAndSeqNoGreaterThan(UUID executionId, long seqNo);
}