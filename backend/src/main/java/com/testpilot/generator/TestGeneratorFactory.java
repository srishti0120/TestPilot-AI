package com.testpilot.generator;

import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class TestGeneratorFactory {

    private final Map<GenerationMode, TestGenerationStrategy> strategies = new EnumMap<>(GenerationMode.class);

    public TestGeneratorFactory(List<TestGenerationStrategy> strategyList) {
        for (TestGenerationStrategy strategy : strategyList) {
            strategies.put(strategy.mode(), strategy);
        }
    }

    public TestGenerationStrategy getStrategy(GenerationMode mode) {
        GenerationMode resolved = mode != null ? mode : GenerationMode.HYBRID;
        TestGenerationStrategy strategy = strategies.get(resolved);
        if (strategy == null) {
            throw new IllegalArgumentException("Unsupported generation mode: " + resolved);
        }
        return strategy;
    }
}
