package com.testpilot.project;

import com.testpilot.common.BadRequestException;
import com.testpilot.common.SecurityViolationException;
import com.testpilot.config.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Chain-of-Responsibility validator for uploaded ZIP archives and their entries.
 */
@Component
public class ZipSecurityValidator {

    private static final int BUFFER_MAGIC_BYTES = 4;
    private final AppProperties appProperties;
    private final List<UploadRule> uploadRules;

    public ZipSecurityValidator(AppProperties appProperties) {
        this.appProperties = appProperties;
        this.uploadRules = List.of(
                this::validateNonEmptyFile,
                this::validateExtensionAndSize,
                this::validateZipMagicBytes
        );
    }

    public void validateUpload(MultipartFile file) {
        for (UploadRule rule : uploadRules) {
            rule.check(file);
        }
    }

    public Path resolveSafeEntryPath(Path destinationRoot, String rawEntryName) {
        if (rawEntryName == null || rawEntryName.isBlank()) {
            throw new SecurityViolationException("Archive contains an empty entry name.");
        }
        if (rawEntryName.indexOf('\0') >= 0) {
            throw new SecurityViolationException("Archive entry contains illegal null byte.");
        }
        String normalizedRaw = rawEntryName.replace('\\', '/');
        if (normalizedRaw.startsWith("/") || normalizedRaw.matches("^[A-Za-z]:.*")) {
            throw new SecurityViolationException("Archive entry contains absolute path: " + rawEntryName);
        }

        Path resolved = destinationRoot.resolve(normalizedRaw).normalize();
        if (!resolved.startsWith(destinationRoot.normalize())) {
            throw new SecurityViolationException("ZIP Slip attempt detected for entry: " + rawEntryName);
        }
        return resolved;
    }

    public void validateLimits(int entryCount, long totalUncompressedBytes) {
        if (entryCount > appProperties.getStorage().getMaxZipEntries()) {
            throw new SecurityViolationException(
                    "Archive exceeds maximum allowed entries (" + appProperties.getStorage().getMaxZipEntries() + ")."
            );
        }
        if (totalUncompressedBytes > appProperties.getStorage().getMaxUncompressedBytes()) {
            throw new SecurityViolationException("Archive exceeds maximum uncompressed size limit.");
        }
    }

    private void validateNonEmptyFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded ZIP file is empty.");
        }
    }

    private void validateExtensionAndSize(MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            throw new BadRequestException("Only .zip archives are supported.");
        }
        if (file.getSize() > appProperties.getStorage().getMaxUploadBytes()) {
            throw new BadRequestException("Uploaded archive exceeds maximum upload limit.");
        }
    }

    private void validateZipMagicBytes(MultipartFile file) {
        byte[] header = new byte[BUFFER_MAGIC_BYTES];
        try (InputStream in = file.getInputStream()) {
            int read = in.readNBytes(header, 0, BUFFER_MAGIC_BYTES);
            boolean isZip = read >= 2 && header[0] == 0x50 && header[1] == 0x4B;
            if (!isZip) {
                throw new SecurityViolationException("Uploaded file is not a valid ZIP archive.");
            }
        } catch (IOException ex) {
            throw new BadRequestException("Failed to inspect uploaded archive.");
        }
    }

    @FunctionalInterface
    private interface UploadRule {
        void check(MultipartFile file);
    }
}
