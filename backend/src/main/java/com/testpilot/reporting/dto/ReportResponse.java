package com.testpilot.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record ReportResponse(
        UUID id,
        UUID executionId,
        String format,
        String fileName,
        long sizeBytes,
        Instant createdAt
) {
}
