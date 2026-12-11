package com.testpilot.analyzer;

import com.testpilot.analyzer.dto.AnalysisSummaryResponse;
import com.testpilot.common.ApiResponse;
import com.testpilot.security.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final CodeAnalysisService codeAnalysisService;

    public AnalysisController(CodeAnalysisService codeAnalysisService) {
        this.codeAnalysisService = codeAnalysisService;
    }

    @PostMapping("/versions/{versionId}")
    public ResponseEntity<ApiResponse<AnalysisSummaryResponse>> analyzeVersion(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID versionId
    ) {
        AnalysisSummaryResponse result = codeAnalysisService.analyzeVersion(user.getId(), versionId);
        return ResponseEntity.ok(ApiResponse.ok("Source code AST analysis completed", result));
    }

    @GetMapping("/versions/{versionId}")
    public ResponseEntity<ApiResponse<AnalysisSummaryResponse>> getAnalysis(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID versionId
    ) {
        AnalysisSummaryResponse result = codeAnalysisService.getAnalysis(user.getId(), versionId);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }
}
