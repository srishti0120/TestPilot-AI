package com.testpilot.generator;

import com.testpilot.analyzer.AnalyzedClassEntity;
import com.testpilot.analyzer.AnalyzedClassRepository;
import com.testpilot.analyzer.AnalyzedMethodEntity;
import com.testpilot.analyzer.AnalyzedMethodRepository;
import com.testpilot.analyzer.CodeAnalysisService;
import com.testpilot.common.BadRequestException;
import com.testpilot.common.ResourceNotFoundException;
import com.testpilot.generator.dto.GenerateTestsRequest;
import com.testpilot.generator.dto.TestCaseResponse;
import com.testpilot.generator.dto.TestSuiteResponse;
import com.testpilot.generator.dto.UpdateTestSuiteRequest;
import com.testpilot.project.ProjectVersionEntity;
import com.testpilot.project.ProjectVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TestGenerationService {

    private final ProjectVersionRepository versionRepository;
    private final AnalyzedClassRepository classRepository;
    private final AnalyzedMethodRepository methodRepository;
    private final TestSuiteRepository suiteRepository;
    private final CodeAnalysisService analysisService;
    private final TestGeneratorFactory generatorFactory;
    private final TestCodeValidator codeValidator;
    private final SandboxCompilationChecker compilationChecker;

    public TestGenerationService(
            ProjectVersionRepository versionRepository,
            AnalyzedClassRepository classRepository,
            AnalyzedMethodRepository methodRepository,
            TestSuiteRepository suiteRepository,
            CodeAnalysisService analysisService,
            TestGeneratorFactory generatorFactory,
            TestCodeValidator codeValidator,
            SandboxCompilationChecker compilationChecker
    ) {
        this.versionRepository = versionRepository;
        this.classRepository = classRepository;
        this.methodRepository = methodRepository;
        this.suiteRepository = suiteRepository;
        this.analysisService = analysisService;
        this.generatorFactory = generatorFactory;
        this.codeValidator = codeValidator;
        this.compilationChecker = compilationChecker;
    }

    @Transactional
    public List<TestSuiteResponse> generateForVersion(
            UUID userId,
            UUID versionId,
            GenerateTestsRequest request
    ) {
        ProjectVersionEntity version = versionRepository.findByIdAndUserId(versionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project version not found."));

        List<AnalyzedClassEntity> analyzedClasses = classRepository.findByVersionIdWithMethods(versionId);
        if (analyzedClasses.isEmpty()) {
            analysisService.analyzeVersion(userId, versionId);
            analyzedClasses = classRepository.findByVersionIdWithMethods(versionId);
        }

        String filterFqcn = request != null ? request.classFqcn() : null;
        List<AnalyzedClassEntity> targets = analyzedClasses.stream()
                .filter(c -> !"INTERFACE".equals(c.getKind()) && !"ENUM".equals(c.getKind()))
                .filter(c -> filterFqcn == null || filterFqcn.isBlank() || c.getFqcn().equals(filterFqcn))
                .toList();

        if (targets.isEmpty()) {
            throw new BadRequestException("No concrete Java classes found for test generation.");
        }

        GenerationMode mode = request != null ? request.resolvedMode() : GenerationMode.HYBRID;
        boolean compileCheck = request == null || request.shouldCompileCheck();
        TestGenerationStrategy strategy = generatorFactory.getStrategy(mode);
        Path projectRoot = Paths.get(version.getStoragePath()).toAbsolutePath().normalize();

        List<TestSuiteEntity> savedSuites = new ArrayList<>();
        for (AnalyzedClassEntity targetClass : targets) {
            String originalSource = readClassSource(projectRoot, targetClass.getSourceFile().getRelativePath());
            TestGenerationStrategy.GeneratedSuiteResult generated = strategy.generate(targetClass, originalSource);

            TestSuiteEntity suite = buildSuiteEntity(
                    version, targetClass, generated, projectRoot, compileCheck
            );
            savedSuites.add(suiteRepository.save(suite));
        }

        return savedSuites.stream().map(this::toSuiteResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<TestSuiteResponse> listSuites(UUID userId, UUID versionId) {
        versionRepository.findByIdAndUserId(versionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project version not found."));
        return suiteRepository.findByVersionIdWithCases(versionId)
                .stream()
                .map(this::toSuiteResponse)
                .toList();
    }

    @Transactional
    public TestSuiteResponse updateSuiteCode(UUID userId, UUID suiteId, UpdateTestSuiteRequest request) {
        TestSuiteEntity suite = suiteRepository.findByIdAndUserId(suiteId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test suite not found."));

        TestCodeValidator.ValidationResult validation = codeValidator.validateAndExtract(request.sourceCode());
        if (!validation.valid()) {
            throw new BadRequestException(validation.errorMessage());
        }

        suite.setSourceCode(validation.cleanedCode());
        suite.setTestClassName(validation.testClassName());
        suite.getTestCases().clear();
        for (TestCodeValidator.ExtractedTestMethod tm : validation.testMethods()) {
            TestCaseEntity tc = new TestCaseEntity();
            tc.setTestName(tm.name());
            tc.setCategory("DEVELOPER_REVIEWED");
            tc.setGenerationSource(suite.getGenerationMode());
            tc.setExpectationType(ExpectationType.EXPLICIT.name());
            tc.setSourceSnippet(tm.sourceSnippet());
            tc.setValid(true);
            suite.addTestCase(tc);
        }

        Path projectRoot = Paths.get(suite.getVersion().getStoragePath()).toAbsolutePath().normalize();
        SandboxCompilationChecker.CompileResult compileResult = compilationChecker.verifyCompilation(
                projectRoot, suite.getGeneratedFilePath(), suite.getSourceCode()
        );
        suite.setCompiled(compileResult.compiled());
        suite.setCompileError(compileResult.errorMessage());

        return toSuiteResponse(suiteRepository.save(suite));
    }

    @Transactional
    public void deleteSuite(UUID userId, UUID suiteId) {
        TestSuiteEntity suite = suiteRepository.findByIdAndUserId(suiteId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test suite not found."));
        suiteRepository.delete(suite);
    }

    private TestSuiteEntity buildSuiteEntity(
            ProjectVersionEntity version,
            AnalyzedClassEntity targetClass,
            TestGenerationStrategy.GeneratedSuiteResult generated,
            Path projectRoot,
            boolean compileCheck
    ) {
        TestSuiteEntity suite = new TestSuiteEntity();
        suite.setVersion(version);
        suite.setGenerationMode(generated.effectiveSource());
        suite.setTargetClassFqcn(generated.targetClassFqcn());
        suite.setTestClassName(generated.testClassName());
        suite.setGeneratedFilePath(generated.generatedFilePath());
        suite.setSourceCode(generated.sourceCode());

        if (compileCheck) {
            SandboxCompilationChecker.CompileResult compileResult = compilationChecker.verifyCompilation(
                    projectRoot, generated.generatedFilePath(), generated.sourceCode()
            );
            suite.setCompiled(compileResult.compiled());
            suite.setCompileError(compileResult.errorMessage());
        } else {
            suite.setCompiled(false);
            suite.setCompileError(generated.fallbackReason());
        }

        Map<UUID, AnalyzedMethodEntity> methodMap = targetClass.getMethods().stream()
                .collect(Collectors.toMap(AnalyzedMethodEntity::getId, Function.identity()));

        for (TestGenerationStrategy.GeneratedCase gc : generated.cases()) {
            TestCaseEntity tc = new TestCaseEntity();
            if (gc.targetMethodId() != null) {
                tc.setTargetMethod(methodMap.get(gc.targetMethodId()));
            }
            tc.setTestName(gc.testName());
            tc.setCategory(gc.category());
            tc.setGenerationSource(gc.generationSource());
            tc.setExpectationType(gc.expectationType().name());
            tc.setSourceSnippet(gc.sourceSnippet());
            tc.setValid(true);
            suite.addTestCase(tc);
        }

        return suite;
    }

    private String readClassSource(Path projectRoot, String relativePath) {
        try {
            return Files.readString(projectRoot.resolve(relativePath).normalize(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return "";
        }
    }

    private TestSuiteResponse toSuiteResponse(TestSuiteEntity suite) {
        List<TestCaseResponse> cases = suite.getTestCases().stream()
                .map(tc -> new TestCaseResponse(
                        tc.getId(),
                        tc.getTargetMethod() != null ? tc.getTargetMethod().getId() : null,
                        tc.getTestName(),
                        tc.getCategory(),
                        tc.getGenerationSource(),
                        tc.getExpectationType(),
                        tc.getSourceSnippet(),
                        tc.isValid()
                ))
                .toList();

        return new TestSuiteResponse(
                suite.getId(),
                suite.getVersion().getId(),
                suite.getGenerationMode(),
                suite.getTargetClassFqcn(),
                suite.getTestClassName(),
                suite.getGeneratedFilePath(),
                suite.getSourceCode(),
                suite.isCompiled(),
                suite.getCompileError(),
                suite.getCreatedAt(),
                cases
        );
    }
}
