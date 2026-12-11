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
class Phase2AnalysisIntegrationTest {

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
    void analyzesUploadedProjectAndEnforcesUserIsolation() throws Exception {
        String tokenA = registerAndGetToken("ast-usera-" + UUID.randomUUID() + "@testpilot.ai");
        String tokenB = registerAndGetToken("ast-userb-" + UUID.randomUUID() + "@testpilot.ai");

        byte[] zipBytes = createZip(Map.of(
                "pom.xml", "<project><modelVersion>4.0.0</modelVersion></project>",
                "src/main/java/com/calc/Calculator.java", """
                        package com.calc;
                        public class Calculator {
                            public int divide(int a, int b) {
                                if (b == 0) {
                                    throw new IllegalArgumentException("Divide by zero");
                                }
                                return a / b;
                            }
                        }
                        """
        ));

        MockMultipartFile file = new MockMultipartFile("file", "calc.zip", "application/zip", zipBytes);
        MvcResult uploadRes = mockMvc.perform(multipart("/api/projects")
                        .file(file)
                        .param("name", "AST Calc " + UUID.randomUUID())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode uploadJson = objectMapper.readTree(uploadRes.getResponse().getContentAsString());
        String versionId = uploadJson.path("data").path("versions").get(0).path("id").asText();

        mockMvc.perform(post("/api/analysis/versions/" + versionId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.analysisStatus").value("ANALYZED"))
                .andExpect(jsonPath("$.data.totalClasses").value(1))
                .andExpect(jsonPath("$.data.totalMethods").value(1))
                .andExpect(jsonPath("$.data.classes[0].fqcn").value("com.calc.Calculator"))
                .andExpect(jsonPath("$.data.classes[0].methods[0].cyclomaticComplexity").value(2));

        mockMvc.perform(get("/api/analysis/versions/" + versionId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.classes[0].methods[0].methodName").value("divide"));

        // User B cannot analyze or read User A's version
        mockMvc.perform(post("/api/analysis/versions/" + versionId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    private String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "AST Tester",
                "email", email,
                "password", "StrongPass123!"
        ));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("token").asText();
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
