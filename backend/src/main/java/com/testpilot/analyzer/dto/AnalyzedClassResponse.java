package com.testpilot.analyzer.dto;

import java.util.List;
import java.util.UUID;

public record AnalyzedClassResponse(
        UUID id,
        String relativePath,
        String fqcn,
        String className,
        String packageName,
        String kind,
        List<String> dependencies,
        int methodCount,
        int constructorCount,
        int totalComplexity,
        int maxComplexity,
        String riskLevel,
        List<AnalyzedMethodResponse> methods
) {
}
