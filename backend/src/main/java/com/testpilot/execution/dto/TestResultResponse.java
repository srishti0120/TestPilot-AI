package com.testpilot.execution.dto;

import java.time.Instant;
import java.util.UUID;

public record TestResultResponse(
        UUID id,
        UUID executionId,
        UUID testCaseId,
        String className,
        String methodName,
        String status,
        long durationMs,
        String errorType,
        String errorMessage,
        String stackTrace,
        Instant createdAt
) {
}