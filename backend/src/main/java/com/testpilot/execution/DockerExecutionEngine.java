package com.testpilot.execution;

import com.testpilot.config.AppProperties;
import com.testpilot.generator.SandboxCompilationChecker;
import com.testpilot.generator.TestSuiteEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Component
public class DockerExecutionEngine {

    private static final Logger log = LoggerFactory.getLogger(DockerExecutionEngine.class);

    private final AppProperties appProperties;
    private final SandboxCompilationChecker compilationChecker;

    public DockerExecutionEngine(AppProperties appProperties, SandboxCompilationChecker compilationChecker) {
        this.appProperties = appProperties;
        this.compilationChecker = compilationChecker;
    }

    public ExecutionResult executeTests(
            Path projectSourceDir,
            TestSuiteEntity suite,
            boolean runCoverage,
            boolean runMutation,
            int timeoutSeconds,
            LogConsumer logConsumer
    ) {
        Path stagingDir = null;
        boolean keepWorkspace = false;
        String containerName = "testpilot-exec-" + UUID.randomUUID().toString().substring(0, 8);
        long startTime = System.currentTimeMillis();

        try {
            stagingDir = Files.createTempDirectory("tp-exec-");
            logConsumer.accept("stdout", "Preparing execution environment...");
            copyDirectory(projectSourceDir, stagingDir);

            Path targetTestFile = stagingDir.resolve(suite.getGeneratedFilePath()).normalize();
            if (!targetTestFile.startsWith(stagingDir.normalize())) {
                return ExecutionResult.failure("Invalid generated test path", 0);
            }
            if (targetTestFile.getParent() != null) {
                Files.createDirectories(targetTestFile.getParent());
            }
            Files.writeString(targetTestFile, suite.getSourceCode(), StandardCharsets.UTF_8);

            String dockerVolumePath = stagingDir.toAbsolutePath().toString().replace('\\', '/');
            List<String> dockerArgs = buildDockerCommand(
                    containerName, dockerVolumePath, runCoverage, runMutation
            );

            logConsumer.accept("stdout", "Starting Docker container: " + containerName);
            logConsumer.accept("stdout", "Command: " + String.join(" ", dockerArgs));

            ProcessBuilder pb = new ProcessBuilder(dockerArgs);
            pb.redirectErrorStream(true);

            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            Thread outputThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        output.append(line).append('\n');
                        logConsumer.accept("stdout", line);
                    }
                } catch (IOException ex) {
                    log.warn("Error reading process output: {}", ex.getMessage());
                }
            });
            outputThread.start();

            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            outputThread.join(5000);

            if (!finished) {
                process.destroyForcibly();
                forceRemoveContainer(containerName);
                logConsumer.accept("stderr", "Execution timed out after " + timeoutSeconds + " seconds");
                return ExecutionResult.timeout("Execution timed out after " + timeoutSeconds + " seconds");
            }

            int exitCode = process.exitValue();
            long durationMs = System.currentTimeMillis() - startTime;

            if (exitCode == 0) {
                logConsumer.accept("stdout", "Tests completed successfully");
            } else {
                logConsumer.accept("stderr", "Tests completed with exit code: " + exitCode);
            }

            String surefireReportsDir = stagingDir.resolve("target/surefire-reports").toString();
            Path jacocoXml = runCoverage
                    ? findReport(stagingDir.resolve("target/site/jacoco"), "jacoco.xml") : null;
            Path pitXml = runMutation
                    ? findReport(stagingDir.resolve("target/pit-reports"), "mutations.xml") : null;
            String jacocoReportPath = jacocoXml != null ? jacocoXml.toString() : null;
            String pitReportPath = pitXml != null ? pitXml.toString() : null;

            // Keep the workspace on disk so the job manager can parse test/coverage/mutation
            // reports after this method returns. It is deleted by cleanupWorkspace(...).
            keepWorkspace = true;
            return new ExecutionResult(
                    exitCode == 0,
                    exitCode,
                    durationMs,
                    output.toString(),
                    surefireReportsDir,
                    jacocoReportPath,
                    pitReportPath,
                    stagingDir,
                    null
            );

        } catch (Exception ex) {
            long durationMs = System.currentTimeMillis() - startTime;
            log.error("Execution engine error: {}", ex.getMessage(), ex);
            logConsumer.accept("stderr", "Execution engine error: " + ex.getMessage());
            forceRemoveContainer(containerName);
            return ExecutionResult.failure("Execution engine error: " + ex.getMessage(), durationMs);
        } finally {
            if (!keepWorkspace) {
                deleteQuietly(stagingDir);
            }
        }
    }

    /**
     * Removes a workspace directory that was retained after a successful execution.
     */
    public void cleanupWorkspace(Path workspaceDir) {
        deleteQuietly(workspaceDir);
    }

    private List<String> buildDockerCommand(
            String containerName,
            String dockerVolumePath,
            boolean runCoverage,
            boolean runMutation
    ) {
        List<String> args = new ArrayList<>();
        args.add("docker");
        args.add("run");
        args.add("--rm");
        args.add("--name");
        args.add(containerName);
        args.add("--network=none");
        args.add("--read-only");
        args.add("--cap-drop=ALL");
        args.add("--security-opt=no-new-privileges");
        args.add("--user");
        args.add("10001:10001");
        args.add("--cpus=" + appProperties.getDocker().getCpus());
        args.add("--memory=" + appProperties.getDocker().getMemory());
        args.add("--pids-limit=" + appProperties.getDocker().getPidsLimit());
        args.add("--tmpfs");
        args.add("/tmp:rw,noexec,nosuid,size=128m");
        args.add("--tmpfs");
        args.add("/home/testpilot:rw,size=64m");
        args.add("-v");
        args.add(dockerVolumePath + ":/workspace");
        args.add("-w");
        args.add("/workspace");
        args.add(appProperties.getDocker().getImage());

        args.add("mvn");
        args.add("-B");
        args.add("-o");
        args.add("-Dmaven.repo.local=/opt/m2-repo");
        args.add("-Dmaven.test.failure.ignore=true");
        if (runCoverage) {
            // Bind the JaCoCo agent before the test phase so coverage data is collected.
            args.add("org.jacoco:jacoco-maven-plugin:0.8.12:prepare-agent");
        }
        args.add("test");
        if (runCoverage) {
            args.add("org.jacoco:jacoco-maven-plugin:0.8.12:report");
        }
        if (runMutation) {
            args.add("org.pitest:pitest-maven:1.17.4:mutationCoverage");
        }

        return args;
    }

    private Path findReport(Path root, String fileName) {
        if (root == null || !Files.exists(root)) {
            return null;
        }
        try (Stream<Path> stream = Files.walk(root)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().equals(fileName))
                    .sorted(Comparator.comparingLong(p -> {
                        try {
                            return Files.getLastModifiedTime(p).toMillis();
                        } catch (IOException ex) {
                            return 0L;
                        }
                    }))
                    .reduce((first, second) -> second)
                    .orElse(null);
        } catch (IOException ex) {
            return null;
        }
    }

    private void forceRemoveContainer(String containerName) {
        try {
            new ProcessBuilder("docker", "rm", "-f", containerName).start().waitFor(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
    }

    private void copyDirectory(Path src, Path dst) throws IOException {
        try (Stream<Path> stream = Files.walk(src)) {
            for (Path sourcePath : stream.toList()) {
                Path rel = src.relativize(sourcePath);
                if (rel.toString().startsWith("target")) {
                    continue;
                }
                Path targetPath = dst.resolve(rel);
                if (Files.isDirectory(sourcePath)) {
                    Files.createDirectories(targetPath);
                } else {
                    Files.copy(sourcePath, targetPath, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private void deleteQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    @FunctionalInterface
    public interface LogConsumer {
        void accept(String stream, String message);
    }

    public static class ExecutionResult {
        private final boolean success;
        private final int exitCode;
        private final long durationMs;
        private final String output;
        private final String surefireReportsDir;
        private final String jacocoReportPath;
        private final String pitReportPath;
        private final Path workspaceDir;
        private final String errorMessage;

        private ExecutionResult(
                boolean success, int exitCode, long durationMs, String output,
                String surefireReportsDir, String jacocoReportPath, String pitReportPath,
                Path workspaceDir, String errorMessage
        ) {
            this.success = success;
            this.exitCode = exitCode;
            this.durationMs = durationMs;
            this.output = output;
            this.surefireReportsDir = surefireReportsDir;
            this.jacocoReportPath = jacocoReportPath;
            this.pitReportPath = pitReportPath;
            this.workspaceDir = workspaceDir;
            this.errorMessage = errorMessage;
        }

        public static ExecutionResult timeout(String errorMessage) {
            return new ExecutionResult(false, -1, 0, "", null, null, null, null, errorMessage);
        }

        public static ExecutionResult failure(String errorMessage, long durationMs) {
            return new ExecutionResult(false, -1, durationMs, "", null, null, null, null, errorMessage);
        }

        public boolean isSuccess() { return success; }
        public int getExitCode() { return exitCode; }
        public long getDurationMs() { return durationMs; }
        public String getOutput() { return output; }
        public String getSurefireReportsDir() { return surefireReportsDir; }
        public String getJacocoReportPath() { return jacocoReportPath; }
        public String getPitReportPath() { return pitReportPath; }
        public Path getWorkspaceDir() { return workspaceDir; }
        public String getErrorMessage() { return errorMessage; }
    }
}