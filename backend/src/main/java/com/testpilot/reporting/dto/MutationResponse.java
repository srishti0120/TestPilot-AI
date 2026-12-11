package com.testpilot.reporting.dto;

import java.util.List;
import java.util.UUID;

public record MutationResponse(
        UUID executionId,
        int totalMutations,
        int killedMutations,
        int survivedMutations,
        int noCoverageMutations,
        int timedOutMutations,
        double mutationScore,
        List<Mutant> survivingMutants,
        List<MutatorStat> mutatorStats
) {
    public record Mutant(
            String id,
            String className,
            String method,
            String mutator,
            int line,
            String description,
            String status
    ) {
    }

    public record MutatorStat(String mutator, int total, int killed, int survived) {
    }
}
