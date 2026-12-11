package com.testpilot.reporting.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RegressionResponse(
        UUID id,
        UUID projectId,
        UUID baseVersionId,
        UUID targetVersionId,
        String status,
        double coverageDelta,
        List<String> modifiedFiles,
        List<MethodChange> addedMethods,
        List<MethodChange> deletedMethods,
        List<MethodChange> modifiedMethods,
        List<CodeChange> codeChanges,
        List<TestComparison> testComparisons,
        List<Object> diffs,
        Instant createdAt
) {
    public record MethodChange(String className, String methodName, String signature, String changeType) {
    }

    public record CodeChange(String type, String className, String methodName, String signature) {
    }

    public record TestComparison(
            String id,
            String className,
            String methodName,
            String status,
            String baseStatus,
            String targetStatus,
            long baseDurationMs,
            long targetDurationMs,
            String error
    ) {
    }
}
