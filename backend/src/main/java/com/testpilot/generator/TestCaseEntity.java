package com.testpilot.generator;

import com.testpilot.analyzer.AnalyzedMethodEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "test_cases")
public class TestCaseEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "suite_id", nullable = false)
    private TestSuiteEntity suite;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_method_id")
    private AnalyzedMethodEntity targetMethod;

    @Column(name = "test_name", nullable = false, length = 255)
    private String testName;

    @Column(nullable = false, length = 64)
    private String category;

    @Column(name = "generation_source", nullable = false, length = 32)
    private String generationSource;

    @Column(name = "expectation_type", nullable = false, length = 32)
    private String expectationType;

    @Column(name = "source_snippet", nullable = false, columnDefinition = "TEXT")
    private String sourceSnippet;

    @Column(name = "is_valid", nullable = false)
    private boolean isValid = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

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

    public TestSuiteEntity getSuite() {
        return suite;
    }

    public void setSuite(TestSuiteEntity suite) {
        this.suite = suite;
    }

    public AnalyzedMethodEntity getTargetMethod() {
        return targetMethod;
    }

    public void setTargetMethod(AnalyzedMethodEntity targetMethod) {
        this.targetMethod = targetMethod;
    }

    public String getTestName() {
        return testName;
    }

    public void setTestName(String testName) {
        this.testName = testName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getGenerationSource() {
        return generationSource;
    }

    public void setGenerationSource(String generationSource) {
        this.generationSource = generationSource;
    }

    public String getExpectationType() {
        return expectationType;
    }

    public void setExpectationType(String expectationType) {
        this.expectationType = expectationType;
    }

    public String getSourceSnippet() {
        return sourceSnippet;
    }

    public void setSourceSnippet(String sourceSnippet) {
        this.sourceSnippet = sourceSnippet;
    }

    public boolean isValid() {
        return isValid;
    }

    public void setValid(boolean valid) {
        isValid = valid;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
