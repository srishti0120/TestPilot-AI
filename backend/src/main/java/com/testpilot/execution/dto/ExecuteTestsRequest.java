package com.testpilot.execution.dto;

import com.testpilot.generator.GenerationMode;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ExecuteTestsRequest(
        @NotNull UUID versionId,
        @NotNull UUID suiteId,
        boolean runCoverage,
        boolean runMutation,
        Integer timeoutSeconds
) {
    public ExecuteTestsRequest {
        if (timeoutSeconds == null || timeoutSeconds <= 0) {
            timeoutSeconds = 180;
        }
    }
}