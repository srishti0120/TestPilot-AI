package com.testpilot.analyzer;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.testpilot.analyzer.dto.ParameterInfo;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Constructs Java 21 Abstract Syntax Trees via JavaParser and extracts structural & complexity metrics.
 */
@Component
public class JavaAstAnalyzer {

    private final ParserConfiguration parserConfig;

    public JavaAstAnalyzer() {
        this.parserConfig = new ParserConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21);
    }

    public List<ParsedType> analyzeSource(String javaSource) {
        JavaParser parser = new JavaParser(parserConfig);
        ParseResult<CompilationUnit> result = parser.parse(javaSource);
        if (!result.isSuccessful() || result.getResult().isEmpty()) {
            String problem = result.getProblems().stream()
                    .map(p -> p.getMessage())
                    .findFirst()
                    .orElse("Unknown syntax error");
            throw new IllegalArgumentException("Failed to parse Java source: " + problem);
        }

        CompilationUnit cu = result.getResult().get();
        String packageName = cu.getPackageDeclaration()
                .map(pd -> pd.getNameAsString())
                .orElse("");

        List<String> imports = cu.getImports().stream()
                .map(ImportDeclaration::getNameAsString)
                .distinct()
                .sorted()
                .toList();

        List<ParsedType> parsedTypes = new ArrayList<>();
        for (TypeDeclaration<?> typeDecl : cu.getTypes()) {
            collectType(typeDecl, packageName, imports, null, false, parsedTypes);
        }
        return parsedTypes;
    }

    /**
     * Recursively collects top-level and testable nested types. Private and non-static
     * inner classes are skipped because generated tests could not instantiate them.
     */
    private void collectType(
            TypeDeclaration<?> typeDecl,
            String packageName,
            List<String> imports,
            String enclosingFqcn,
            boolean enclosingIsImplicitlyStatic,
            List<ParsedType> parsedTypes
    ) {
        String className = typeDecl.getNameAsString();
        String fqcn;
        if (enclosingFqcn != null) {
            if (!isTestableNested(typeDecl, enclosingIsImplicitlyStatic)) {
                return;
            }
            fqcn = enclosingFqcn + "." + className;
        } else {
            fqcn = packageName.isBlank() ? className : packageName + "." + className;
        }

        parsedTypes.add(extractType(typeDecl, packageName, imports, fqcn, className));

        boolean implicitlyStatic = enclosingIsImplicitlyStatic
                || typeDecl instanceof EnumDeclaration
                || typeDecl instanceof RecordDeclaration
                || (typeDecl instanceof ClassOrInterfaceDeclaration cid && cid.isInterface());
        for (Node member : typeDecl.getMembers()) {
            if (member instanceof TypeDeclaration<?> nested) {
                collectType(nested, packageName, imports, fqcn, implicitlyStatic || isStatic(nested), parsedTypes);
            }
        }
    }

    private boolean isTestableNested(TypeDeclaration<?> typeDecl, boolean enclosingIsImplicitlyStatic) {
        if (typeDecl.isPrivate()) {
            return false;
        }
        if (typeDecl instanceof ClassOrInterfaceDeclaration cid && !cid.isInterface()) {
            return enclosingIsImplicitlyStatic || cid.isStatic();
        }
        return true;
    }

    private boolean isStatic(TypeDeclaration<?> typeDecl) {
        return typeDecl instanceof ClassOrInterfaceDeclaration cid && cid.isStatic();
    }

    private ParsedType extractType(
            TypeDeclaration<?> typeDecl,
            String packageName,
            List<String> imports,
            String fqcn,
            String className
    ) {
        String kind = resolveTypeKind(typeDecl);

        Set<String> dependencies = new LinkedHashSet<>(imports);
        typeDecl.getFields().forEach(field ->
                dependencies.add(field.getCommonType().asString()));

        List<ParsedMethod> parsedMethods = new ArrayList<>();
        for (ConstructorDeclaration ctor : typeDecl.getConstructors()) {
            parsedMethods.add(extractCallable(ctor, true, "<constructor>"));
        }
        for (MethodDeclaration method : typeDecl.getMethods()) {
            parsedMethods.add(extractCallable(method, false, method.getTypeAsString()));
        }

        int methodCount = (int) parsedMethods.stream().filter(m -> !m.constructor()).count();
        int constructorCount = (int) parsedMethods.stream().filter(ParsedMethod::constructor).count();
        int totalComplexity = parsedMethods.stream().mapToInt(ParsedMethod::cyclomaticComplexity).sum();
        int maxComplexity = parsedMethods.stream().mapToInt(ParsedMethod::cyclomaticComplexity).max().orElse(1);
        String riskLevel = classifyComplexityRisk(maxComplexity, parsedMethods.stream().mapToInt(ParsedMethod::branchCount).sum());

        return new ParsedType(
                fqcn,
                className,
                packageName,
                kind,
                List.copyOf(dependencies),
                methodCount,
                constructorCount,
                totalComplexity,
                maxComplexity,
                riskLevel,
                parsedMethods
        );
    }

    private String resolveTypeKind(TypeDeclaration<?> typeDecl) {
        if (typeDecl instanceof ClassOrInterfaceDeclaration cid) {
            return cid.isInterface() ? "INTERFACE" : "CLASS";
        }
        if (typeDecl instanceof EnumDeclaration) {
            return "ENUM";
        }
        if (typeDecl instanceof RecordDeclaration) {
            return "RECORD";
        }
        return "CLASS";
    }

    private ParsedMethod extractCallable(CallableDeclaration<?> callable, boolean isConstructor, String returnType) {
        String name = callable.getNameAsString();
        String signature = callable.getDeclarationAsString(false, false, true);

        List<ParameterInfo> parameters = callable.getParameters().stream()
                .map(p -> new ParameterInfo(p.getNameAsString(), p.getTypeAsString()))
                .toList();

        List<String> modifiers = callable.getModifiers().stream()
                .map(Modifier::getKeyword)
                .map(Modifier.Keyword::asString)
                .toList();

        Set<String> thrown = new LinkedHashSet<>();
        callable.getThrownExceptions().forEach(t -> thrown.add(t.asString()));
        callable.findAll(ThrowStmt.class).forEach(ts -> thrown.add(ts.getExpression().toString()));

        Node bodyOrSelf = callable instanceof MethodDeclaration md
                ? md.getBody().<Node>map(b -> b).orElse(callable)
                : ((ConstructorDeclaration) callable).getBody();

        int ifCount = bodyOrSelf.findAll(IfStmt.class).size();
        int switchCases = (int) bodyOrSelf.findAll(SwitchEntry.class).stream()
                .filter(entry -> !entry.getLabels().isEmpty())
                .count();
        int ternaryCount = bodyOrSelf.findAll(ConditionalExpr.class).size();
        int logicalOps = (int) bodyOrSelf.findAll(BinaryExpr.class).stream()
                .filter(b -> b.getOperator() == BinaryExpr.Operator.AND || b.getOperator() == BinaryExpr.Operator.OR)
                .count();

        int loopCount = bodyOrSelf.findAll(ForStmt.class).size()
                + bodyOrSelf.findAll(ForEachStmt.class).size()
                + bodyOrSelf.findAll(WhileStmt.class).size()
                + bodyOrSelf.findAll(DoStmt.class).size();

        int tryCount = bodyOrSelf.findAll(TryStmt.class).size();
        int catchCount = bodyOrSelf.findAll(CatchClause.class).size();
        int throwCount = bodyOrSelf.findAll(ThrowStmt.class).size();

        int branchCount = ifCount + switchCases + ternaryCount + logicalOps;
        int exceptionBlockCount = tryCount + catchCount + throwCount;
        int cyclomaticComplexity = 1 + branchCount + loopCount + catchCount;

        Set<String> calls = new LinkedHashSet<>();
        for (MethodCallExpr call : bodyOrSelf.findAll(MethodCallExpr.class)) {
            String callName = call.getScope()
                    .map(s -> s + "." + call.getNameAsString())
                    .orElse(call.getNameAsString());
            calls.add(callName);
        }

        int startLine = callable.getBegin().map(p -> p.line).orElse(0);
        int endLine = callable.getEnd().map(p -> p.line).orElse(startLine);
        String riskLevel = classifyComplexityRisk(cyclomaticComplexity, branchCount);

        return new ParsedMethod(
                signature,
                name,
                isConstructor,
                returnType,
                parameters,
                modifiers,
                List.copyOf(thrown),
                List.copyOf(calls),
                cyclomaticComplexity,
                branchCount,
                loopCount,
                exceptionBlockCount,
                riskLevel,
                startLine,
                endLine
        );
    }

    public static String classifyComplexityRisk(int complexity, int branches) {
        if (complexity >= 15 || branches >= 12) {
            return "CRITICAL";
        }
        if (complexity >= 10 || branches >= 8) {
            return "HIGH";
        }
        if (complexity >= 5 || branches >= 4) {
            return "MEDIUM";
        }
        return "LOW";
    }

    public record ParsedType(
            String fqcn,
            String className,
            String packageName,
            String kind,
            List<String> dependencies,
            int methodCount,
            int constructorCount,
            int totalComplexity,
            int maxComplexity,
            String riskLevel,
            List<ParsedMethod> methods
    ) {
    }

    public record ParsedMethod(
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
}
