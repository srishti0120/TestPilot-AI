package com.testpilot.project;

import com.testpilot.common.BadRequestException;
import com.testpilot.common.SecurityViolationException;
import com.testpilot.config.AppProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ProjectStorageServiceTest {

    @TempDir
    Path workspaceRoot;

    private ProjectStorageService storageService;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getStorage().setRootDir(workspaceRoot.toString());
        storageService = new ProjectStorageService(props, new ZipSecurityValidator(props));
    }

    @Test
    void extractsAndUnwrapsSingleWrapperDirectory() throws IOException {
        byte[] zipBytes = createZip(Map.of(
                "my-calc/pom.xml", "<project></project>",
                "my-calc/src/main/java/com/demo/Calc.java", "package com.demo;\npublic class Calc { public int add(int a, int b) { return a + b; } }\n"
        ));
        MockMultipartFile file = new MockMultipartFile("file", "my-calc.zip", "application/zip", zipBytes);

        ProjectStorageService.ExtractedProjectResult result =
                storageService.storeAndExtract(UUID.randomUUID(), UUID.randomUUID(), file);

        assertTrue(Files.exists(Path.of(result.storagePath(), "pom.xml")));
        assertEquals(1, result.javaFiles().size());
        assertEquals("com.demo", result.javaFiles().get(0).packageName());
        assertFalse(result.javaFiles().get(0).isTestFile());
    }

    @Test
    void extractsWindowsStyleDirectoryEntries() throws IOException {
        // Windows ZIP: backslash separators, directories end with \
        byte[] zipBytes = createZip(Map.of(
                "pom.xml", "<project></project>",
                "src\\main\\java\\", "",  // directory entry with trailing backslash
                "src\\main\\java\\com\\demo\\Calc.java", "package com.demo;\npublic class Calc {}\n"
        ));
        MockMultipartFile file = new MockMultipartFile("file", "windows.zip", "application/zip", zipBytes);

        ProjectStorageService.ExtractedProjectResult result =
                storageService.storeAndExtract(UUID.randomUUID(), UUID.randomUUID(), file);

        assertTrue(Files.exists(Path.of(result.storagePath(), "pom.xml")));
        assertTrue(Files.exists(Path.of(result.storagePath(), "src", "main", "java", "com", "demo", "Calc.java")));
        assertEquals(1, result.javaFiles().size());
        assertEquals("com.demo", result.javaFiles().get(0).packageName());
    }

    @Test
    void extractsMixedStyleEntries() throws IOException {
        // Mix of Unix-style (/) and Windows-style (\) entries
        byte[] zipBytes = createZip(Map.of(
                "pom.xml", "<project></project>",
                "src/main/java/", "",  // Unix-style directory
                "src\\main\\resources\\", "",  // Windows-style directory
                "src/main/java/com/demo/App.java", "package com.demo;\npublic class App {}\n",
                "src\\main\\resources\\config.properties", "key=value\n"
        ));
        MockMultipartFile file = new MockMultipartFile("file", "mixed.zip", "application/zip", zipBytes);

        ProjectStorageService.ExtractedProjectResult result =
                storageService.storeAndExtract(UUID.randomUUID(), UUID.randomUUID(), file);

        assertTrue(Files.exists(Path.of(result.storagePath(), "pom.xml")));
        assertTrue(Files.exists(Path.of(result.storagePath(), "src", "main", "java", "com", "demo", "App.java")));
        assertTrue(Files.exists(Path.of(result.storagePath(), "src", "main", "resources", "config.properties")));
        assertEquals(1, result.javaFiles().size());
    }

    @Test
    void handlesNormalEntriesGracefully() throws IOException {
        // Normal ZIP with no duplicates - service should handle gracefully
        byte[] zipBytes = createZip(Map.of(
                "pom.xml", "<project></project>",
                "src/main/java/App.java", "public class App {}"
        ));
        MockMultipartFile file = new MockMultipartFile("file", "normal.zip", "application/zip", zipBytes);

        ProjectStorageService.ExtractedProjectResult result =
                storageService.storeAndExtract(UUID.randomUUID(), UUID.randomUUID(), file);

        assertTrue(Files.exists(Path.of(result.storagePath(), "pom.xml")));
        assertTrue(Files.exists(Path.of(result.storagePath(), "src", "main", "java", "App.java")));
    }

    @Test
    void rejectsZipSlipWithWindowsPaths() throws IOException {
        // ZIP slip attack using Windows-style paths
        byte[] zipBytes = createZip(Map.of(
                "..\\..\\outside.txt", "pwned",
                "pom.xml", "<project></project>"
        ));
        MockMultipartFile file = new MockMultipartFile("file", "evil.zip", "application/zip", zipBytes);

        assertThrows(SecurityViolationException.class,
                () -> storageService.storeAndExtract(UUID.randomUUID(), UUID.randomUUID(), file));
    }

    @Test
    void rejectsZipSlipWithMixedPaths() throws IOException {
        // ZIP slip using mixed separators
        byte[] zipBytes = createZip(Map.of(
                ".././outside.txt", "pwned",
                "pom.xml", "<project></project>"
        ));
        MockMultipartFile file = new MockMultipartFile("file", "evil.zip", "application/zip", zipBytes);

        assertThrows(SecurityViolationException.class,
                () -> storageService.storeAndExtract(UUID.randomUUID(), UUID.randomUUID(), file));
    }

    @Test
    void rejectsProjectWithoutPomXml() throws IOException {
        byte[] zipBytes = createZip(Map.of(
                "src/main/java/App.java", "public class App {}"
        ));
        MockMultipartFile file = new MockMultipartFile("file", "nopom.zip", "application/zip", zipBytes);

        assertThrows(BadRequestException.class,
                () -> storageService.storeAndExtract(UUID.randomUUID(), UUID.randomUUID(), file));
    }

    private byte[] createZip(Map<String, String> entries) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                zos.putNextEntry(new ZipEntry(entry.getKey()));
                zos.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        }
        return baos.toByteArray();
    }
}
