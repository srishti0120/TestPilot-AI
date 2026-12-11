package com.testpilot.analyzer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JavaAstAnalyzerTest {

    private JavaAstAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        analyzer = new JavaAstAnalyzer();
    }

    @Test
    void extractsClassMetricsBranchesLoopsAndExceptions() {
        String source = """
                package com.bank;

                import java.math.BigDecimal;
                import java.util.List;

                public class AccountService {
                    private final BigDecimal fee;

                    public AccountService(BigDecimal fee) {
                        this.fee = fee;
                    }

                    public double calculateTier(int score, boolean vip, List<Double> txns) throws IllegalArgumentException {
                        if (score < 0) {
                            throw new IllegalArgumentException("Negative score");
                        }
                        double total = 0.0;
                        for (Double t : txns) {
                            if (t != null && t > 0) {
                                total += t;
                            }
                        }
                        try {
                            return (vip || score > 90) ? total * 1.1 : total;
                        } catch (ArithmeticException ex) {
                            return 0.0;
                        }
                    }
                }
                """;

        List<JavaAstAnalyzer.ParsedType> types = analyzer.analyzeSource(source);
        assertEquals(1, types.size());

        JavaAstAnalyzer.ParsedType cls = types.get(0);
        assertEquals("com.bank.AccountService", cls.fqcn());
        assertEquals("CLASS", cls.kind());
        assertEquals(1, cls.constructorCount());
        assertEquals(1, cls.methodCount());
        assertTrue(cls.dependencies().contains("java.math.BigDecimal"));
        assertTrue(cls.dependencies().contains("java.util.List"));

        JavaAstAnalyzer.ParsedMethod method = cls.methods().stream()
                .filter(m -> m.methodName().equals("calculateTier"))
                .findFirst()
                .orElseThrow();

        assertEquals("double", method.returnType());
        assertEquals(3, method.parameters().size());
        assertEquals(1, method.loopCount());
        // Branches: 2 if statements + 1 ternary + 2 logical (&& and ||) = 5
        assertEquals(5, method.branchCount());
        // Exceptions: 1 try + 1 catch + 1 throw = 3
        assertEquals(3, method.exceptionBlockCount());
        // Complexity: 1 + 5 branches + 1 loop + 1 catch = 8 (MEDIUM)
        assertEquals(8, method.cyclomaticComplexity());
        assertEquals("MEDIUM", method.riskLevel());
        assertTrue(method.thrownExceptions().contains("IllegalArgumentException"));
    }

    @Test
    void extractsInterfacesAndSwitchStatements() {
        String source = """
                package com.demo;
                public interface PricingPolicy {
                    double discount(String tier);
                }
                class DefaultPolicy implements PricingPolicy {
                    public double discount(String tier) {
                        return switch (tier) {
                            case "GOLD" -> 0.2;
                            case "SILVER" -> 0.1;
                            default -> 0.0;
                        };
                    }
                }
                """;

        List<JavaAstAnalyzer.ParsedType> types = analyzer.analyzeSource(source);
        assertEquals(2, types.size());
        assertEquals("INTERFACE", types.get(0).kind());
        assertEquals("CLASS", types.get(1).kind());
        assertTrue(types.get(1).methods().get(0).cyclomaticComplexity() >= 3);
    }

    @Test
    void includesPublicStaticNestedTypesButSkipsPrivateAndInnerClasses() {
        String source = """
                package com.demo;

                public class Outer {
                    public static class StaticNested {
                        public int value() {
                            return 1;
                        }
                    }

                    public class Inner {
                        public int value() {
                            return 2;
                        }
                    }

                    private static class Hidden {
                        public int value() {
                            return 3;
                        }
                    }
                }
                """;

        List<JavaAstAnalyzer.ParsedType> types = analyzer.analyzeSource(source);
        assertEquals(2, types.size());
        assertEquals("com.demo.Outer", types.get(0).fqcn());
        assertEquals("com.demo.Outer.StaticNested", types.get(1).fqcn());
        assertEquals("StaticNested", types.get(1).className());
    }
}
