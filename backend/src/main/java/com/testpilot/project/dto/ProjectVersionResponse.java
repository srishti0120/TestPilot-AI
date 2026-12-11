package com.testpilot.project.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectVersionResponse(
        UUID id,
        UUID projectId,
        int versionNumber,
        String originalFilename,
        String zipChecksum,
        long sizeBytes,
        int fileCount,
        int javaFileCount,
        String buildTool,
        String analysisStatus,
        Instant uploadedAt
) {
}
