package com.testpilot.execution;

import com.testpilot.common.BadRequestException;
import com.testpilot.common.ResourceNotFoundException;
import com.testpilot.execution.dto.ExecuteTestsRequest;
import com.testpilot.execution.dto.TestExecutionResponse;
import com.testpilot.execution.dto.TestResultResponse;
import com.testpilot.execution.dto.ExecutionLogResponse;
import com.testpilot.generator.TestSuiteEntity;
import com.testpilot.generator.TestSuiteRepository;
import com.testpilot.project.ProjectVersionEntity;
import com.testpilot.project.ProjectVersionRepository;
import com.testpilot.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Service
public class TestExecutionService {

    private final ProjectVersionRepository versionRepository;
    private final TestSuiteRepository suiteRepository;
    private final TestExecutionRepository executionRepository;
    private final TestResultRepository resultRepository;
    private final ExecutionJobManager jobManager;

    public TestExecutionService(
            ProjectVersionRepository versionRepository,
            TestSuiteRepository suiteRepository,
            TestExecutionRepository executionRepository,
            TestResultRepository resultRepository,
            ExecutionJobManager jobManager
    ) {
        this.versionRepository = versionRepository;
        this.suiteRepository = suiteRepository;
        this.executionRepository = executionRepository;
        this.resultRepository = resultRepository;
        this.jobManager = jobManager;
    }

    @Transactional
    public TestExecutionResponse executeTests(
            UUID userId,
            ExecuteTestsRequest request,
            Consumer<TestExecutionResponse> onProgress
    ) {
        ProjectVersionEntity version = versionRepository.findByIdAndUserId(request.versionId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project version not found."));

        TestSuiteEntity suite = suiteRepository.findByIdAndUserId(request.suiteId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test suite not found."));

        if (!suite.getVersion().getId().equals(version.getId())) {
            throw new BadRequestException("Test suite does not belong to the specified project version.");
        }

        if (!suite.isCompiled()) {
            throw new BadRequestException("Test suite has compilation errors and cannot be executed. " +
                    "Please fix the test code first: " + suite.getCompileError());
        }

        UUID executionId = jobManager.startExecution(
                userId,
                version,
                suite,
                request.runCoverage(),
                request.runMutation(),
                request.timeoutSeconds(),
                onProgress
        );

        return jobManager.toResponse(jobManager.getExecution(executionId).orElseThrow());
    }

    @Transactional(readOnly = true)
    public TestExecutionResponse getExecution(UUID userId, UUID executionId) {
        return executionRepository.findByIdAndUserId(executionId, userId)
                .map(jobManager::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Test execution not found."));
    }

    @Transactional(readOnly = true)
    public List<TestExecutionResponse> listExecutions(UUID userId, UUID versionId) {
        return executionRepository.findByVersionIdAndUserId(versionId, userId)
                .stream()
                .map(jobManager::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TestResultResponse> getResults(UUID userId, UUID executionId) {
        executionRepository.findByIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test execution not found."));

        return resultRepository.findByExecutionIdOrderByCreatedAtAsc(executionId)
                .stream()
                .map(this::toResultResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ExecutionLogResponse> getLogs(UUID userId, UUID executionId, Long afterSeqNo) {
        executionRepository.findByIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test execution not found."));

        long seq = afterSeqNo != null ? afterSeqNo : 0;
        return jobManager.getLogs(executionId, seq)
                .stream()
                .map(this::toLogResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public void cancelExecution(UUID userId, UUID executionId) {
        executionRepository.findByIdAndUserId(executionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Test execution not found."));

        if (jobManager.isRunning(executionId)) {
            jobManager.cancelExecution(executionId);
        } else {
            throw new BadRequestException("Execution is not running and cannot be cancelled.");
        }
    }

    private TestResultResponse toResultResponse(TestResultEntity entity) {
        return new TestResultResponse(
                entity.getId(),
                entity.getExecution().getId(),
                entity.getTestCase() != null ? entity.getTestCase().getId() : null,
                entity.getClassName(),
                entity.getMethodName(),
                entity.getStatus(),
                entity.getDurationMs(),
                entity.getErrorType(),
                entity.getErrorMessage(),
                entity.getStackTrace(),
                entity.getCreatedAt()
        );
    }

    private ExecutionLogResponse toLogResponse(ExecutionLogEntity entity) {
        return new ExecutionLogResponse(
                entity.getId(),
                entity.getExecution().getId(),
                entity.getSeqNo(),
                entity.getStream(),
                entity.getMessage(),
                entity.getLoggedAt()
        );
    }
}