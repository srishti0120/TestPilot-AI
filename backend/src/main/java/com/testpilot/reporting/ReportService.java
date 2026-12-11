package com.testpilot.reporting;

import com.testpilot.common.ResourceNotFoundException;
import com.testpilot.config.AppProperties;
import com.testpilot.execution.TestExecutionEntity;
import com.testpilot.execution.TestExecutionRepository;
import com.testpilot.execution.TestResultEntity;
import com.testpilot.execution.TestResultRepository;
import com.testpilot.reporting.dto.ReportResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private final TestExecutionRepository executionRepository;
    private final TestResultRepository resultRepository;
    private final CoverageReportRepository coverageRepository;
    private final MutationReportRepository mutationRepository;
    private final GeneratedReportRepository reportRepository;
    private final AppProperties appProperties;

    public ReportService(
            TestExecutionRepository executionRepository,
            TestResultRepository resultRepository,
            CoverageReportRepository coverageRepository,
            MutationReportRepository mutationRepository,
            GeneratedReportRepository reportRepository,
            AppProperties appProperties
    ) {
        this.executionRepository = executionRepository;
        this.resultRepository = resultRepository;
        this.coverageRepository = coverageRepository;
        this.mutationRepository = mutationRepository;
        this.reportRepository = reportRepository;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public List<ReportResponse> listReports(UUID userId, UUID executionId) {
        executionRepository.findByIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test execution not found."));
        return reportRepository.findByExecutionIdOrderByCreatedAtDesc(executionId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ReportResponse generateReport(UUID userId, UUID executionId, String formatRequest) {
        TestExecutionEntity execution = executionRepository.findByIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test execution not found."));

        String format = formatRequest == null || formatRequest.isBlank()
                ? "HTML" : formatRequest.trim().toUpperCase(Locale.ROOT);
        if (!format.equals("HTML") && !format.equals("PDF")) {
            throw new IllegalArgumentException("Unsupported report format: " + formatRequest);
        }

        List<String> lines = buildReportLines(execution);
        byte[] content;
        String extension;
        String contentType;
        if (format.equals("PDF")) {
            content = PdfReportWriter.write(lines);
            extension = "pdf";
            contentType = "application/pdf";
        } else {
            content = buildHtml(execution, lines).getBytes(StandardCharsets.UTF_8);
            extension = "html";
            contentType = "text/html";
        }

        String fileName = "testpilot-report-"
                + executionId.toString().substring(0, 8) + "-"
                + STAMP.format(Instant.now()) + "." + extension;
        Path directory = reportDirectory(executionId);
        Path target = directory.resolve(fileName);
        try {
            Files.createDirectories(directory);
            Files.write(target, content);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to write report file: " + ex.getMessage(), ex);
        }

        GeneratedReportEntity entity = new GeneratedReportEntity();
        entity.setExecution(execution);
        entity.setFormat(format);
        entity.setFileName(fileName);
        entity.setFilePath(target.toAbsolutePath().toString());
        entity.setSizeBytes(content.length);
        GeneratedReportEntity saved = reportRepository.save(entity);

        log.info("Generated {} report {} ({} bytes) for execution {}",
                contentType, fileName, content.length, executionId);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public DownloadableReport downloadReport(UUID userId, UUID reportId) {
        GeneratedReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found."));
        // Enforce ownership through the execution -> version -> project -> user chain.
        executionRepository.findByIdAndUserId(report.getExecution().getId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found."));

        Path path = Paths.get(report.getFilePath());
        if (!Files.exists(path)) {
            throw new ResourceNotFoundException("Report file is no longer available on disk.");
        }
        try {
            byte[] content = Files.readAllBytes(path);
            String contentType = "PDF".equals(report.getFormat()) ? "application/pdf" : "text/html";
            return new DownloadableReport(report.getFileName(), contentType, content);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read report file: " + ex.getMessage(), ex);
        }
    }

    private List<String> buildReportLines(TestExecutionEntity execution) {
        List<String> lines = new ArrayList<>();
        lines.add("TestPilot AI - Test Execution Report");
        lines.add("====================================");
        lines.add("");
        lines.add("Execution ID: " + execution.getId());
        lines.add("Project Version: " + execution.getVersion().getId());
        lines.add("Status: " + execution.getStatus());
        lines.add("Stage: " + execution.getStage());
        lines.add("Started: " + execution.getStartedAt());
        lines.add("Finished: " + execution.getFinishedAt());
        lines.add("Duration: " + (execution.getDurationMs() != null ? execution.getDurationMs() + " ms" : "n/a"));
        lines.add("");
        lines.add("Summary");
        lines.add("-------");
        lines.add("Total: " + execution.getTotalTests()
                + "  Passed: " + execution.getPassedTests()
                + "  Failed: " + execution.getFailedTests()
                + "  Errors: " + execution.getErrorTests()
                + "  Skipped: " + execution.getSkippedTests());
        lines.add("");

        List<TestResultEntity> results = resultRepository.findByExecutionIdOrderByCreatedAtAsc(execution.getId());
        lines.add("Test Results (" + results.size() + ")");
        lines.add("------------");
        for (TestResultEntity result : results) {
            lines.add(String.format("[%s] %s#%s (%d ms)%s",
                    result.getStatus(),
                    result.getClassName(),
                    result.getMethodName(),
                    result.getDurationMs(),
                    result.getErrorMessage() != null ? " - " + result.getErrorMessage() : ""));
        }
        lines.add("");

        List<CoverageReportEntity> coverage = coverageRepository.findByExecutionId(execution.getId());
        coverage.stream().filter(c -> "REPORT".equals(c.getScope())).findFirst().ifPresent(report -> {
            lines.add("Coverage");
            lines.add("--------");
            lines.add("Lines: " + percentage(report.getLineCovered(), report.getLineTotal())
                    + " (" + report.getLineCovered() + "/" + report.getLineTotal() + ")");
            lines.add("Branches: " + percentage(report.getBranchCovered(), report.getBranchTotal())
                    + " (" + report.getBranchCovered() + "/" + report.getBranchTotal() + ")");
            lines.add("Methods: " + percentage(report.getMethodCovered(), report.getMethodTotal())
                    + " (" + report.getMethodCovered() + "/" + report.getMethodTotal() + ")");
            lines.add("Instructions: " + percentage(report.getInstructionCovered(), report.getInstructionTotal())
                    + " (" + report.getInstructionCovered() + "/" + report.getInstructionTotal() + ")");
            lines.add("");
        });

        mutationRepository.findByExecutionId(execution.getId()).ifPresent(mutation -> {
            lines.add("Mutation Testing");
            lines.add("----------------");
            lines.add("Total mutations: " + mutation.getTotalMutations());
            lines.add("Killed: " + mutation.getKilledMutations());
            lines.add("Survived: " + mutation.getSurvivedMutations());
            lines.add("No coverage: " + mutation.getNoCoverageMutations());
            lines.add("Mutation score: " + mutation.getMutationScore() + "%");
            lines.add("");
        });

        lines.add("Generated by TestPilot AI at " + Instant.now());
        return lines;
    }

    private String buildHtml(TestExecutionEntity execution, List<String> lines) {
        List<TestResultEntity> results = resultRepository.findByExecutionIdOrderByCreatedAtAsc(execution.getId());
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
                .append("<title>TestPilot AI Report</title>\n")
                .append("<style>body{font-family:Arial,Helvetica,sans-serif;margin:32px;color:#0f172a;}")
                .append("h1{font-size:22px;} table{border-collapse:collapse;width:100%;margin-top:12px;}")
                .append("th,td{border:1px solid #cbd5e1;padding:6px 10px;font-size:13px;text-align:left;}")
                .append("th{background:#e2e8f0;} .PASSED{color:#047857;} .FAILED,.ERROR{color:#b91c1c;}")
                .append(".SKIPPED{color:#b45309;} pre{background:#f1f5f9;padding:12px;font-size:12px;}")
                .append("</style>\n</head>\n<body>\n");
        html.append("<h1>TestPilot AI &mdash; Test Execution Report</h1>\n");
        html.append("<pre>");
        for (String line : lines) {
            html.append(escapeHtml(line)).append('\n');
        }
        html.append("</pre>\n");
        html.append("<h2>Test Results</h2>\n<table>\n<tr><th>Status</th><th>Class</th><th>Method</th>")
                .append("<th>Duration (ms)</th><th>Message</th></tr>\n");
        for (TestResultEntity result : results) {
            html.append("<tr><td class=\"").append(escapeHtml(result.getStatus())).append("\">")
                    .append(escapeHtml(result.getStatus())).append("</td><td>")
                    .append(escapeHtml(result.getClassName())).append("</td><td>")
                    .append(escapeHtml(result.getMethodName())).append("</td><td>")
                    .append(result.getDurationMs()).append("</td><td>")
                    .append(escapeHtml(result.getErrorMessage() == null ? "" : result.getErrorMessage()))
                    .append("</td></tr>\n");
        }
        html.append("</table>\n</body>\n</html>\n");
        return html.toString();
    }

    private String percentage(int covered, int total) {
        if (total == 0) {
            return "0.0%";
        }
        return String.format(Locale.ROOT, "%.1f%%", (covered * 100.0) / total);
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private Path reportDirectory(UUID executionId) {
        return Paths.get(appProperties.getStorage().getRootDir())
                .toAbsolutePath()
                .normalize()
                .resolve("reports")
                .resolve(executionId.toString());
    }

    private ReportResponse toResponse(GeneratedReportEntity entity) {
        return new ReportResponse(
                entity.getId(),
                entity.getExecution().getId(),
                entity.getFormat(),
                entity.getFileName(),
                entity.getSizeBytes(),
                entity.getCreatedAt());
    }

    public record DownloadableReport(String fileName, String contentType, byte[] content) {
    }
}
