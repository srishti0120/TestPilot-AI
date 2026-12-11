package com.testpilot.reporting;

import com.testpilot.common.ApiResponse;
import com.testpilot.reporting.dto.MutationResponse;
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
public class MutationController {

    private final MutationService mutationService;

    public MutationController(MutationService mutationService) {
        this.mutationService = mutationService;
    }

    @GetMapping("/{executionId}/mutation")
    public ResponseEntity<ApiResponse<MutationResponse>> getMutation(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId
    ) {
        MutationResponse mutation = mutationService.getMutation(user.getId(), executionId);
        return ResponseEntity.ok(ApiResponse.ok(mutation));
    }
}
