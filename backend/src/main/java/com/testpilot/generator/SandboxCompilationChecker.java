package com.testpilot.generator;

import com.testpilot.config.AppProperties;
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
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Compiles generated JUnit 5 test suites inside an isolated offline Docker container.
 */
@Component
public class SandboxCompilationChecker {

    private static final Logger log = LoggerFactory.getLogger(SandboxCompilationChecker.class);
    private final AppProperties appProperties;

    public SandboxCompilationChecker(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public CompileResult verifyCompilation(Path projectSourceDir, String relativeTestPath, String testSourceCode) {
        Path stagingDir = null;
        String containerName = "testpilot-compile-" + UUID.randomUUID().toString().substring(0, 8);
        try {
            stagingDir = Files.createTempDirectory("tp-compile-");
            copyDirectory(projectSourceDir, stagingDir);

            Path targetTestFile = stagingDir.resolve(relativeTestPath).normalize();
            if (!targetTestFile.startsWith(stagingDir.normalize())) {
                return new CompileResult(false, "Invalid generated test path.");
            }
            if (targetTestFile.getParent() != null) {
                Files.createDirectories(targetTestFile.getParent());
            }
            Files.writeString(targetTestFile, testSourceCode, StandardCharsets.UTF_8);

            String dockerVolumePath = stagingDir.toAbsolutePath().toString().replace('\\', '/');
            ProcessBuilder pb = new ProcessBuilder(
                    "docker", "run", "--rm",
                    "--name", containerName,
                    "--network=none",
                    "--read-only",
                    "--cap-drop=ALL",
                    "--security-opt=no-new-privileges",
                    "--user", "10001:10001",
                    "--cpus=" + appProperties.getDocker().getCpus(),
                    "--memory=" + appProperties.getDocker().getMemory(),
                    "--pids-limit=" + appProperties.getDocker().getPidsLimit(),
                    "--tmpfs", "/tmp:rw,noexec,nosuid,size=128m",
                    "--tmpfs", "/home/testpilot:rw,size=64m",
                    "-v", dockerVolumePath + ":/workspace",
                    "-w", "/workspace",
                    appProperties.getDocker().getImage(),
                    "mvn", "-B", "-o", "-Dmaven.repo.local=/opt/m2-repo", "test-compile"
            );
            pb.redirectErrorStream(true);

            Process process = pb.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append('\n');
                }
            }

            boolean finished = process.waitFor(90, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                forceRemoveContainer(containerName);
                return new CompileResult(false, "Sandbox compilation timed out after 90 seconds.");
            }

            if (process.exitValue() == 0) {
                return new CompileResult(true, null);
            }
            return new CompileResult(false, extractRelevantCompilerError(output.toString()));
        } catch (Exception ex) {
            log.warn("Sandbox compilation check error: {}", ex.getMessage());
            forceRemoveContainer(containerName);
            return new CompileResult(false, "Sandbox compile check error: " + ex.getMessage());
        } finally {
            deleteQuietly(stagingDir);
        }
    }

    private String extractRelevantCompilerError(String fullOutput) {
        List<String> errorLines = fullOutput.lines()
                .filter(l -> l.contains("[ERROR]") || l.contains("error:"))
                .limit(20)
                .toList();
        return errorLines.isEmpty() ? fullOutput : String.join("\n", errorLines);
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

    public record CompileResult(boolean compiled, String errorMessage) {
    }
}
