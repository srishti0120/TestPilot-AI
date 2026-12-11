package com.testpilot.execution;

import com.testpilot.common.ApiResponse;
import com.testpilot.execution.dto.ExecuteTestsRequest;
import com.testpilot.execution.dto.TestExecutionResponse;
import com.testpilot.execution.dto.TestResultResponse;
import com.testpilot.execution.dto.ExecutionLogResponse;
import com.testpilot.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

@RestController
@RequestMapping("/api/executions")
public class TestExecutionController {

    private final TestExecutionService executionService;
    private final ExecutionJobManager jobManager;

    private final List<SseEmitter> activeEmitters = new CopyOnWriteArrayList<>();

    public TestExecutionController(TestExecutionService executionService, ExecutionJobManager jobManager) {
        this.executionService = executionService;
        this.jobManager = jobManager;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TestExecutionResponse>> executeTests(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ExecuteTestsRequest request
    ) {
        final SseEmitter emitter = new SseEmitter(-1L);
        activeEmitters.add(emitter);
        emitter.onCompletion(() -> activeEmitters.remove(emitter));
        emitter.onTimeout(() -> activeEmitters.remove(emitter));
        emitter.onError((ex) -> activeEmitters.remove(emitter));

        Consumer<TestExecutionResponse> progressCallback = update -> {
            try {
                emitter.send(SseEmitter.event().name("progress").data(update));
            } catch (IOException ex) {
                activeEmitters.remove(emitter);
            }
        };

        TestExecutionResponse response = executionService.executeTests(user.getId(), request, progressCallback);
        return ResponseEntity.ok(ApiResponse.ok("Test execution started", response));
    }

    @GetMapping("/stream/{executionId}")
    public SseEmitter streamExecution(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId
    ) {
        executionService.getExecution(user.getId(), executionId);

        SseEmitter emitter = new SseEmitter(-1L);
        activeEmitters.add(emitter);
        emitter.onCompletion(() -> activeEmitters.remove(emitter));
        emitter.onTimeout(() -> activeEmitters.remove(emitter));
        emitter.onError((ex) -> activeEmitters.remove(emitter));

        new Thread(() -> {
            long lastSeqNo = 0;
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    TestExecutionResponse execution = executionService.getExecution(user.getId(), executionId);
                    emitter.send(SseEmitter.event().name("progress").data(execution));

                    List<ExecutionLogResponse> logs = executionService.getLogs(user.getId(), executionId, lastSeqNo);
                    for (ExecutionLogResponse log : logs) {
                        emitter.send(SseEmitter.event().name("log").data(log));
                        lastSeqNo = Math.max(lastSeqNo, log.seqNo());
                    }

                    if ("SUCCESS".equals(execution.status()) || "FAILED".equals(execution.status())
                            || "PARTIAL_SUCCESS".equals(execution.status()) || "CANCELLED".equals(execution.status())) {
                        emitter.send(SseEmitter.event().name("complete").data(execution));
                        break;
                    }

                    Thread.sleep(1000);
                }
            } catch (Exception ex) {
                try {
                    emitter.send(SseEmitter.event().name("error").data(ex.getMessage()));
                } catch (IOException ignored) {
                }
            } finally {
                emitter.complete();
                activeEmitters.remove(emitter);
            }
        }).start();

        return emitter;
    }

    @GetMapping("/{executionId}")
    public ResponseEntity<ApiResponse<TestExecutionResponse>> getExecution(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId
    ) {
        TestExecutionResponse execution = executionService.getExecution(user.getId(), executionId);
        return ResponseEntity.ok(ApiResponse.ok(execution));
    }

    @GetMapping("/versions/{versionId}")
    public ResponseEntity<ApiResponse<List<TestExecutionResponse>>> listExecutions(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID versionId
    ) {
        List<TestExecutionResponse> executions = executionService.listExecutions(user.getId(), versionId);
        return ResponseEntity.ok(ApiResponse.ok(executions));
    }

    @GetMapping("/{executionId}/results")
    public ResponseEntity<ApiResponse<List<TestResultResponse>>> getResults(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId
    ) {
        List<TestResultResponse> results = executionService.getResults(user.getId(), executionId);
        return ResponseEntity.ok(ApiResponse.ok(results));
    }

    @GetMapping("/{executionId}/logs")
    public ResponseEntity<ApiResponse<List<ExecutionLogResponse>>> getLogs(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId,
            @RequestParam(required = false) Long afterSeqNo
    ) {
        List<ExecutionLogResponse> logs = executionService.getLogs(user.getId(), executionId, afterSeqNo);
        return ResponseEntity.ok(ApiResponse.ok(logs));
    }

    @PostMapping("/{executionId}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancelExecution(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID executionId
    ) {
        executionService.cancelExecution(user.getId(), executionId);
        return ResponseEntity.ok(ApiResponse.ok("Execution cancelled", null));
    }
}