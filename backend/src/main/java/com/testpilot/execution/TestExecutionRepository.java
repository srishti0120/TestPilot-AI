package com.testpilot.execution;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TestExecutionRepository extends JpaRepository<TestExecutionEntity, UUID> {

    @Query("SELECT e FROM TestExecutionEntity e JOIN FETCH e.version v JOIN FETCH v.project p WHERE e.id = :executionId AND p.user.id = :userId")
    Optional<TestExecutionEntity> findByIdAndUserId(UUID executionId, UUID userId);

    @Query("SELECT e FROM TestExecutionEntity e JOIN FETCH e.version v JOIN FETCH v.project p WHERE v.id = :versionId AND p.user.id = :userId ORDER BY e.createdAt DESC")
    List<TestExecutionEntity> findByVersionIdAndUserId(UUID versionId, UUID userId);

    List<TestExecutionEntity> findByVersionIdOrderByCreatedAtDesc(UUID versionId);

    List<TestExecutionEntity> findByStatusIn(List<String> statuses);
}