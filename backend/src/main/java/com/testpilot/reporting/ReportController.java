package com.testpilot.reporting;

import com.testpilot.common.ApiResponse;
import com.testpilot.reporting.dto.ReportResponse;
import com.testpilot.security.AuthenticatedUser;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/executions/{executionId}/reports")
    public ResponseEntity<ApiResponse<List<ReportResponse>>> listReports(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId
    ) {
        List<ReportResponse> reports = reportService.listReports(user.getId(), executionId);
        return ResponseEntity.ok(ApiResponse.ok(reports));
    }

    @PostMapping("/executions/{executionId}/reports")
    public ResponseEntity<ApiResponse<ReportResponse>> generateReport(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String format = body != null ? body.get("format") : "HTML";
        ReportResponse report = reportService.generateReport(user.getId(), executionId, format);
        return ResponseEntity.ok(ApiResponse.ok("Report generated", report));
    }

    @GetMapping("/reports/{reportId}/download")
    public ResponseEntity<byte[]> downloadReport(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID reportId
    ) {
        ReportService.DownloadableReport report = reportService.downloadReport(user.getId(), reportId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + report.fileName() + "\"")
                .contentType(MediaType.parseMediaType(report.contentType()))
                .body(report.content());
    }
}
