package com.testpilot.analyzer.dto;

import java.util.List;
import java.util.UUID;

public record AnalysisSummaryResponse(
        UUID versionId,
        String analysisStatus,
        int totalClasses,
        int totalInterfaces,
        int totalMethods,
        int totalConstructors,
        int totalBranches,
        double averageComplexity,
        int maxComplexity,
        int highRiskMethodCount,
        List<RiskFinding> testingRisks,
        List<AnalyzedClassResponse> classes
) {
}
