package com.testpilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase1IntegrationTest {

    @TempDir
    static Path tempWorkspace;

    @DynamicPropertySource
    static void overrideStorage(DynamicPropertyRegistry registry) {
        registry.add("testpilot.storage.root-dir", () -> tempWorkspace.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullAuthAndProjectUploadWithUserIsolation() throws Exception {
        // 1. Register User A
        String emailA = "usera-" + UUID.randomUUID() + "@testpilot.ai";
        String tokenA = registerAndGetToken("User A", emailA, "StrongPass123!");

        // 2. Register User B
        String emailB = "userb-" + UUID.randomUUID() + "@testpilot.ai";
        String tokenB = registerAndGetToken("User B", emailB, "StrongPass123!");

        // 3. Unauthenticated request blocked
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isUnauthorized());

        // 4. User A uploads a Maven ZIP project
        byte[] zipBytes = createZip(Map.of(
                "pom.xml", "<project><modelVersion>4.0.0</modelVersion></project>",
                "src/main/java/com/demo/App.java", "package com.demo;\npublic class App { public int id() { return 1; } }\n"
        ));
        MockMultipartFile file = new MockMultipartFile("file", "demo.zip", "application/zip", zipBytes);

        MvcResult uploadResult = mockMvc.perform(multipart("/api/projects")
                        .file(file)
                        .param("name", "Demo Calc")
                        .param("description", "Phase 1 test")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.project.name").value("Demo Calc"))
                .andExpect(jsonPath("$.data.versions[0].versionNumber").value(1))
                .andExpect(jsonPath("$.data.versions[0].javaFileCount").value(1))
                .andReturn();

        JsonNode root = objectMapper.readTree(uploadResult.getResponse().getContentAsString());
        String projectId = root.path("data").path("project").path("id").asText();

        // 5. User B cannot see or access User A's project
        mockMvc.perform(get("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // 6. User A can upload v2
        MockMultipartFile v2File = new MockMultipartFile("file", "demo-v2.zip", "application/zip", zipBytes);
        mockMvc.perform(multipart("/api/projects/" + projectId + "/versions")
                        .file(v2File)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.versionNumber").value(2));
    }

    private String registerAndGetToken(String fullName, String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", fullName,
                "email", email,
                "password", password
        ));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("token").asText();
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
