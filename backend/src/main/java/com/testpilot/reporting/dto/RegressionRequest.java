package com.testpilot.reporting.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record RegressionRequest(
        @NotNull(message = "Base version is required") UUID baseVersionId,
        @NotNull(message = "Target version is required") UUID targetVersionId
) {
}
