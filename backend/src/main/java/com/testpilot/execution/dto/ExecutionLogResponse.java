package com.testpilot.execution.dto;

import java.time.Instant;
import java.util.UUID;

public record ExecutionLogResponse(
        UUID id,
        UUID executionId,
        long seqNo,
        String stream,
        String message,
        Instant loggedAt
) {
}