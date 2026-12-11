package com.testpilot.execution;

import com.testpilot.config.AppProperties;
import com.testpilot.execution.dto.TestExecutionResponse;
import com.testpilot.generator.TestSuiteEntity;
import com.testpilot.project.ProjectVersionEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.testpilot.generator.SandboxCompilationChecker;
import com.testpilot.execution.TestResultParser.ParsedExecutionResult;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

@Component
public class ExecutionJobManager {

    private static final Logger log = LoggerFactory.getLogger(ExecutionJobManager.class);

    private final AppProperties appProperties;
    private final DockerExecutionEngine executionEngine;
    private final TestResultParser resultParser;
    private final SandboxCompilationChecker compilationChecker;
    private final TestExecutionRepository executionRepository;
    private final TestResultRepository resultRepository;
    private final ExecutionLogRepository logRepository;
    private final com.testpilot.reporting.CoverageService coverageService;
    private final com.testpilot.reporting.MutationService mutationService;

    private final Map<UUID, CompletableFuture<ExecutionJob>> runningJobs = new ConcurrentHashMap<>();
    private final ExecutorService executorService;
    private final AtomicLong logSequence = new AtomicLong(0);
    private final TransactionTemplate transactionTemplate;

    public ExecutionJobManager(
            AppProperties appProperties,
            DockerExecutionEngine executionEngine,
            TestResultParser resultParser,
            SandboxCompilationChecker compilationChecker,
            TestExecutionRepository executionRepository,
            TestResultRepository resultRepository,
            ExecutionLogRepository logRepository,
            com.testpilot.reporting.CoverageService coverageService,
            com.testpilot.reporting.MutationService mutationService,
            PlatformTransactionManager transactionManager
    ) {
        this.appProperties = appProperties;
        this.executionEngine = executionEngine;
        this.resultParser = resultParser;
        this.compilationChecker = compilationChecker;
        this.executionRepository = executionRepository;
        this.resultRepository = resultRepository;
        this.logRepository = logRepository;
        this.coverageService = coverageService;
        this.mutationService = mutationService;

        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        this.executorService = new ThreadPoolExecutor(
                2,
                4,
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(),
                new ThreadFactoryBuilder().setNameFormat("testpilot-exec-%d").build(),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    public UUID startExecution(
            UUID userId,
            ProjectVersionEntity version,
            TestSuiteEntity suite,
            boolean runCoverage,
            boolean runMutation,
            int timeoutSeconds,
            Consumer<TestExecutionResponse> onUpdate
    ) {
        // Persist + commit in its own transaction before dispatching the background job,
        // so the async execution thread can read the committed row.
        TestExecutionEntity execution = transactionTemplate.execute(status -> {
            TestExecutionEntity e = new TestExecutionEntity();
            e.setVersion(version);
            e.setTriggeredBy(version.getProject().getUser());
            e.setStatus("RUNNING");
            e.setStage("PREPARING");
            e.setRunCoverage(runCoverage);
            e.setRunMutation(runMutation);
            e.setStartedAt(Instant.now());
            return executionRepository.save(e);
        });

        UUID executionId = execution.getId();

        CompletableFuture<ExecutionJob> future = CompletableFuture.supplyAsync(() -> {
            return runExecutionJob(executionId, version, suite, runCoverage, runMutation, timeoutSeconds, onUpdate);
        }, executorService).whenComplete((job, throwable) -> {
            runningJobs.remove(executionId);
            if (throwable != null) {
                log.error("Execution job {} failed: {}", executionId, throwable.getMessage(), throwable);
                handleExecutionError(executionId, throwable);
            }
        });

        runningJobs.put(executionId, future);
        return executionId;
    }

    private ExecutionJob runExecutionJob(
            UUID executionId,
            ProjectVersionEntity version,
            TestSuiteEntity suite,
            boolean runCoverage,
            boolean runMutation,
            int timeoutSeconds,
            Consumer<TestExecutionResponse> onUpdate
    ) {
        logSequence.set(0);

        updateExecutionStatus(executionId, "RUNNING", "PREPARING", onUpdate);
        appendLog(executionId, "stdout", "Initializing test execution for " + suite.getTargetClassFqcn());

        Path projectRoot = Paths.get(version.getStoragePath()).toAbsolutePath().normalize();

        updateExecutionStatus(executionId, "RUNNING", "COMPILING", onUpdate);
        appendLog(executionId, "stdout", "Compiling project and test code...");

        SandboxCompilationChecker.CompileResult compileResult = compilationChecker.verifyCompilation(
                projectRoot, suite.getGeneratedFilePath(), suite.getSourceCode()
        );

        if (!compileResult.compiled()) {
            appendLog(executionId, "stderr", "Compilation failed: " + compileResult.errorMessage());
            updateExecutionStatus(executionId, "FAILED", "COMPILATION_FAILED", onUpdate);
            completeExecution(executionId, -1, "FAILED", "Compilation failed: " + compileResult.errorMessage(), onUpdate);
            return new ExecutionJob(executionId, "FAILED", "Compilation failed");
        }

        appendLog(executionId, "stdout", "Compilation successful");

        updateExecutionStatus(executionId, "RUNNING", "EXECUTING", onUpdate);
        appendLog(executionId, "stdout", "Starting test execution in isolated Docker container...");

        DockerExecutionEngine.ExecutionResult execResult = executionEngine.executeTests(
                projectRoot, suite, runCoverage, runMutation, timeoutSeconds,
                (stream, message) -> appendLog(executionId, stream, message)
        );

        try {
            if (!execResult.isSuccess() && execResult.getExitCode() != 0 && execResult.getExitCode() != -1) {
                // Tests ran but some failed - this is not an error, parse results
                appendLog(executionId, "stdout", "Tests completed with failures, parsing results...");
            } else if (execResult.getExitCode() == -1) {
                // Timeout or engine error
                updateExecutionStatus(executionId, "FAILED", "EXECUTION_ERROR", onUpdate);
                completeExecution(executionId, -1, "FAILED", execResult.getErrorMessage(), onUpdate);
                return new ExecutionJob(executionId, "FAILED", execResult.getErrorMessage());
            }

            updateExecutionStatus(executionId, "RUNNING", "PARSING_RESULTS", onUpdate);
            appendLog(executionId, "stdout", "Parsing test results...");

            ParsedExecutionResult parsed = resultParser.parseSurefireReports(
                    Paths.get(execResult.getSurefireReportsDir())
            );

            saveTestResults(executionId, parsed.testResults());

            if (runCoverage && execResult.getJacocoReportPath() != null) {
                appendLog(executionId, "stdout", "Parsing JaCoCo coverage report...");
                coverageService.parseAndStore(executionId, Paths.get(execResult.getJacocoReportPath()));
            }

            if (runMutation && execResult.getPitReportPath() != null) {
                appendLog(executionId, "stdout", "Parsing PIT mutation report...");
                mutationService.parseAndStore(executionId, Paths.get(execResult.getPitReportPath()));
            }

            updateExecutionStatus(executionId, "RUNNING", "FINALIZING", onUpdate);
            appendLog(executionId, "stdout", "Test execution completed. " +
                    parsed.passedTests() + " passed, " +
                    parsed.failedTests() + " failed, " +
                    parsed.errorTests() + " errors, " +
                    parsed.skippedTests() + " skipped");

            String finalStatus = (parsed.failedTests() > 0 || parsed.errorTests() > 0) ? "PARTIAL_SUCCESS" : "SUCCESS";
            completeExecution(
                    executionId,
                    execResult.getExitCode(),
                    finalStatus,
                    null,
                    onUpdate,
                    parsed.totalTests(),
                    parsed.passedTests(),
                    parsed.failedTests(),
                    parsed.errorTests(),
                    parsed.skippedTests(),
                    execResult.getDurationMs()
            );

            return new ExecutionJob(executionId, finalStatus, "Completed");
        } finally {
            executionEngine.cleanupWorkspace(execResult.getWorkspaceDir());
        }
    }

    private void updateExecutionStatus(
            UUID executionId, String status, String stage, Consumer<TestExecutionResponse> onUpdate
    ) {
        executionRepository.findById(executionId).ifPresent(e -> {
            e.setStatus(status);
            e.setStage(stage);
            executionRepository.save(e);
            if (onUpdate != null) {
                onUpdate.accept(toResponse(e));
            }
        });
    }

    private void completeExecution(
            UUID executionId,
            int exitCode,
            String status,
            String errorMessage,
            Consumer<TestExecutionResponse> onUpdate,
            int totalTests,
            int passedTests,
            int failedTests,
            int errorTests,
            int skippedTests,
            long durationMs
    ) {
        executionRepository.findById(executionId).ifPresent(e -> {
            e.setStatus(status);
            e.setStage("COMPLETED");
            e.setExitCode(exitCode);
            e.setTotalTests(totalTests);
            e.setPassedTests(passedTests);
            e.setFailedTests(failedTests);
            e.setErrorTests(errorTests);
            e.setSkippedTests(skippedTests);
            e.setDurationMs(durationMs);
            e.setFinishedAt(Instant.now());
            executionRepository.save(e);
            if (onUpdate != null) {
                onUpdate.accept(toResponse(e));
            }
        });
    }

    private void completeExecution(UUID executionId, int exitCode, String status, String errorMessage, Consumer<TestExecutionResponse> onUpdate) {
        executionRepository.findById(executionId).ifPresent(e -> {
            e.setStatus(status);
            e.setStage("COMPLETED");
            e.setExitCode(exitCode);
            e.setFinishedAt(Instant.now());
            executionRepository.save(e);
            if (onUpdate != null) {
                onUpdate.accept(toResponse(e));
            }
        });
    }

    private void handleExecutionError(UUID executionId, Throwable throwable) {
        executionRepository.findById(executionId).ifPresent(e -> {
            e.setStatus("FAILED");
            e.setStage("ERROR");
            e.setExitCode(-1);
            e.setFinishedAt(Instant.now());
            executionRepository.save(e);
        });
        appendLog(executionId, "stderr", "Execution failed: " + throwable.getMessage());
    }

    private void appendLog(UUID executionId, String stream, String message) {
        long seq = logSequence.incrementAndGet();
        ExecutionLogEntity logEntry = new ExecutionLogEntity();
        TestExecutionEntity execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new IllegalStateException("Execution not found: " + executionId));
        logEntry.setExecution(execution);
        logEntry.setSeqNo(seq);
        logEntry.setStream(stream);
        logEntry.setMessage(message);
        logRepository.save(logEntry);
    }

    private void saveTestResults(UUID executionId, List<TestResultParser.ParsedTestResult> results) {
        TestExecutionEntity execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new IllegalStateException("Execution not found: " + executionId));

        for (TestResultParser.ParsedTestResult r : results) {
            TestResultEntity entity = new TestResultEntity();
            entity.setExecution(execution);
            entity.setClassName(r.className());
            entity.setMethodName(r.methodName());
            entity.setStatus(r.status());
            entity.setDurationMs(Math.round(r.durationSeconds() * 1000));
            entity.setErrorType(r.failureType());
            entity.setErrorMessage(r.failureMessage());
            entity.setStackTrace(r.stackTrace());
            resultRepository.save(entity);
        }
    }

