package com.testpilot.generator;

import com.testpilot.common.ApiResponse;
import com.testpilot.generator.dto.GenerateTestsRequest;
import com.testpilot.generator.dto.TestSuiteResponse;
import com.testpilot.generator.dto.UpdateTestSuiteRequest;
import com.testpilot.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/generation")
public class GenerationController {

    private final TestGenerationService generationService;

    public GenerationController(TestGenerationService generationService) {
        this.generationService = generationService;
    }

    @PostMapping("/versions/{versionId}")
    public ResponseEntity<ApiResponse<List<TestSuiteResponse>>> generateTests(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID versionId,
            @Valid @RequestBody(required = false) GenerateTestsRequest request
    ) {
        List<TestSuiteResponse> suites = generationService.generateForVersion(user.getId(), versionId, request);
        return ResponseEntity.ok(ApiResponse.ok("Test suites generated", suites));
    }

    @GetMapping("/versions/{versionId}/suites")
    public ResponseEntity<ApiResponse<List<TestSuiteResponse>>> listSuites(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID versionId
    ) {
        List<TestSuiteResponse> suites = generationService.listSuites(user.getId(), versionId);
        return ResponseEntity.ok(ApiResponse.ok(suites));
    }

    @PutMapping("/suites/{suiteId}")
    public ResponseEntity<ApiResponse<TestSuiteResponse>> updateSuite(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID suiteId,
            @Valid @RequestBody UpdateTestSuiteRequest request
    ) {
        TestSuiteResponse updated = generationService.updateSuiteCode(user.getId(), suiteId, request);
        return ResponseEntity.ok(ApiResponse.ok("Test suite updated", updated));
    }

    @DeleteMapping("/suites/{suiteId}")
    public ResponseEntity<ApiResponse<Void>> deleteSuite(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID suiteId
    ) {
        generationService.deleteSuite(user.getId(), suiteId);
        return ResponseEntity.ok(ApiResponse.ok("Test suite deleted", null));
    }
}