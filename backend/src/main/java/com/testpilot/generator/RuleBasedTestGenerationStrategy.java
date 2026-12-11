package com.testpilot.generator;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.analyzer.AnalyzedClassEntity;
import com.testpilot.analyzer.AnalyzedMethodEntity;
import com.testpilot.analyzer.dto.ParameterInfo;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic rule-based JUnit 5 test generator covering boundary values, nulls,
 * zero/negative inputs, empty strings/collections/arrays, branches, and exception scenarios.
 */
@Component
public class RuleBasedTestGenerationStrategy implements TestGenerationStrategy {

    private final ObjectMapper objectMapper;

    public RuleBasedTestGenerationStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public GenerationMode mode() {
        return GenerationMode.RULE_BASED;
    }

    @Override
    public GeneratedSuiteResult generate(AnalyzedClassEntity targetClass, String originalSourceCode) {
        String packageName = targetClass.getPackageName() == null ? "" : targetClass.getPackageName();
        String className = referenceName(targetClass);
        String testClassName = targetClass.getClassName() + "TestPilotTest";
        String packagePath = packageName.isBlank() ? "" : packageName.replace('.', '/') + "/";
        String filePath = "src/test/java/" + packagePath + testClassName + ".java";

        String instanceExpr = buildInstanceExpression(targetClass);
        List<GeneratedCase> generatedCases = new ArrayList<>();
        StringBuilder methodsBuilder = new StringBuilder();
        Set<String> usedNames = new HashSet<>();

        List<AnalyzedMethodEntity> targetMethods = targetClass.getMethods().stream()
                .filter(m -> !m.isConstructor())
                .filter(m -> !readStringList(m.getModifiersJson()).contains("private"))
                .filter(m -> !readStringList(m.getModifiersJson()).contains("abstract"))
                .toList();

        for (AnalyzedMethodEntity method : targetMethods) {
            List<ParameterInfo> params = readParameters(method.getParametersJson());
            List<String> modifiers = readStringList(method.getModifiersJson());
            List<String> thrown = readStringList(method.getThrowsJson());
            boolean isStatic = modifiers.contains("static");
            String receiver = isStatic ? className : "subject";

            // 1. Baseline representative test
            appendTestMethod(
                    generatedCases, methodsBuilder, usedNames, method,
                    uniqueName(usedNames, method.getMethodName() + "_baseline"),
                    "NORMAL_BASELINE",
                    ExpectationType.INFERRED,
                    buildInvocationBody(isStatic ? null : instanceExpr, receiver, method, params, ValueProfile.BASELINE, false)
            );

            // 2. Numeric zero & negative boundary cases
            if (hasNumericParam(params)) {
                appendTestMethod(
                        generatedCases, methodsBuilder, usedNames, method,
                        uniqueName(usedNames, method.getMethodName() + "_zeroBoundary"),
                        "ZERO_VALUE",
                        thrown.isEmpty() ? ExpectationType.INFERRED : ExpectationType.EXPLICIT,
                        buildInvocationBody(isStatic ? null : instanceExpr, receiver, method, params, ValueProfile.ZERO, !thrown.isEmpty())
                );
                appendTestMethod(
                        generatedCases, methodsBuilder, usedNames, method,
                        uniqueName(usedNames, method.getMethodName() + "_negativeBoundary"),
                        "NEGATIVE_VALUE",
                        thrown.isEmpty() ? ExpectationType.INFERRED : ExpectationType.EXPLICIT,
                        buildInvocationBody(isStatic ? null : instanceExpr, receiver, method, params, ValueProfile.NEGATIVE, !thrown.isEmpty())
                );
                appendTestMethod(
                        generatedCases, methodsBuilder, usedNames, method,
                        uniqueName(usedNames, method.getMethodName() + "_extremeBoundary"),
                        "BOUNDARY_EXTREME",
                        ExpectationType.INFERRED,
                        buildInvocationBody(isStatic ? null : instanceExpr, receiver, method, params, ValueProfile.EXTREME, true)
                );
            }

            // 3. String empty & blank cases
            if (hasParamType(params, "String")) {
                appendTestMethod(
                        generatedCases, methodsBuilder, usedNames, method,
                        uniqueName(usedNames, method.getMethodName() + "_emptyString"),
                        "EMPTY_STRING",
                        thrown.isEmpty() ? ExpectationType.INFERRED : ExpectationType.EXPLICIT,
                        buildInvocationBody(isStatic ? null : instanceExpr, receiver, method, params, ValueProfile.EMPTY, !thrown.isEmpty())
                );
            }

            // 4. Collection & array boundary cases
            if (hasCollectionOrArrayParam(params)) {
                appendTestMethod(
                        generatedCases, methodsBuilder, usedNames, method,
                        uniqueName(usedNames, method.getMethodName() + "_emptyCollectionOrArray"),
                        "EMPTY_COLLECTION_OR_ARRAY",
                        ExpectationType.INFERRED,
                        buildInvocationBody(isStatic ? null : instanceExpr, receiver, method, params, ValueProfile.EMPTY, true)
                );
            }

            // 5. Null input scenario for reference parameters
            if (hasReferenceParam(params)) {
                ExpectationType nullExpectation = (!thrown.isEmpty() || method.getExceptionBlockCount() > 0)
                        ? ExpectationType.EXPLICIT
                        : ExpectationType.INFERRED;
                appendTestMethod(
                        generatedCases, methodsBuilder, usedNames, method,
                        uniqueName(usedNames, method.getMethodName() + "_nullInput"),
                        "NULL_HANDLING",
                        nullExpectation,
                        buildInvocationBody(isStatic ? null : instanceExpr, receiver, method, params, ValueProfile.NULL, true)
                );
            }
        }

        if (generatedCases.isEmpty()) {
            String fallbackName = uniqueName(usedNames, "classLoadsSuccessfully");
            String body = "        assertNotNull(" + className + ".class);\n";
            String snippet = formatTestMethod(fallbackName, "SMOKE", ExpectationType.INFERRED, body);
            methodsBuilder.append(snippet).append("\n");
            generatedCases.add(new GeneratedCase(
                    null, fallbackName, "SMOKE", "RULE_BASED", ExpectationType.INFERRED, snippet
            ));
        }

        StringBuilder fullCode = new StringBuilder();
        if (!packageName.isBlank()) {
            fullCode.append("package ").append(packageName).append(";\n\n");
        }
        fullCode.append("import org.junit.jupiter.api.Test;\n");
        fullCode.append("import java.util.*;\n");
        fullCode.append("import static org.junit.jupiter.api.Assertions.*;\n\n");
        fullCode.append("/**\n");
        fullCode.append(" * Auto-generated by TestPilot AI (Rule-Based Strategy) for ").append(targetClass.getFqcn()).append(".\n");
        fullCode.append(" */\n");
        fullCode.append("public class ").append(testClassName).append(" {\n\n");
        fullCode.append(methodsBuilder);
        fullCode.append("}\n");

        return new GeneratedSuiteResult(
                targetClass.getFqcn(),
                testClassName,
                filePath,
                fullCode.toString(),
                "RULE_BASED",
                generatedCases,
                null
        );
    }

