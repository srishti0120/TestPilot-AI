package com.testpilot.analyzer.dto;

import java.util.List;
import java.util.UUID;

public record AnalyzedMethodResponse(
        UUID id,
        String signature,
        String methodName,
        boolean constructor,
        String returnType,
        List<ParameterInfo> parameters,
        List<String> modifiers,
        List<String> thrownExceptions,
        List<String> methodCalls,
        int cyclomaticComplexity,
        int branchCount,
        int loopCount,
        int exceptionBlockCount,
        String riskLevel,
        int startLine,
        int endLine
) {
}
