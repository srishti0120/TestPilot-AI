package com.testpilot.project;

import com.testpilot.common.BadRequestException;
import com.testpilot.common.SecurityViolationException;
import com.testpilot.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ZipSecurityValidatorTest {

    private ZipSecurityValidator validator;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getStorage().setMaxUploadBytes(1024 * 1024);
        props.getStorage().setMaxUncompressedBytes(2 * 1024 * 1024);
        props.getStorage().setMaxZipEntries(50);
        validator = new ZipSecurityValidator(props);
    }

    @Test
    void rejectsZipSlipTraversalEntries() {
        assertThrows(SecurityViolationException.class,
                () -> validator.resolveSafeEntryPath(tempDir, "../../etc/passwd"));
        assertThrows(SecurityViolationException.class,
                () -> validator.resolveSafeEntryPath(tempDir, "src/../../../outside.txt"));
        assertThrows(SecurityViolationException.class,
                () -> validator.resolveSafeEntryPath(tempDir, "/abs/path/file.java"));
        assertThrows(SecurityViolationException.class,
                () -> validator.resolveSafeEntryPath(tempDir, "C:\\Windows\\system32\\cmd.exe"));
        assertThrows(SecurityViolationException.class,
                () -> validator.resolveSafeEntryPath(tempDir, "bad\0name.java"));
    }

    @Test
    void allowsValidNestedEntryPath() {
        Path resolved = validator.resolveSafeEntryPath(tempDir, "src/main/java/com/example/App.java");
        assertTrue(resolved.startsWith(tempDir.normalize()));
    }

    @Test
    void rejectsNonZipMagicBytes() {
        MockMultipartFile fakeZip = new MockMultipartFile(
                "file", "project.zip", "application/zip", "NOT_A_ZIP_CONTENT".getBytes()
        );
        assertThrows(SecurityViolationException.class, () -> validator.validateUpload(fakeZip));
    }

    @Test
    void rejectsNonZipExtensionAndEmptyFile() {
        MockMultipartFile txtFile = new MockMultipartFile(
                "file", "project.txt", "text/plain", new byte[]{0x50, 0x4B, 0x03, 0x04}
        );
        assertThrows(BadRequestException.class, () -> validator.validateUpload(txtFile));

        MockMultipartFile emptyFile = new MockMultipartFile(
                "file", "empty.zip", "application/zip", new byte[0]
        );
        assertThrows(BadRequestException.class, () -> validator.validateUpload(emptyFile));
    }

    @Test
    void rejectsEntryAndSizeLimits() {
        assertThrows(SecurityViolationException.class, () -> validator.validateLimits(51, 100));
        assertThrows(SecurityViolationException.class, () -> validator.validateLimits(5, 3 * 1024 * 1024));
    }
}
