package com.testpilot.analyzer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "analyzed_methods")
public class AnalyzedMethodEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    private AnalyzedClassEntity analyzedClass;

    @Column(nullable = false, length = 1024)
    private String signature;

    @Column(name = "method_name", nullable = false, length = 255)
    private String methodName;

    @Column(name = "is_constructor", nullable = false)
    private boolean isConstructor;

    @Column(name = "return_type", nullable = false, length = 255)
    private String returnType;

    @Column(name = "parameters_json", nullable = false, columnDefinition = "TEXT")
    private String parametersJson = "[]";

    @Column(name = "modifiers_json", nullable = false, columnDefinition = "TEXT")
    private String modifiersJson = "[]";

    @Column(name = "throws_json", nullable = false, columnDefinition = "TEXT")
    private String throwsJson = "[]";

    @Column(name = "method_calls_json", nullable = false, columnDefinition = "TEXT")
    private String methodCallsJson = "[]";

    @Column(name = "cyclomatic_complexity", nullable = false)
    private int cyclomaticComplexity = 1;

    @Column(name = "branch_count", nullable = false)
    private int branchCount;

    @Column(name = "loop_count", nullable = false)
    private int loopCount;

    @Column(name = "exception_block_count", nullable = false)
    private int exceptionBlockCount;

    @Column(name = "risk_level", nullable = false, length = 16)
    private String riskLevel = "LOW";

    @Column(name = "start_line", nullable = false)
    private int startLine;

    @Column(name = "end_line", nullable = false)
    private int endLine;

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public AnalyzedClassEntity getAnalyzedClass() {
        return analyzedClass;
    }

    public void setAnalyzedClass(AnalyzedClassEntity analyzedClass) {
        this.analyzedClass = analyzedClass;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public String getMethodName() {
        return methodName;
    }

    public void setMethodName(String methodName) {
        this.methodName = methodName;
    }

    public boolean isConstructor() {
        return isConstructor;
    }

    public void setConstructor(boolean constructor) {
        isConstructor = constructor;
    }

    public String getReturnType() {
        return returnType;
    }

    public void setReturnType(String returnType) {
        this.returnType = returnType;
    }

    public String getParametersJson() {
        return parametersJson;
    }

    public void setParametersJson(String parametersJson) {
        this.parametersJson = parametersJson;
    }

    public String getModifiersJson() {
        return modifiersJson;
    }

    public void setModifiersJson(String modifiersJson) {
        this.modifiersJson = modifiersJson;
    }

    public String getThrowsJson() {
        return throwsJson;
    }

    public void setThrowsJson(String throwsJson) {
        this.throwsJson = throwsJson;
    }

    public String getMethodCallsJson() {
        return methodCallsJson;
    }

    public void setMethodCallsJson(String methodCallsJson) {
        this.methodCallsJson = methodCallsJson;
    }

    public int getCyclomaticComplexity() {
        return cyclomaticComplexity;
    }

    public void setCyclomaticComplexity(int cyclomaticComplexity) {
        this.cyclomaticComplexity = cyclomaticComplexity;
    }

    public int getBranchCount() {
        return branchCount;
    }

    public void setBranchCount(int branchCount) {
        this.branchCount = branchCount;
    }

    public int getLoopCount() {
        return loopCount;
    }

    public void setLoopCount(int loopCount) {
        this.loopCount = loopCount;
    }

    public int getExceptionBlockCount() {
        return exceptionBlockCount;
    }

    public void setExceptionBlockCount(int exceptionBlockCount) {
        this.exceptionBlockCount = exceptionBlockCount;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public int getStartLine() {
        return startLine;
    }

    public void setStartLine(int startLine) {
        this.startLine = startLine;
    }

    public int getEndLine() {
        return endLine;
    }

    public void setEndLine(int endLine) {
        this.endLine = endLine;
    }
}