    private void appendTestMethod(
            List<GeneratedCase> cases,
            StringBuilder methodsBuilder,
            Set<String> usedNames,
            AnalyzedMethodEntity targetMethod,
            String testName,
            String category,
            ExpectationType expectationType,
            String body
    ) {
        String snippet = formatTestMethod(testName, category, expectationType, body);
        methodsBuilder.append(snippet).append("\n");
        cases.add(new GeneratedCase(
                targetMethod.getId(),
                testName,
                category,
                "RULE_BASED",
                expectationType,
                snippet
        ));
    }

    private String formatTestMethod(String testName, String category, ExpectationType expectationType, String body) {
        return "    @Test\n"
                + "    // Category: " + category + " | Expectation: " + expectationType.name() + "\n"
                + "    void " + testName + "() throws Exception {\n"
                + body
                + "    }\n";
    }

    private String buildInvocationBody(
            String instanceExpr,
            String receiver,
            AnalyzedMethodEntity method,
            List<ParameterInfo> params,
            ValueProfile profile,
            boolean guardUnexpectedRuntime
    ) {
        StringBuilder sb = new StringBuilder();
        if (instanceExpr != null) {
            sb.append("        ").append(referenceName(method.getAnalyzedClass()))
                    .append(" subject = ").append(instanceExpr).append(";\n");
        }

        List<String> args = params.stream()
                .map(p -> sampleValue(p.type(), profile))
                .toList();
        String call = receiver + "." + method.getMethodName() + "(" + String.join(", ", args) + ")";
        boolean isVoid = "void".equals(method.getReturnType());

        if (guardUnexpectedRuntime) {
            sb.append("        try {\n");
            if (isVoid) {
                sb.append("            ").append(call).append(";\n");
            } else {
                sb.append("            var result = ").append(call).append(";\n");
                if (!isPrimitive(method.getReturnType())) {
                    sb.append("            assertNotNull(result, \"Expected non-null return or explicit validation exception\");\n");
                }
            }
            sb.append("        } catch (IllegalArgumentException | IllegalStateException expected) {\n");
            sb.append("            assertNotNull(expected.getMessage());\n");
            sb.append("        }\n");
        } else {
            if (isVoid) {
                sb.append("        assertDoesNotThrow(() -> ").append(call).append(");\n");
            } else {
                sb.append("        var result = ").append(call).append(";\n");
                if (!isPrimitive(method.getReturnType())) {
                    sb.append("        assertNotNull(result);\n");
                }
            }
        }
        return sb.toString();
    }

