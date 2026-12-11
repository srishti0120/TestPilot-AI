package com.testpilot.reporting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testpilot.analyzer.AnalyzedClassEntity;
import com.testpilot.analyzer.AnalyzedClassRepository;
import com.testpilot.analyzer.AnalyzedMethodEntity;
import com.testpilot.common.BadRequestException;
import com.testpilot.common.ResourceNotFoundException;
import com.testpilot.execution.TestExecutionEntity;
import com.testpilot.execution.TestExecutionRepository;
import com.testpilot.execution.TestResultEntity;
import com.testpilot.execution.TestResultRepository;
import com.testpilot.project.ProjectVersionEntity;
import com.testpilot.project.ProjectVersionRepository;
import com.testpilot.project.SourceFileEntity;
import com.testpilot.project.SourceFileRepository;
import com.testpilot.reporting.dto.RegressionRequest;
import com.testpilot.reporting.dto.RegressionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

@Service
public class RegressionService {

    private static final Logger log = LoggerFactory.getLogger(RegressionService.class);

    private final ProjectVersionRepository versionRepository;
    private final AnalyzedClassRepository classRepository;
    private final SourceFileRepository sourceFileRepository;
    private final TestExecutionRepository executionRepository;
    private final TestResultRepository resultRepository;
    private final CoverageReportRepository coverageRepository;
    private final RegressionReportRepository regressionRepository;
    private final ObjectMapper objectMapper;

