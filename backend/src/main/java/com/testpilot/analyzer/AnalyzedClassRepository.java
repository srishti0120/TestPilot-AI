package com.testpilot.analyzer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface AnalyzedClassRepository extends JpaRepository<AnalyzedClassEntity, UUID> {

    @Query("SELECT DISTINCT c FROM AnalyzedClassEntity c LEFT JOIN FETCH c.methods WHERE c.sourceFile.version.id = :versionId ORDER BY c.fqcn ASC")
    List<AnalyzedClassEntity> findByVersionIdWithMethods(UUID versionId);

    List<AnalyzedClassEntity> findBySourceFileVersionIdOrderByFqcnAsc(UUID versionId);
}