    private String buildInstanceExpression(AnalyzedClassEntity cls) {
        List<AnalyzedMethodEntity> ctors = cls.getMethods().stream()
                .filter(AnalyzedMethodEntity::isConstructor)
                .filter(c -> !readStringList(c.getModifiersJson()).contains("private"))
                .toList();

        if (ctors.isEmpty()) {
            return "new " + referenceName(cls) + "()";
        }

        AnalyzedMethodEntity simplest = ctors.stream()
                .min((a, b) -> Integer.compare(
                        readParameters(a.getParametersJson()).size(),
                        readParameters(b.getParametersJson()).size()))
                .orElse(ctors.get(0));

        List<ParameterInfo> ctorParams = readParameters(simplest.getParametersJson());
        List<String> args = ctorParams.stream()
                .map(p -> sampleValue(p.type(), ValueProfile.BASELINE))
                .toList();
        return "new " + referenceName(cls) + "(" + String.join(", ", args) + ")";
    }

    /**
     * Simple name for top-level classes and an Outer.Inner reference for nested types,
     * both of which resolve from the class's own package.
     */
    private String referenceName(AnalyzedClassEntity cls) {
        String packageName = cls.getPackageName();
        String fqcn = cls.getFqcn();
        if (packageName != null && !packageName.isBlank() && fqcn.startsWith(packageName + ".")) {
            return fqcn.substring(packageName.length() + 1);
        }
        return cls.getClassName();
    }

