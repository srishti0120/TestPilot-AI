package com.testpilot.generator;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TestSuiteRepository extends JpaRepository<TestSuiteEntity, UUID> {

    @Query("SELECT DISTINCT s FROM TestSuiteEntity s LEFT JOIN FETCH s.testCases WHERE s.version.id = :versionId ORDER BY s.createdAt DESC")
    List<TestSuiteEntity> findByVersionIdWithCases(UUID versionId);

    @Query("SELECT s FROM TestSuiteEntity s JOIN FETCH s.version v JOIN FETCH v.project p WHERE s.id = :suiteId AND p.user.id = :userId")
    Optional<TestSuiteEntity> findByIdAndUserId(UUID suiteId, UUID userId);

    List<TestSuiteEntity> findByVersionId(UUID versionId);
}
