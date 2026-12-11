package com.testpilot.analyzer.dto;

import java.util.List;

public record RiskFinding(
        String classFqcn,
        String methodName,
        String riskLevel,
        int cyclomaticComplexity,
        int branchCount,
        List<String> riskFactors
) {
}