    private String sampleValue(String rawType, ValueProfile profile) {
        String type = rawType == null ? "" : rawType.trim();
        if (profile == ValueProfile.NULL && !isPrimitive(type)) {
            return "(" + stripGenerics(type) + ") null";
        }
        return switch (type) {
            case "int", "Integer" -> switch (profile) {
                case ZERO -> "0";
                case NEGATIVE -> "-1";
                case EXTREME -> "Integer.MAX_VALUE";
                default -> "5";
            };
            case "long", "Long" -> switch (profile) {
                case ZERO -> "0L";
                case NEGATIVE -> "-1L";
                case EXTREME -> "Long.MAX_VALUE";
                default -> "5L";
            };
            case "double", "Double" -> switch (profile) {
                case ZERO -> "0.0";
                case NEGATIVE -> "-1.0";
                case EXTREME -> "Double.MAX_VALUE";
                default -> "10.5";
            };
            case "float", "Float" -> switch (profile) {
                case ZERO -> "0.0f";
                case NEGATIVE -> "-1.0f";
                case EXTREME -> "Float.MAX_VALUE";
                default -> "10.5f";
            };
            case "short", "Short" -> "(short) " + (profile == ValueProfile.ZERO ? "0" : profile == ValueProfile.NEGATIVE ? "-1" : "2");
            case "byte", "Byte" -> "(byte) " + (profile == ValueProfile.ZERO ? "0" : "1");
            case "boolean", "Boolean" -> profile == ValueProfile.ZERO || profile == ValueProfile.NEGATIVE ? "false" : "true";
            case "char", "Character" -> profile == ValueProfile.EMPTY ? "'\\0'" : "'A'";
            case "String" -> profile == ValueProfile.EMPTY ? "\"\"" : "\"sample\"";
            case "BigDecimal", "java.math.BigDecimal" -> profile == ValueProfile.ZERO
                    ? "java.math.BigDecimal.ZERO"
                    : profile == ValueProfile.NEGATIVE
                    ? "java.math.BigDecimal.valueOf(-1)"
                    : "java.math.BigDecimal.TEN";
            default -> sampleComplexType(type, profile);
        };
    }

    private String sampleComplexType(String type, ValueProfile profile) {
        if (type.endsWith("[]")) {
            String base = type.substring(0, type.length() - 2).trim();
            if (profile == ValueProfile.EMPTY) {
                return "new " + base + "[0]";
            }
            return "new " + base + "[]{" + sampleValue(base, ValueProfile.BASELINE) + "}";
        }
        if (type.startsWith("List<") || type.equals("List") || type.startsWith("Collection<")) {
            return profile == ValueProfile.EMPTY ? "Collections.emptyList()" : "new ArrayList<>()";
        }
        if (type.startsWith("Set<") || type.equals("Set")) {
            return profile == ValueProfile.EMPTY ? "Collections.emptySet()" : "new HashSet<>()";
        }
        if (type.startsWith("Map<") || type.equals("Map")) {
            return profile == ValueProfile.EMPTY ? "Collections.emptyMap()" : "new HashMap<>()";
        }
        if (type.startsWith("Optional<") || type.equals("Optional")) {
            return "Optional.empty()";
        }
        return "null";
    }

    private String stripGenerics(String type) {
        int idx = type.indexOf('<');
        return idx > 0 ? type.substring(0, idx) : type;
    }

    private boolean isPrimitive(String type) {
        return Set.of("int", "long", "double", "float", "short", "byte", "boolean", "char", "void").contains(type);
    }

    private boolean hasNumericParam(List<ParameterInfo> params) {
        return params.stream().anyMatch(p -> Set.of(
                "int", "Integer", "long", "Long", "double", "Double", "float", "Float", "short", "Short", "BigDecimal"
        ).contains(p.type()));
    }

    private boolean hasParamType(List<ParameterInfo> params, String target) {
        return params.stream().anyMatch(p -> target.equals(p.type()));
    }

    private boolean hasCollectionOrArrayParam(List<ParameterInfo> params) {
        return params.stream().anyMatch(p -> p.type().endsWith("[]")
                || p.type().startsWith("List")
                || p.type().startsWith("Set")
                || p.type().startsWith("Map")
                || p.type().startsWith("Collection"));
    }

    private boolean hasReferenceParam(List<ParameterInfo> params) {
        return params.stream().anyMatch(p -> !isPrimitive(p.type()));
    }

    private String uniqueName(Set<String> used, String base) {
        String sanitized = base.replaceAll("[^a-zA-Z0-9_]", "_");
        if (used.add(sanitized)) {
            return sanitized;
        }
        int counter = 2;
        while (!used.add(sanitized + "_" + counter)) {
            counter++;
        }
        return sanitized + "_" + counter;
    }

    private List<ParameterInfo> readParameters(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<String> readStringList(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private enum ValueProfile {
        BASELINE, ZERO, NEGATIVE, EXTREME, EMPTY, NULL
    }
}
