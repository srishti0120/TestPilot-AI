package com.testpilot.analyzer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.analyzer.dto.AnalysisSummaryResponse;
import com.testpilot.analyzer.dto.AnalyzedClassResponse;
import com.testpilot.analyzer.dto.AnalyzedMethodResponse;
import com.testpilot.analyzer.dto.ParameterInfo;
import com.testpilot.analyzer.dto.RiskFinding;
import com.testpilot.common.BadRequestException;
import com.testpilot.common.ResourceNotFoundException;
import com.testpilot.project.ProjectVersionEntity;
import com.testpilot.project.ProjectVersionRepository;
import com.testpilot.project.SourceFileEntity;
import com.testpilot.project.SourceFileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CodeAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(CodeAnalysisService.class);

    private final ProjectVersionRepository versionRepository;
    private final SourceFileRepository sourceFileRepository;
    private final AnalyzedClassRepository classRepository;
    private final JavaAstAnalyzer astAnalyzer;
    private final ObjectMapper objectMapper;

    public CodeAnalysisService(
            ProjectVersionRepository versionRepository,
            SourceFileRepository sourceFileRepository,
            AnalyzedClassRepository classRepository,
            JavaAstAnalyzer astAnalyzer,
            ObjectMapper objectMapper
    ) {
        this.versionRepository = versionRepository;
        this.sourceFileRepository = sourceFileRepository;
        this.classRepository = classRepository;
        this.astAnalyzer = astAnalyzer;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AnalysisSummaryResponse analyzeVersion(UUID userId, UUID versionId) {
        ProjectVersionEntity version = versionRepository.findByIdAndUserId(versionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project version not found."));

        List<AnalyzedClassEntity> existing = classRepository.findBySourceFileVersionIdOrderByFqcnAsc(versionId);
        if (!existing.isEmpty()) {
            classRepository.deleteAll(existing);
            classRepository.flush();
        }

        List<SourceFileEntity> sourceFiles = sourceFileRepository.findByVersionIdOrderByRelativePathAsc(versionId)
                .stream()
                .filter(sf -> !sf.isTestFile())
                .toList();

        Path rootPath = Paths.get(version.getStoragePath()).toAbsolutePath().normalize();
        List<AnalyzedClassEntity> persistedClasses = new ArrayList<>();

        for (SourceFileEntity sf : sourceFiles) {
            Path filePath = rootPath.resolve(sf.getRelativePath()).normalize();
            if (!filePath.startsWith(rootPath) || !Files.exists(filePath)) {
                throw new BadRequestException("Source file missing from workspace: " + sf.getRelativePath());
            }

            try {
                String content = Files.readString(filePath, StandardCharsets.UTF_8);
                List<JavaAstAnalyzer.ParsedType> parsedTypes = astAnalyzer.analyzeSource(content);
                for (JavaAstAnalyzer.ParsedType parsed : parsedTypes) {
                    AnalyzedClassEntity classEntity = toClassEntity(sf, parsed);
                    persistedClasses.add(classRepository.save(classEntity));
                }
            } catch (IOException ex) {
                throw new BadRequestException("Unable to read source file: " + sf.getRelativePath());
            } catch (IllegalArgumentException ex) {
                log.warn("Skipping unparseable Java file {}: {}", sf.getRelativePath(), ex.getMessage());
            }
        }

        version.setAnalysisStatus("ANALYZED");
        versionRepository.save(version);

        return buildSummaryResponse(version, persistedClasses);
    }

    @Transactional(readOnly = true)
    public AnalysisSummaryResponse getAnalysis(UUID userId, UUID versionId) {
        ProjectVersionEntity version = versionRepository.findByIdAndUserId(versionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project version not found."));
        List<AnalyzedClassEntity> classes = classRepository.findByVersionIdWithMethods(versionId);
        return buildSummaryResponse(version, classes);
    }

    private AnalyzedClassEntity toClassEntity(SourceFileEntity sf, JavaAstAnalyzer.ParsedType parsed) {
        AnalyzedClassEntity entity = new AnalyzedClassEntity();
        entity.setSourceFile(sf);
        entity.setFqcn(parsed.fqcn());
        entity.setClassName(parsed.className());
        entity.setPackageName(parsed.packageName());
        entity.setKind(parsed.kind());
        entity.setDependenciesJson(toJson(parsed.dependencies()));
        entity.setMethodCount(parsed.methodCount());
        entity.setConstructorCount(parsed.constructorCount());
        entity.setTotalComplexity(parsed.totalComplexity());
        entity.setMaxComplexity(parsed.maxComplexity());
        entity.setRiskLevel(parsed.riskLevel());

        for (JavaAstAnalyzer.ParsedMethod pm : parsed.methods()) {
            AnalyzedMethodEntity me = new AnalyzedMethodEntity();
            me.setSignature(pm.signature());
            me.setMethodName(pm.methodName());
            me.setConstructor(pm.constructor());
            me.setReturnType(pm.returnType());
            me.setParametersJson(toJson(pm.parameters()));
            me.setModifiersJson(toJson(pm.modifiers()));
            me.setThrowsJson(toJson(pm.thrownExceptions()));
            me.setMethodCallsJson(toJson(pm.methodCalls()));
            me.setCyclomaticComplexity(pm.cyclomaticComplexity());
            me.setBranchCount(pm.branchCount());
            me.setLoopCount(pm.loopCount());
            me.setExceptionBlockCount(pm.exceptionBlockCount());
            me.setRiskLevel(pm.riskLevel());
            me.setStartLine(pm.startLine());
            me.setEndLine(pm.endLine());
            entity.addMethod(me);
        }
        return entity;
    }

    private AnalysisSummaryResponse buildSummaryResponse(
            ProjectVersionEntity version,
            List<AnalyzedClassEntity> classes
    ) {
        int totalClasses = 0;
        int totalInterfaces = 0;
        int totalMethods = 0;
        int totalConstructors = 0;
        int totalBranches = 0;
        int complexitySum = 0;
        int maxComplexity = 0;
        int highRiskCount = 0;
        List<RiskFinding> riskFindings = new ArrayList<>();
        List<AnalyzedClassResponse> classResponses = new ArrayList<>();

        for (AnalyzedClassEntity cls : classes) {
            if ("INTERFACE".equals(cls.getKind())) {
                totalInterfaces++;
            } else {
                totalClasses++;
            }

            List<AnalyzedMethodResponse> methodResponses = new ArrayList<>();
            for (AnalyzedMethodEntity m : cls.getMethods()) {
                if (m.isConstructor()) {
                    totalConstructors++;
                } else {
                    totalMethods++;
                }
                totalBranches += m.getBranchCount();
                complexitySum += m.getCyclomaticComplexity();
                maxComplexity = Math.max(maxComplexity, m.getCyclomaticComplexity());

                List<String> riskFactors = computeRiskFactors(m, cls);
                if ("HIGH".equals(m.getRiskLevel()) || "CRITICAL".equals(m.getRiskLevel())) {
                    highRiskCount++;
                }
                if (!riskFactors.isEmpty()) {
                    riskFindings.add(new RiskFinding(
                            cls.getFqcn(),
                            m.getMethodName(),
                            m.getRiskLevel(),
                            m.getCyclomaticComplexity(),
                            m.getBranchCount(),
                            riskFactors
                    ));
                }

                methodResponses.add(new AnalyzedMethodResponse(
                        m.getId(),
                        m.getSignature(),
                        m.getMethodName(),
                        m.isConstructor(),
                        m.getReturnType(),
                        fromJson(m.getParametersJson(), new TypeReference<>() {}),
                        fromJson(m.getModifiersJson(), new TypeReference<>() {}),
                        fromJson(m.getThrowsJson(), new TypeReference<>() {}),
                        fromJson(m.getMethodCallsJson(), new TypeReference<>() {}),
                        m.getCyclomaticComplexity(),
                        m.getBranchCount(),
                        m.getLoopCount(),
                        m.getExceptionBlockCount(),
                        m.getRiskLevel(),
                        m.getStartLine(),
                        m.getEndLine()
                ));
            }

            classResponses.add(new AnalyzedClassResponse(
                    cls.getId(),
                    cls.getSourceFile().getRelativePath(),
                    cls.getFqcn(),
                    cls.getClassName(),
                    cls.getPackageName(),
                    cls.getKind(),
                    fromJson(cls.getDependenciesJson(), new TypeReference<>() {}),
                    cls.getMethodCount(),
                    cls.getConstructorCount(),
                    cls.getTotalComplexity(),
                    cls.getMaxComplexity(),
                    cls.getRiskLevel(),
                    methodResponses
            ));
        }

        int callableCount = totalMethods + totalConstructors;
        double avgComplexity = callableCount == 0
                ? 0.0
                : Math.round((complexitySum * 100.0) / callableCount) / 100.0;

        return new AnalysisSummaryResponse(
                version.getId(),
                version.getAnalysisStatus(),
                totalClasses,
                totalInterfaces,
                totalMethods,
                totalConstructors,
                totalBranches,
                avgComplexity,
                maxComplexity,
                highRiskCount,
                riskFindings,
                classResponses
        );
    }

    private List<String> computeRiskFactors(AnalyzedMethodEntity m, AnalyzedClassEntity cls) {
        List<String> factors = new ArrayList<>();
        if (m.getCyclomaticComplexity() >= 10) {
            factors.add("HIGH_CYCLOMATIC_COMPLEXITY (" + m.getCyclomaticComplexity() + ")");
        }
        if (m.getBranchCount() >= 4) {
            factors.add("MULTI_BRANCH_LOGIC (" + m.getBranchCount() + " branches)");
        }
        if (m.getLoopCount() >= 2) {
            factors.add("NESTED_OR_MULTI_LOOP_BOUNDARY_RISK (" + m.getLoopCount() + " loops)");
        }
        if (m.getExceptionBlockCount() >= 2) {
            factors.add("EXCEPTION_PATH_COVERAGE_RISK (" + m.getExceptionBlockCount() + " blocks)");
        }
        if (fromJson(cls.getDependenciesJson(), new TypeReference<List<String>>() {}).size() >= 8) {
            factors.add("HIGH_DEPENDENCY_COUPLING");
        }
        return factors;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return "[]";
        }
    }

    private <T> T fromJson(String raw, TypeReference<T> typeRef) {
        try {
            return objectMapper.readValue(raw, typeRef);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Corrupt JSON metadata in analysis record", ex);
        }
    }
}
