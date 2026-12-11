package com.testpilot.reporting;

import com.testpilot.common.ResourceNotFoundException;
import com.testpilot.execution.TestExecutionEntity;
import com.testpilot.execution.TestExecutionRepository;
import com.testpilot.reporting.dto.CoverageResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Service
public class CoverageService {

    private static final Logger log = LoggerFactory.getLogger(CoverageService.class);

    private final CoverageReportRepository coverageRepository;
    private final TestExecutionRepository executionRepository;
    private final JacocoReportParser parser;

    public CoverageService(
            CoverageReportRepository coverageRepository,
            TestExecutionRepository executionRepository,
            JacocoReportParser parser
    ) {
        this.coverageRepository = coverageRepository;
        this.executionRepository = executionRepository;
        this.parser = parser;
    }

    @Transactional
    public void parseAndStore(UUID executionId, Path jacocoXml) {
        JacocoReportParser.CoverageSummary summary = parser.parse(jacocoXml);
        if (summary == null) {
            return;
        }
        coverageRepository.deleteByExecutionId(executionId);

        TestExecutionEntity reference = executionRepository.findById(executionId)
                .orElseThrow(() -> new IllegalStateException("Execution not found: " + executionId));

        save(reference, "REPORT", "", summary.total());
        for (JacocoReportParser.PackageCoverage pkg : summary.packages()) {
            save(reference, "PACKAGE", pkg.name(), pkg.counter());
        }
        for (JacocoReportParser.ClassCoverage cls : summary.classes()) {
            save(reference, "CLASS", cls.name(), cls.counter());
        }

        log.info("Stored coverage for execution {}: {} classes, {} packages",
                executionId, summary.classes().size(), summary.packages().size());
    }

    private void save(TestExecutionEntity execution, String scope, String fqcn,
                      JacocoReportParser.Counter counter) {
        CoverageReportEntity entity = new CoverageReportEntity();
        entity.setExecution(execution);
        entity.setScope(scope);
        entity.setClassFqcn(fqcn);
        entity.setLineCovered(counter.lineCovered());
        entity.setLineTotal(counter.lineTotal());
        entity.setBranchCovered(counter.branchCovered());
        entity.setBranchTotal(counter.branchTotal());
        entity.setMethodCovered(counter.methodCovered());
        entity.setMethodTotal(counter.methodTotal());
        entity.setClassCovered(counter.classCovered());
        entity.setClassTotal(counter.classTotal());
        entity.setInstructionCovered(counter.instructionCovered());
        entity.setInstructionTotal(counter.instructionTotal());
        coverageRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public CoverageResponse getCoverage(UUID userId, UUID executionId) {
        executionRepository.findByIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test execution not found."));

        List<CoverageReportEntity> rows = coverageRepository.findByExecutionId(executionId);
        if (rows.isEmpty()) {
            // The execution exists but produced no coverage report (for example,
            // coverage was disabled). This is an empty state, not a missing
            // resource, so return null and let clients render it as such.
            return null;
        }

        CoverageReportEntity report = rows.stream()
                .filter(r -> "REPORT".equals(r.getScope()))
                .findFirst()
                .orElse(null);

        int lineCovered = report != null ? report.getLineCovered() : sum(rows, "CLASS", CoverageReportEntity::getLineCovered);
        int lineTotal = report != null ? report.getLineTotal() : sum(rows, "CLASS", CoverageReportEntity::getLineTotal);
        int branchCovered = report != null ? report.getBranchCovered() : sum(rows, "CLASS", CoverageReportEntity::getBranchCovered);
        int branchTotal = report != null ? report.getBranchTotal() : sum(rows, "CLASS", CoverageReportEntity::getBranchTotal);
        int methodCovered = report != null ? report.getMethodCovered() : sum(rows, "CLASS", CoverageReportEntity::getMethodCovered);
        int methodTotal = report != null ? report.getMethodTotal() : sum(rows, "CLASS", CoverageReportEntity::getMethodTotal);
        int classCovered = report != null ? report.getClassCovered() : count(rows, "CLASS");
        int classTotal = report != null ? report.getClassTotal() : count(rows, "CLASS");
        int instructionCovered = report != null ? report.getInstructionCovered() : sum(rows, "CLASS", CoverageReportEntity::getInstructionCovered);
        int instructionTotal = report != null ? report.getInstructionTotal() : sum(rows, "CLASS", CoverageReportEntity::getInstructionTotal);

        List<CoverageResponse.PackageCoverage> packages = rows.stream()
                .filter(r -> "PACKAGE".equals(r.getScope()))
                .map(r -> new CoverageResponse.PackageCoverage(
                        r.getClassFqcn(),
                        r.getLineCovered(), r.getLineTotal(),
                        r.getBranchCovered(), r.getBranchTotal(),
                        r.getMethodCovered(), r.getMethodTotal()))
                .toList();

        List<CoverageResponse.ClassCoverage> classes = rows.stream()
                .filter(r -> "CLASS".equals(r.getScope()))
                .map(r -> new CoverageResponse.ClassCoverage(
                        r.getId(),
                        r.getClassFqcn(),
                        packageOf(r.getClassFqcn()),
                        r.getLineCovered(), r.getLineTotal(),
                        r.getBranchCovered(), r.getBranchTotal(),
                        r.getMethodCovered(), r.getMethodTotal(),
                        r.getInstructionCovered(), r.getInstructionTotal()))
                .toList();

        return new CoverageResponse(executionId,
                lineCovered, lineTotal, branchCovered, branchTotal,
                methodCovered, methodTotal, classCovered, classTotal,
                instructionCovered, instructionTotal, packages, classes);
    }

    private int sum(List<CoverageReportEntity> rows, String scope,
                    java.util.function.ToIntFunction<CoverageReportEntity> mapper) {
        return rows.stream().filter(r -> scope.equals(r.getScope())).mapToInt(mapper).sum();
    }

    private int count(List<CoverageReportEntity> rows, String scope) {
        return (int) rows.stream().filter(r -> scope.equals(r.getScope())).count();
    }

    private String packageOf(String fqcn) {
        int idx = fqcn.lastIndexOf('.');
        return idx > 0 ? fqcn.substring(0, idx) : "";
    }
}