    public Optional<TestExecutionEntity> getExecution(UUID executionId) {
        return executionRepository.findById(executionId);
    }

    public List<ExecutionLogEntity> getLogs(UUID executionId, long afterSeqNo) {
        if (afterSeqNo <= 0) {
            return logRepository.findByExecutionIdOrderBySeqNoAsc(executionId);
        }
        return logRepository.findByExecutionIdAndSeqNoGreaterThan(executionId, afterSeqNo);
    }

    public void cancelExecution(UUID executionId) {
        CompletableFuture<ExecutionJob> future = runningJobs.remove(executionId);
        if (future != null) {
            future.cancel(true);
            executionRepository.findById(executionId).ifPresent(e -> {
                e.setStatus("CANCELLED");
                e.setStage("CANCELLED");
                e.setFinishedAt(Instant.now());
                executionRepository.save(e);
            });
            appendLog(executionId, "stdout", "Execution cancelled by user");
        }
    }

    public boolean isRunning(UUID executionId) {
        CompletableFuture<ExecutionJob> future = runningJobs.get(executionId);
        return future != null && !future.isDone();
    }

    public TestExecutionResponse toResponse(TestExecutionEntity e) {
        return new TestExecutionResponse(
                e.getId(),
                e.getVersion().getId(),
                e.getStatus(),
                e.getStage(),
                e.isRunCoverage(),
                e.isRunMutation(),
                e.getContainerName(),
                e.getTotalTests(),
                e.getPassedTests(),
                e.getFailedTests(),
                e.getErrorTests(),
                e.getSkippedTests(),
                e.getExitCode(),
                e.getDurationMs(),
                e.getStartedAt(),
                e.getFinishedAt(),
                e.getCreatedAt()
        );
    }

    public void shutdown() {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(30, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException ex) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private record ExecutionJob(UUID executionId, String status, String message) {}

    // Thread factory with custom name
    private static class ThreadFactoryBuilder {
        private String nameFormat = "testpilot-exec-%d";

        public ThreadFactoryBuilder setNameFormat(String format) {
            this.nameFormat = format;
            return this;
        }

        public ThreadFactory build() {
            return new ThreadFactory() {
                private final AtomicLong counter = new AtomicLong(0);
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, String.format(nameFormat, counter.incrementAndGet()));
                    t.setDaemon(true);
                    return t;
                }
            };
        }
    }
}