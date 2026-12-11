package com.testpilot.project;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectVersionRepository extends JpaRepository<ProjectVersionEntity, UUID> {
    List<ProjectVersionEntity> findByProjectIdOrderByVersionNumberDesc(UUID projectId);

    @Query("SELECT v FROM ProjectVersionEntity v JOIN FETCH v.project p WHERE v.id = :versionId AND p.user.id = :userId")
    Optional<ProjectVersionEntity> findByIdAndUserId(UUID versionId, UUID userId);

    Optional<ProjectVersionEntity> findTopByProjectIdOrderByVersionNumberDesc(UUID projectId);
}
