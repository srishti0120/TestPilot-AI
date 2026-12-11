package com.testpilot.execution.dto;

import com.testpilot.generator.GenerationMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TestExecutionResponse(
        UUID id,
        UUID versionId,
        String status,
        String stage,
        boolean runCoverage,
        boolean runMutation,
        String containerName,
        int totalTests,
        int passedTests,
        int failedTests,
        int errorTests,
        int skippedTests,
        Integer exitCode,
        Long durationMs,
        Instant startedAt,
        Instant finishedAt,
        Instant createdAt
) {
}