    public RegressionService(
            ProjectVersionRepository versionRepository,
            AnalyzedClassRepository classRepository,
            SourceFileRepository sourceFileRepository,
            TestExecutionRepository executionRepository,
            TestResultRepository resultRepository,
            CoverageReportRepository coverageRepository,
            RegressionReportRepository regressionRepository,
            ObjectMapper objectMapper
    ) {
        this.versionRepository = versionRepository;
        this.classRepository = classRepository;
        this.sourceFileRepository = sourceFileRepository;
        this.executionRepository = executionRepository;
        this.resultRepository = resultRepository;
        this.coverageRepository = coverageRepository;
        this.regressionRepository = regressionRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public RegressionResponse runRegression(UUID userId, RegressionRequest request) {
        ProjectVersionEntity base = versionRepository
                .findByIdAndUserId(request.baseVersionId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Base project version not found."));
        ProjectVersionEntity target = versionRepository
                .findByIdAndUserId(request.targetVersionId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Target project version not found."));

        if (base.getId().equals(target.getId())) {
            throw new BadRequestException("Base and target versions must be different.");
        }
        if (!base.getProject().getId().equals(target.getProject().getId())) {
            throw new BadRequestException("Base and target versions must belong to the same project.");
        }

        List<String> modifiedFiles = diffFiles(base.getId(), target.getId());

        Map<String, MethodSnapshot> baseMethods = collectMethods(base.getId());
        Map<String, MethodSnapshot> targetMethods = collectMethods(target.getId());

        List<RegressionResponse.MethodChange> addedMethods = new ArrayList<>();
        List<RegressionResponse.MethodChange> deletedMethods = new ArrayList<>();
        List<RegressionResponse.MethodChange> modifiedMethods = new ArrayList<>();
        List<RegressionResponse.CodeChange> codeChanges = new ArrayList<>();

        Set<String> allKeys = new TreeSet<>();
        allKeys.addAll(baseMethods.keySet());
        allKeys.addAll(targetMethods.keySet());

        for (String key : allKeys) {
            MethodSnapshot baseMethod = baseMethods.get(key);
            MethodSnapshot targetMethod = targetMethods.get(key);
            if (baseMethod == null && targetMethod != null) {
                addedMethods.add(toMethodChange(targetMethod, "ADDED"));
                codeChanges.add(new RegressionResponse.CodeChange("ADDED",
                        targetMethod.className(), targetMethod.methodName(), targetMethod.signature()));
            } else if (baseMethod != null && targetMethod == null) {
                deletedMethods.add(toMethodChange(baseMethod, "DELETED"));
                codeChanges.add(new RegressionResponse.CodeChange("DELETED",
                        baseMethod.className(), baseMethod.methodName(), baseMethod.signature()));
            } else if (baseMethod != null && targetMethod != null && baseMethod.differsFrom(targetMethod)) {
                modifiedMethods.add(toMethodChange(targetMethod, "MODIFIED"));
                codeChanges.add(new RegressionResponse.CodeChange("MODIFIED",
                        targetMethod.className(), targetMethod.methodName(), targetMethod.signature()));
            }
        }

        TestExecutionEntity baseExecution = latestExecution(base.getId());
        TestExecutionEntity targetExecution = latestExecution(target.getId());
        List<RegressionResponse.TestComparison> testComparisons =
                compareTests(baseExecution, targetExecution, userId);

        double coverageDelta = round(coveragePercentage(targetExecution) - coveragePercentage(baseExecution));

        String overallStatus;
        boolean anyRegressed = testComparisons.stream().anyMatch(c -> "REGRESSED".equals(c.status()));
        boolean anyImproved = testComparisons.stream().anyMatch(c -> "IMPROVED".equals(c.status()));
        if (anyRegressed) {
            overallStatus = "REGRESSED";
        } else if (anyImproved) {
            overallStatus = "IMPROVED";
        } else {
            overallStatus = "UNCHANGED";
        }

        RegressionReportEntity entity = new RegressionReportEntity();
        entity.setProject(base.getProject());
        entity.setBaseVersion(base);
        entity.setTargetVersion(target);
        entity.setBaseExecutionId(baseExecution != null ? baseExecution.getId() : null);
        entity.setTargetExecutionId(targetExecution != null ? targetExecution.getId() : null);
        entity.setStatus(overallStatus);
        entity.setModifiedFilesJson(writeJson(modifiedFiles));
        entity.setAddedMethodsJson(writeJson(addedMethods));
        entity.setDeletedMethodsJson(writeJson(deletedMethods));
        entity.setModifiedMethodsJson(writeJson(modifiedMethods));
        entity.setCoverageDelta(coverageDelta);
        entity.setComparisonSummaryJson(writeJson(Map.of(
                "testComparisons", testComparisons,
                "codeChanges", codeChanges
        )));
        RegressionReportEntity saved = regressionRepository.save(entity);

        log.info("Regression analysis completed: base={}, target={}, status={}",
                base.getId(), target.getId(), overallStatus);

        return new RegressionResponse(
                saved.getId(),
                base.getProject().getId(),
                base.getId(),
                target.getId(),
                overallStatus,
                coverageDelta,
                modifiedFiles,
                addedMethods,
                deletedMethods,
                modifiedMethods,
                codeChanges,
                testComparisons,
                List.of(),
                saved.getCreatedAt());
    }

    private List<String> diffFiles(UUID baseVersionId, UUID targetVersionId) {
        Map<String, String> baseHashes = new LinkedHashMap<>();
        for (SourceFileEntity file : sourceFileRepository.findByVersionIdOrderByRelativePathAsc(baseVersionId)) {
            baseHashes.put(file.getRelativePath(), file.getSha256Hash());
        }
        Map<String, String> targetHashes = new LinkedHashMap<>();
        for (SourceFileEntity file : sourceFileRepository.findByVersionIdOrderByRelativePathAsc(targetVersionId)) {
            targetHashes.put(file.getRelativePath(), file.getSha256Hash());
        }

        Set<String> changed = new LinkedHashSet<>();
        Set<String> allPaths = new TreeSet<>();
        allPaths.addAll(baseHashes.keySet());
        allPaths.addAll(targetHashes.keySet());
        for (String path : allPaths) {
            String baseHash = baseHashes.get(path);
            String targetHash = targetHashes.get(path);
            if (!Objects.equals(baseHash, targetHash)) {
                changed.add(path);
            }
        }
        return new ArrayList<>(changed);
    }

    private Map<String, MethodSnapshot> collectMethods(UUID versionId) {
        Map<String, MethodSnapshot> methods = new LinkedHashMap<>();
        for (AnalyzedClassEntity cls : classRepository.findByVersionIdWithMethods(versionId)) {
            for (AnalyzedMethodEntity method : cls.getMethods()) {
                String key = cls.getFqcn() + "#" + method.getSignature();
                methods.put(key, new MethodSnapshot(
                        cls.getFqcn(),
                        method.getMethodName(),
                        method.getSignature(),
                        method.getReturnType(),
                        method.getStartLine(),
                        method.getEndLine(),
                        method.getCyclomaticComplexity()));
            }
        }
        return methods;
    }

    private RegressionResponse.MethodChange toMethodChange(MethodSnapshot method, String type) {
        return new RegressionResponse.MethodChange(
                method.className(), method.methodName(), method.signature(), type);
    }

    private TestExecutionEntity latestExecution(UUID versionId) {
        List<TestExecutionEntity> executions =
                executionRepository.findByVersionIdOrderByCreatedAtDesc(versionId);
        return executions.isEmpty() ? null : executions.get(0);
    }

    private List<RegressionResponse.TestComparison> compareTests(
            TestExecutionEntity baseExecution,
            TestExecutionEntity targetExecution,
            UUID userId
    ) {
        Map<String, TestResultEntity> baseResults = resultsByKey(baseExecution, userId);
        Map<String, TestResultEntity> targetResults = resultsByKey(targetExecution, userId);

        Set<String> allKeys = new TreeSet<>();
        allKeys.addAll(baseResults.keySet());
        allKeys.addAll(targetResults.keySet());

        List<RegressionResponse.TestComparison> comparisons = new ArrayList<>();
        for (String key : allKeys) {
            TestResultEntity base = baseResults.get(key);
            TestResultEntity target = targetResults.get(key);
            String baseStatus = base != null ? base.getStatus() : "MISSING";
            String targetStatus = target != null ? target.getStatus() : "MISSING";

            String status;
            if (base == null && target != null) {
                status = "ADDED";
            } else if (target == null) {
                status = "REMOVED";
            } else if (isPassing(base.getStatus()) && isFailing(target.getStatus())) {
                status = "REGRESSED";
            } else if (isFailing(base.getStatus()) && isPassing(target.getStatus())) {
                status = "IMPROVED";
            } else {
                status = "UNCHANGED";
            }

            TestResultEntity sample = target != null ? target : base;
            comparisons.add(new RegressionResponse.TestComparison(
                    key,
                    sample != null ? sample.getClassName() : key,
                    sample != null ? sample.getMethodName() : "",
                    status,
                    baseStatus,
                    targetStatus,
                    base != null ? base.getDurationMs() : 0,
                    target != null ? target.getDurationMs() : 0,
                    target != null ? target.getErrorMessage() : null));
        }
        return comparisons;
    }

    private Map<String, TestResultEntity> resultsByKey(TestExecutionEntity execution, UUID userId) {
        if (execution == null) {
            return Map.of();
        }
        // Ownership is already enforced when the versions were resolved for the user.
        Map<String, TestResultEntity> byKey = new LinkedHashMap<>();
        for (TestResultEntity result : resultRepository.findByExecutionIdOrderByCreatedAtAsc(execution.getId())) {
            byKey.putIfAbsent(result.getClassName() + "#" + result.getMethodName(), result);
        }
        return byKey;
    }

    private boolean isPassing(String status) {
        return "PASSED".equals(status);
    }

    private boolean isFailing(String status) {
        return "FAILED".equals(status) || "ERROR".equals(status);
    }

    private double coveragePercentage(TestExecutionEntity execution) {
        if (execution == null) {
            return 0.0;
        }
        return coverageRepository.findByExecutionId(execution.getId()).stream()
                .filter(r -> "REPORT".equals(r.getScope()))
                .findFirst()
                .map(r -> r.getLineTotal() == 0 ? 0.0 : (r.getLineCovered() * 100.0) / r.getLineTotal())
                .orElse(0.0);
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            log.warn("Failed to serialize regression data: {}", ex.getMessage());
            return "[]";
        }
    }

    private record MethodSnapshot(
            String className,
            String methodName,
            String signature,
            String returnType,
            int startLine,
            int endLine,
            int cyclomaticComplexity
    ) {
        boolean differsFrom(MethodSnapshot other) {
            return !Objects.equals(returnType, other.returnType)
                    || startLine != other.startLine
                    || endLine != other.endLine
                    || cyclomaticComplexity != other.cyclomaticComplexity;
        }
    }
}
