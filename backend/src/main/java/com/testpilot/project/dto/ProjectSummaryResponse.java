package com.testpilot.project.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectSummaryResponse(
        UUID id,
        String name,
        String description,
        int latestVersionNumber,
        UUID latestVersionId,
        String latestAnalysisStatus,
        int versionCount,
        Instant createdAt,
        Instant updatedAt
) {
}
