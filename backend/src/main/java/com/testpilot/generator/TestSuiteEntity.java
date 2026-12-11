package com.testpilot.generator;

import com.testpilot.project.ProjectVersionEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "test_suites")
public class TestSuiteEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private ProjectVersionEntity version;

    @Column(name = "generation_mode", nullable = false, length = 32)
    private String generationMode;

    @Column(name = "target_class_fqcn", nullable = false, length = 512)
    private String targetClassFqcn;

    @Column(name = "test_class_name", nullable = false, length = 255)
    private String testClassName;

    @Column(name = "generated_file_path", nullable = false, length = 512)
    private String generatedFilePath;

    @Column(name = "source_code", nullable = false, columnDefinition = "TEXT")
    private String sourceCode;

    @Column(nullable = false)
    private boolean compiled;

    @Column(name = "compile_error", columnDefinition = "TEXT")
    private String compileError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "suite", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<TestCaseEntity> testCases = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public ProjectVersionEntity getVersion() {
        return version;
    }

    public void setVersion(ProjectVersionEntity version) {
        this.version = version;
    }

    public String getGenerationMode() {
        return generationMode;
    }

    public void setGenerationMode(String generationMode) {
        this.generationMode = generationMode;
    }

    public String getTargetClassFqcn() {
        return targetClassFqcn;
    }

    public void setTargetClassFqcn(String targetClassFqcn) {
        this.targetClassFqcn = targetClassFqcn;
    }

    public String getTestClassName() {
        return testClassName;
    }

    public void setTestClassName(String testClassName) {
        this.testClassName = testClassName;
    }

    public String getGeneratedFilePath() {
        return generatedFilePath;
    }

    public void setGeneratedFilePath(String generatedFilePath) {
        this.generatedFilePath = generatedFilePath;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public boolean isCompiled() {
        return compiled;
    }

    public void setCompiled(boolean compiled) {
        this.compiled = compiled;
    }

    public String getCompileError() {
        return compileError;
    }

    public void setCompileError(String compileError) {
        this.compileError = compileError;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<TestCaseEntity> getTestCases() {
        return testCases;
    }

    public void addTestCase(TestCaseEntity tc) {
        tc.setSuite(this);
        this.testCases.add(tc);
    }
}
