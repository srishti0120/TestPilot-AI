package com.testpilot.reporting;

import com.testpilot.common.ApiResponse;
import com.testpilot.reporting.dto.CoverageResponse;
import com.testpilot.security.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/executions")
public class CoverageController {

    private final CoverageService coverageService;

    public CoverageController(CoverageService coverageService) {
        this.coverageService = coverageService;
    }

    @GetMapping("/{executionId}/coverage")
    public ResponseEntity<ApiResponse<CoverageResponse>> getCoverage(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId
    ) {
        CoverageResponse coverage = coverageService.getCoverage(user.getId(), executionId);
        return ResponseEntity.ok(ApiResponse.ok(coverage));
    }
}
