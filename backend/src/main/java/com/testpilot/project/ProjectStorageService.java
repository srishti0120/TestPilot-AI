package com.testpilot.project;

import com.testpilot.common.BadRequestException;
import com.testpilot.common.StorageException;
import com.testpilot.config.AppProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class ProjectStorageService {

    private static final int COPY_BUFFER_SIZE = 8192;
    private static final Pattern PACKAGE_PATTERN = Pattern.compile("^\\s*package\\s+([a-zA-Z0-9_.]+)\\s*;", Pattern.MULTILINE);

    private final AppProperties appProperties;
    private final ZipSecurityValidator zipSecurityValidator;

    public ProjectStorageService(AppProperties appProperties, ZipSecurityValidator zipSecurityValidator) {
        this.appProperties = appProperties;
        this.zipSecurityValidator = zipSecurityValidator;
    }

    public ExtractedProjectResult storeAndExtract(UUID projectId, UUID versionId, MultipartFile file) {
        zipSecurityValidator.validateUpload(file);

        Path storageRoot = Paths.get(appProperties.getStorage().getRootDir()).toAbsolutePath().normalize();
        Path versionDir = storageRoot.resolve(projectId.toString()).resolve(versionId.toString()).normalize();
        Path sourceDir = versionDir.resolve("source").normalize();

        byte[] zipBytes;
        try {
            zipBytes = file.getBytes();
        } catch (IOException ex) {
            throw new StorageException("Failed to read uploaded file bytes.", ex);
        }

        try {
            Files.createDirectories(sourceDir);
            String zipChecksum = computeSha256(zipBytes);
            int extractedFiles = extractZipSecurely(zipBytes, sourceDir);
            normalizeWrapperDirectoryIfPresent(sourceDir);

            if (!Files.exists(sourceDir.resolve("pom.xml"))) {
                deleteDirectoryQuietly(versionDir);
                throw new BadRequestException("Invalid Maven project: pom.xml was not found at project root.");
            }

            List<IndexedJavaFile> javaFiles = indexJavaFiles(sourceDir);
            if (javaFiles.isEmpty()) {
                deleteDirectoryQuietly(versionDir);
                throw new BadRequestException("No Java source files (.java) were found in the uploaded project.");
            }

            return new ExtractedProjectResult(
                    sourceDir.toString(),
                    zipChecksum,
                    extractedFiles,
                    javaFiles
            );
        } catch (BadRequestException | com.testpilot.common.SecurityViolationException ex) {
            deleteDirectoryQuietly(versionDir);
            throw ex;
        } catch (IOException ex) {
            deleteDirectoryQuietly(versionDir);
            throw new StorageException("Failed to extract and store project archive: " + ex.getMessage(), ex);
        }
    }

    private int extractZipSecurely(byte[] zipBytes, Path targetRoot) throws IOException {
        int entryCount = 0;
        int fileCount = 0;
        long totalUncompressed = 0L;
        byte[] buffer = new byte[COPY_BUFFER_SIZE];

        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new ByteArrayInputStream(zipBytes)))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryCount++;
                zipSecurityValidator.validateLimits(entryCount, totalUncompressed);

                // Normalize entry name first: Windows ZIPs use backslash and may end with \ for directories
                String normalizedName = entry.getName().replace('\\', '/');
                boolean isDirectory = normalizedName.endsWith("/");
                Path safePath = zipSecurityValidator.resolveSafeEntryPath(targetRoot, entry.getName());
                System.err.println("[ZIP DEBUG] Entry: '" + entry.getName() + "' normalized: '" + normalizedName + "' isDir=" + isDirectory + " safePath=" + safePath);
                try {
                    if (isDirectory) {
                        Files.createDirectories(safePath);
                    } else {
                        if (safePath.getParent() != null) {
                            Files.createDirectories(safePath.getParent());
                        }
                        try (OutputStream out = Files.newOutputStream(safePath)) {
                            int bytesRead;
                            while ((bytesRead = zis.read(buffer)) != -1) {
                                totalUncompressed += bytesRead;
                                zipSecurityValidator.validateLimits(entryCount, totalUncompressed);
                                out.write(buffer, 0, bytesRead);
                            }
                        }
                        fileCount++;
                    }
                } catch (IOException ex) {
                    String msg = "Failed to process entry '" + entry.getName() + "' (isDirectory=" + entry.isDirectory() + ") at path '" + safePath + "': " + ex.getClass().getSimpleName() + ": " + ex.getMessage();
                    throw new IOException(msg, ex);
                }
                zis.closeEntry();
            }
        }
        return fileCount;
    }

    /**
     * Unwraps a single top-level folder (e.g. `calculator-main/pom.xml`) so `pom.xml` lives at `sourceDir/pom.xml`.
     */
    private void normalizeWrapperDirectoryIfPresent(Path sourceDir) throws IOException {
        if (Files.exists(sourceDir.resolve("pom.xml"))) {
            return;
        }

        List<Path> topEntries;
        try (Stream<Path> stream = Files.list(sourceDir)) {
            topEntries = stream
                    .filter(p -> !p.getFileName().toString().equals("__MACOSX"))
                    .toList();
        }

        if (topEntries.size() == 1 && Files.isDirectory(topEntries.get(0))) {
            Path wrapperDir = topEntries.get(0);
            if (Files.exists(wrapperDir.resolve("pom.xml"))) {
                try (Stream<Path> children = Files.list(wrapperDir)) {
                    for (Path child : children.toList()) {
                        Files.move(child, sourceDir.resolve(child.getFileName()));
                    }
                }
                deleteDirectoryQuietly(wrapperDir);
            }
        }
    }

    private List<IndexedJavaFile> indexJavaFiles(Path sourceDir) throws IOException {
        List<IndexedJavaFile> result = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(sourceDir)) {
            List<Path> javaPaths = walk
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .sorted()
                    .toList();

            for (Path javaPath : javaPaths) {
                String relativePath = sourceDir.relativize(javaPath).toString().replace('\\', '/');
                if (relativePath.startsWith("target/")) {
                    continue;
                }
                String content = Files.readString(javaPath, StandardCharsets.UTF_8);
                String packageName = extractPackageName(content);
                int lineCount = (int) content.lines().count();
                String hash = computeSha256(content.getBytes(StandardCharsets.UTF_8));
                boolean isTestFile = relativePath.contains("src/test/java/");
                result.add(new IndexedJavaFile(relativePath, packageName, hash, lineCount, isTestFile));
            }
        }
        return result;
    }

    private String extractPackageName(String content) {
        Matcher matcher = PACKAGE_PATTERN.matcher(content);
        return matcher.find() ? matcher.group(1) : null;
    }

    private String computeSha256(InputStream inputStream) throws IOException {
        try (InputStream in = inputStream) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[COPY_BUFFER_SIZE];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private String computeSha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public void deleteDirectoryQuietly(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(path)) {
            walk.sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
    }

    public record ExtractedProjectResult(
            String storagePath,
            String zipChecksum,
            int totalFileCount,
            List<IndexedJavaFile> javaFiles
    ) {
    }

    public record IndexedJavaFile(
            String relativePath,
            String packageName,
            String sha256Hash,
            int lineCount,
            boolean isTestFile
    ) {
    }
}
