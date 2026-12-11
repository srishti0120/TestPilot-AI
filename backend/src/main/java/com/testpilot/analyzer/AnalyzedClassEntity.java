package com.testpilot.analyzer;

import com.testpilot.project.SourceFileEntity;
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
@Table(name = "analyzed_classes")
public class AnalyzedClassEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_file_id", nullable = false)
    private SourceFileEntity sourceFile;

    @Column(nullable = false, length = 512)
    private String fqcn;

    @Column(name = "class_name", nullable = false, length = 255)
    private String className;

    @Column(name = "package_name", length = 255)
    private String packageName;

    @Column(nullable = false, length = 32)
    private String kind;

    @Column(name = "dependencies_json", nullable = false, columnDefinition = "TEXT")
    private String dependenciesJson = "[]";

    @Column(name = "method_count", nullable = false)
    private int methodCount;

    @Column(name = "constructor_count", nullable = false)
    private int constructorCount;

    @Column(name = "total_complexity", nullable = false)
    private int totalComplexity;

    @Column(name = "max_complexity", nullable = false)
    private int maxComplexity;

    @Column(name = "risk_level", nullable = false, length = 16)
    private String riskLevel = "LOW";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "analyzedClass", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("startLine ASC")
    private List<AnalyzedMethodEntity> methods = new ArrayList<>();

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

    public SourceFileEntity getSourceFile() {
        return sourceFile;
    }

    public void setSourceFile(SourceFileEntity sourceFile) {
        this.sourceFile = sourceFile;
    }

    public String getFqcn() {
        return fqcn;
    }

    public void setFqcn(String fqcn) {
        this.fqcn = fqcn;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public String getDependenciesJson() {
        return dependenciesJson;
    }

    public void setDependenciesJson(String dependenciesJson) {
        this.dependenciesJson = dependenciesJson;
    }

    public int getMethodCount() {
        return methodCount;
    }

    public void setMethodCount(int methodCount) {
        this.methodCount = methodCount;
    }

    public int getConstructorCount() {
        return constructorCount;
    }

    public void setConstructorCount(int constructorCount) {
        this.constructorCount = constructorCount;
    }

    public int getTotalComplexity() {
        return totalComplexity;
    }

    public void setTotalComplexity(int totalComplexity) {
        this.totalComplexity = totalComplexity;
    }

    public int getMaxComplexity() {
        return maxComplexity;
    }

    public void setMaxComplexity(int maxComplexity) {
        this.maxComplexity = maxComplexity;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<AnalyzedMethodEntity> getMethods() {
        return methods;
    }

    public void addMethod(AnalyzedMethodEntity method) {
        method.setAnalyzedClass(this);
        this.methods.add(method);
    }
}
