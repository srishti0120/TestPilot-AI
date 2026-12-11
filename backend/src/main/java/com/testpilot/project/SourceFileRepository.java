package com.testpilot.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SourceFileRepository extends JpaRepository<SourceFileEntity, UUID> {
    List<SourceFileEntity> findByVersionIdOrderByRelativePathAsc(UUID versionId);
    long countByVersionId(UUID versionId);
}
