package com.testpilot.reporting;

import com.testpilot.execution.TestExecutionEntity;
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
@Table(name = "coverage_reports")
public class CoverageReportEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "execution_id", nullable = false)
    private TestExecutionEntity execution;

    @Column(nullable = false, length = 16)
    private String scope;

    @Column(name = "class_fqcn", nullable = false, length = 512)
    private String classFqcn;

    @Column(name = "line_covered", nullable = false)
    private int lineCovered;

    @Column(name = "line_total", nullable = false)
    private int lineTotal;

    @Column(name = "branch_covered", nullable = false)
    private int branchCovered;

    @Column(name = "branch_total", nullable = false)
    private int branchTotal;

    @Column(name = "method_covered", nullable = false)
    private int methodCovered;

    @Column(name = "method_total", nullable = false)
    private int methodTotal;

    @Column(name = "class_covered", nullable = false)
    private int classCovered;

    @Column(name = "class_total", nullable = false)
    private int classTotal;

    @Column(name = "instruction_covered", nullable = false)
    private int instructionCovered;

    @Column(name = "instruction_total", nullable = false)
    private int instructionTotal;

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public TestExecutionEntity getExecution() { return execution; }
    public void setExecution(TestExecutionEntity execution) { this.execution = execution; }

    public String getScope() { return scope; }
    public void setScope(String scope) { this.scope = scope; }

    public String getClassFqcn() { return classFqcn; }
    public void setClassFqcn(String classFqcn) { this.classFqcn = classFqcn; }

    public int getLineCovered() { return lineCovered; }
    public void setLineCovered(int lineCovered) { this.lineCovered = lineCovered; }

    public int getLineTotal() { return lineTotal; }
    public void setLineTotal(int lineTotal) { this.lineTotal = lineTotal; }

    public int getBranchCovered() { return branchCovered; }
    public void setBranchCovered(int branchCovered) { this.branchCovered = branchCovered; }

    public int getBranchTotal() { return branchTotal; }
    public void setBranchTotal(int branchTotal) { this.branchTotal = branchTotal; }

    public int getMethodCovered() { return methodCovered; }
    public void setMethodCovered(int methodCovered) { this.methodCovered = methodCovered; }

    public int getMethodTotal() { return methodTotal; }
    public void setMethodTotal(int methodTotal) { this.methodTotal = methodTotal; }

    public int getClassCovered() { return classCovered; }
    public void setClassCovered(int classCovered) { this.classCovered = classCovered; }

    public int getClassTotal() { return classTotal; }
    public void setClassTotal(int classTotal) { this.classTotal = classTotal; }

    public int getInstructionCovered() { return instructionCovered; }
    public void setInstructionCovered(int instructionCovered) { this.instructionCovered = instructionCovered; }

    public int getInstructionTotal() { return instructionTotal; }
    public void setInstructionTotal(int instructionTotal) { this.instructionTotal = instructionTotal; }
}
