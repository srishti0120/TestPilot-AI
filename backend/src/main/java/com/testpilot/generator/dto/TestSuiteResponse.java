package com.testpilot.generator.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TestSuiteResponse(
        UUID id,
        UUID versionId,
        String generationMode,
        String targetClassFqcn,
        String testClassName,
        String generatedFilePath,
        String sourceCode,
        boolean compiled,
        String compileError,
        Instant createdAt,
        List<TestCaseResponse> testCases
) {
}
