package com.testpilot.reporting;

import com.testpilot.common.ApiResponse;
import com.testpilot.reporting.dto.RegressionRequest;
import com.testpilot.reporting.dto.RegressionResponse;
import com.testpilot.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/regression")
public class RegressionController {

    private final RegressionService regressionService;

    public RegressionController(RegressionService regressionService) {
        this.regressionService = regressionService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RegressionResponse>> runRegression(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody RegressionRequest request
    ) {
        RegressionResponse result = regressionService.runRegression(user.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Regression analysis completed", result));
    }
}
