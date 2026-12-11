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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mutation_reports")
public class MutationReportEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "execution_id", nullable = false)
    private TestExecutionEntity execution;

    @Column(name = "total_mutations", nullable = false)
    private int totalMutations;

    @Column(name = "killed_mutations", nullable = false)
    private int killedMutations;

    @Column(name = "survived_mutations", nullable = false)
    private int survivedMutations;

    @Column(name = "no_coverage_mutations", nullable = false)
    private int noCoverageMutations;

    @Column(name = "timed_out_mutations", nullable = false)
    private int timedOutMutations;

    @Column(name = "mutation_score", nullable = false)
    private double mutationScore;

    @Column(name = "surviving_mutants_json", nullable = false, columnDefinition = "TEXT")
    private String survivingMutantsJson = "[]";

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

    public TestExecutionEntity getExecution() { return execution; }
    public void setExecution(TestExecutionEntity execution) { this.execution = execution; }

    public int getTotalMutations() { return totalMutations; }
    public void setTotalMutations(int totalMutations) { this.totalMutations = totalMutations; }

    public int getKilledMutations() { return killedMutations; }
    public void setKilledMutations(int killedMutations) { this.killedMutations = killedMutations; }

    public int getSurvivedMutations() { return survivedMutations; }
    public void setSurvivedMutations(int survivedMutations) { this.survivedMutations = survivedMutations; }

    public int getNoCoverageMutations() { return noCoverageMutations; }
    public void setNoCoverageMutations(int noCoverageMutations) { this.noCoverageMutations = noCoverageMutations; }

    public int getTimedOutMutations() { return timedOutMutations; }
    public void setTimedOutMutations(int timedOutMutations) { this.timedOutMutations = timedOutMutations; }

    public double getMutationScore() { return mutationScore; }
    public void setMutationScore(double mutationScore) { this.mutationScore = mutationScore; }

    public String getSurvivingMutantsJson() { return survivingMutantsJson; }
    public void setSurvivingMutantsJson(String survivingMutantsJson) { this.survivingMutantsJson = survivingMutantsJson; }

    public Instant getCreatedAt() { return createdAt; }
}
