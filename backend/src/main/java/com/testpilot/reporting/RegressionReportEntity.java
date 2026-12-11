package com.testpilot.reporting;

import com.testpilot.project.ProjectEntity;
import com.testpilot.project.ProjectVersionEntity;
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
@Table(name = "regression_reports")
public class RegressionReportEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private ProjectEntity project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "base_version_id", nullable = false)
    private ProjectVersionEntity baseVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_version_id", nullable = false)
    private ProjectVersionEntity targetVersion;

    @Column(name = "base_execution_id")
    private UUID baseExecutionId;

    @Column(name = "target_execution_id")
    private UUID targetExecutionId;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "modified_files_json", nullable = false, columnDefinition = "TEXT")
    private String modifiedFilesJson = "[]";

    @Column(name = "added_methods_json", nullable = false, columnDefinition = "TEXT")
    private String addedMethodsJson = "[]";

    @Column(name = "deleted_methods_json", nullable = false, columnDefinition = "TEXT")
    private String deletedMethodsJson = "[]";

    @Column(name = "modified_methods_json", nullable = false, columnDefinition = "TEXT")
    private String modifiedMethodsJson = "[]";

    @Column(name = "comparison_summary_json", nullable = false, columnDefinition = "TEXT")
    private String comparisonSummaryJson = "{}";

    @Column(name = "coverage_delta", nullable = false)
    private double coverageDelta;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public ProjectEntity getProject() { return project; }
    public void setProject(ProjectEntity project) { this.project = project; }

    public ProjectVersionEntity getBaseVersion() { return baseVersion; }
    public void setBaseVersion(ProjectVersionEntity baseVersion) { this.baseVersion = baseVersion; }

    public ProjectVersionEntity getTargetVersion() { return targetVersion; }
    public void setTargetVersion(ProjectVersionEntity targetVersion) { this.targetVersion = targetVersion; }

    public UUID getBaseExecutionId() { return baseExecutionId; }
    public void setBaseExecutionId(UUID baseExecutionId) { this.baseExecutionId = baseExecutionId; }

    public UUID getTargetExecutionId() { return targetExecutionId; }
    public void setTargetExecutionId(UUID targetExecutionId) { this.targetExecutionId = targetExecutionId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getModifiedFilesJson() { return modifiedFilesJson; }
    public void setModifiedFilesJson(String modifiedFilesJson) { this.modifiedFilesJson = modifiedFilesJson; }

    public String getAddedMethodsJson() { return addedMethodsJson; }
    public void setAddedMethodsJson(String addedMethodsJson) { this.addedMethodsJson = addedMethodsJson; }

    public String getDeletedMethodsJson() { return deletedMethodsJson; }
    public void setDeletedMethodsJson(String deletedMethodsJson) { this.deletedMethodsJson = deletedMethodsJson; }

    public String getModifiedMethodsJson() { return modifiedMethodsJson; }
    public void setModifiedMethodsJson(String modifiedMethodsJson) { this.modifiedMethodsJson = modifiedMethodsJson; }

    public String getComparisonSummaryJson() { return comparisonSummaryJson; }
    public void setComparisonSummaryJson(String comparisonSummaryJson) { this.comparisonSummaryJson = comparisonSummaryJson; }

    public double getCoverageDelta() { return coverageDelta; }
    public void setCoverageDelta(double coverageDelta) { this.coverageDelta = coverageDelta; }

    public Instant getCreatedAt() { return createdAt; }
}
