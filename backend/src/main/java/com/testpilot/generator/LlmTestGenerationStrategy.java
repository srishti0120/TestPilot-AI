package com.testpilot.generator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.analyzer.AnalyzedClassEntity;
import com.testpilot.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Configurable LLM test generator with JavaParser syntax verification, retry feedback,
 * and automatic deterministic fallback to RuleBasedTestGenerationStrategy.
 */
@Component
public class LlmTestGenerationStrategy implements TestGenerationStrategy {

    private static final Logger log = LoggerFactory.getLogger(LlmTestGenerationStrategy.class);
    private static final int MAX_ATTEMPTS = 2;

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final TestCodeValidator codeValidator;
    private final RuleBasedTestGenerationStrategy fallbackStrategy;
    private final HttpClient httpClient;

    public LlmTestGenerationStrategy(
            AppProperties appProperties,
            ObjectMapper objectMapper,
            TestCodeValidator codeValidator,
            RuleBasedTestGenerationStrategy fallbackStrategy
    ) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.codeValidator = codeValidator;
        this.fallbackStrategy = fallbackStrategy;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    @Override
    public GenerationMode mode() {
        return GenerationMode.AI;
    }

    @Override
    public GeneratedSuiteResult generate(AnalyzedClassEntity targetClass, String originalSourceCode) {
        if (!isLlmConfigured()) {
            return fallback(targetClass, originalSourceCode,
                    "AI provider disabled or API key not configured; used rule-based fallback.");
        }

        String packageName = targetClass.getPackageName() == null ? "" : targetClass.getPackageName();
        String expectedTestClassName = targetClass.getClassName() + "AiTest";
        String packagePath = packageName.isBlank() ? "" : packageName.replace('.', '/') + "/";
        String filePath = "src/test/java/" + packagePath + expectedTestClassName + ".java";

        String feedbackError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                String prompt = buildPrompt(targetClass, originalSourceCode, expectedTestClassName, feedbackError);
                String rawCompletion = callLlmApi(prompt);
                TestCodeValidator.ValidationResult validation = codeValidator.validateAndExtract(rawCompletion);
                if (validation.valid()) {
                    List<GeneratedCase> cases = validation.testMethods().stream()
                            .map(tm -> new GeneratedCase(
                                    null,
                                    tm.name(),
                                    "AI_BEHAVIORAL",
                                    "AI",
                                    tm.sourceSnippet().contains("EXPLICIT")
                                            ? ExpectationType.EXPLICIT
                                            : ExpectationType.INFERRED,
                                    tm.sourceSnippet()
                            ))
                            .toList();
                    return new GeneratedSuiteResult(
                            targetClass.getFqcn(),
                            validation.testClassName(),
                            filePath,
                            validation.cleanedCode(),
                            "AI",
                            cases,
                            null
                    );
                }
                feedbackError = validation.errorMessage();
                log.warn("LLM generation attempt {} failed validation for {}: {}",
                        attempt, targetClass.getFqcn(), feedbackError);
            } catch (Exception ex) {
                log.warn("LLM call failed on attempt {} for {}: {}", attempt, targetClass.getFqcn(), ex.getMessage());
                feedbackError = ex.getMessage();
            }
        }

        return fallback(targetClass, originalSourceCode,
                "AI generation failed validation or API call (" + feedbackError + "); used rule-based fallback.");
    }

    protected boolean isLlmConfigured() {
        AppProperties.Llm llm = appProperties.getLlm();
        return llm.isEnabled() && llm.getApiKey() != null && !llm.getApiKey().isBlank();
    }

    protected String callLlmApi(String userPrompt) throws Exception {
        AppProperties.Llm llm = appProperties.getLlm();
        String endpoint = llm.getBaseUrl().replaceAll("/+$", "") + "/chat/completions";

        Map<String, Object> body = Map.of(
                "model", llm.getModel(),
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content",
                                "You are a senior Java test engineer. Output ONLY valid, compilable Java 21 JUnit 5 source code with no markdown explanation."),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(llm.getTimeoutSeconds()))
                .header("Authorization", "Bearer " + llm.getApiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("LLM API returned HTTP " + response.statusCode());
        }

        JsonNode root = objectMapper.readTree(response.body());
        return root.path("choices").path(0).path("message").path("content").asText("");
    }

    private String buildPrompt(
            AnalyzedClassEntity targetClass,
            String sourceCode,
            String testClassName,
            String previousError
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Generate a complete JUnit 5 test class named ").append(testClassName)
                .append(" for ").append(targetClass.getFqcn()).append(".\n")
                .append("Requirements:\n")
                .append("- Use package ").append(targetClass.getPackageName() == null ? "" : targetClass.getPackageName()).append(".\n")
                .append("- Use org.junit.jupiter.api.Test and static org.junit.jupiter.api.Assertions.*.\n")
                .append("- Cover edge cases: boundary values, negative/zero inputs, nulls, empty strings/collections, and thrown exceptions.\n")
                .append("- Comment each @Test method with // EXPLICIT or // INFERRED depending on whether the behavior is explicitly enforced in the source.\n");
        if (previousError != null) {
            sb.append("- Fix this syntax error from your previous attempt: ").append(previousError).append("\n");
        }
        sb.append("\nSource code:\n").append(sourceCode);
        return sb.toString();
    }

    private GeneratedSuiteResult fallback(AnalyzedClassEntity targetClass, String originalSourceCode, String reason) {
        GeneratedSuiteResult fb = fallbackStrategy.generate(targetClass, originalSourceCode);
        return new GeneratedSuiteResult(
                fb.targetClassFqcn(),
                fb.testClassName(),
                fb.generatedFilePath(),
                fb.sourceCode(),
                "RULE_BASED_FALLBACK",
                fb.cases(),
                reason
        );
    }
}
