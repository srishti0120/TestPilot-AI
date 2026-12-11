package com.testpilot.generator;

import com.testpilot.analyzer.AnalyzedClassEntity;

import java.util.List;
import java.util.UUID;

public interface TestGenerationStrategy {

    GenerationMode mode();

    GeneratedSuiteResult generate(AnalyzedClassEntity targetClass, String originalSourceCode);

    record GeneratedSuiteResult(
            String targetClassFqcn,
            String testClassName,
            String generatedFilePath,
            String sourceCode,
            String effectiveSource,
            List<GeneratedCase> cases,
            String fallbackReason
    ) {
    }

    record GeneratedCase(
            UUID targetMethodId,
            String testName,
            String category,
            String generationSource,
            ExpectationType expectationType,
            String sourceSnippet
    ) {
    }
}
