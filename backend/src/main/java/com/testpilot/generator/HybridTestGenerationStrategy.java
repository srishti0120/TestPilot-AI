package com.testpilot.generator;

import com.testpilot.analyzer.AnalyzedClassEntity;
import org.springframework.stereotype.Component;

@Component
public class HybridTestGenerationStrategy implements TestGenerationStrategy {

    private final RuleBasedTestGenerationStrategy ruleBasedStrategy;
    private final LlmTestGenerationStrategy llmStrategy;

    public HybridTestGenerationStrategy(
            RuleBasedTestGenerationStrategy ruleBasedStrategy,
            LlmTestGenerationStrategy llmStrategy
    ) {
        this.ruleBasedStrategy = ruleBasedStrategy;
        this.llmStrategy = llmStrategy;
    }

    @Override
    public GenerationMode mode() {
        return GenerationMode.HYBRID;
    }

    @Override
    public GeneratedSuiteResult generate(AnalyzedClassEntity targetClass, String originalSourceCode) {
        if (llmStrategy.isLlmConfigured()) {
            GeneratedSuiteResult aiResult = llmStrategy.generate(targetClass, originalSourceCode);
            if ("AI".equals(aiResult.effectiveSource())) {
                return aiResult;
            }
        }
        return ruleBasedStrategy.generate(targetClass, originalSourceCode);
    }
}
