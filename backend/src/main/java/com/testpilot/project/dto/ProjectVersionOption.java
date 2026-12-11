package com.testpilot.project.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectVersionOption(
        UUID id,
        UUID projectId,
        String projectName,
        int versionNumber,
        String originalFilename,
        String analysisStatus,
        Instant uploadedAt
) {
}
