package com.testpilot.generator;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class TestCodeValidator {

    private final ParserConfiguration parserConfig;

    public TestCodeValidator() {
        this.parserConfig = new ParserConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21);
    }

    public ValidationResult validateAndExtract(String rawCode) {
        String cleaned = stripMarkdownFences(rawCode);
        if (cleaned.isBlank()) {
            return ValidationResult.invalid("Generated test code is empty.");
        }

        JavaParser parser = new JavaParser(parserConfig);
        ParseResult<CompilationUnit> parseResult = parser.parse(cleaned);
        if (!parseResult.isSuccessful() || parseResult.getResult().isEmpty()) {
            String errors = parseResult.getProblems().stream()
                    .map(p -> p.getMessage())
                    .limit(3)
                    .reduce((a, b) -> a + "; " + b)
                    .orElse("Syntax parse failure");
            return ValidationResult.invalid("JavaParser validation failed: " + errors);
        }

        CompilationUnit cu = parseResult.getResult().get();
        List<ClassOrInterfaceDeclaration> classes = cu.findAll(ClassOrInterfaceDeclaration.class);
        if (classes.isEmpty()) {
            return ValidationResult.invalid("Generated code contains no Java class declaration.");
        }

        List<ExtractedTestMethod> testMethods = new ArrayList<>();
        for (MethodDeclaration method : cu.findAll(MethodDeclaration.class)) {
            boolean hasTestAnnotation = method.getAnnotations().stream()
                    .anyMatch(a -> a.getNameAsString().endsWith("Test")
                            || a.getNameAsString().equals("ParameterizedTest"));
            if (hasTestAnnotation) {
                testMethods.add(new ExtractedTestMethod(method.getNameAsString(), method.toString()));
            }
        }

        if (testMethods.isEmpty()) {
            return ValidationResult.invalid("Generated test class contains zero @Test methods.");
        }

        return new ValidationResult(true, cleaned, null, classes.get(0).getNameAsString(), testMethods);
    }

    public String stripMarkdownFences(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    public record ExtractedTestMethod(String name, String sourceSnippet) {
    }

    public record ValidationResult(
            boolean valid,
            String cleanedCode,
            String errorMessage,
            String testClassName,
            List<ExtractedTestMethod> testMethods
    ) {
        public static ValidationResult invalid(String error) {
            return new ValidationResult(false, "", error, null, List.of());
        }
    }
}
