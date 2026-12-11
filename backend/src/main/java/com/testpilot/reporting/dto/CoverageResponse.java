package com.testpilot.reporting.dto;

import java.util.List;
import java.util.UUID;

public record CoverageResponse(
        UUID executionId,
        int lineCovered,
        int lineTotal,
        int branchCovered,
        int branchTotal,
        int methodCovered,
        int methodTotal,
        int classCovered,
        int classTotal,
        int instructionCovered,
        int instructionTotal,
        List<PackageCoverage> packages,
        List<ClassCoverage> classes
) {
    public record PackageCoverage(
            String name,
            int lineCovered,
            int lineTotal,
            int branchCovered,
            int branchTotal,
            int methodCovered,
            int methodTotal
    ) {
    }

    public record ClassCoverage(
            UUID id,
            String name,
            String packageName,
            int lineCovered,
            int lineTotal,
            int branchCovered,
            int branchTotal,
            int methodCovered,
            int methodTotal,
            int instructionCovered,
            int instructionTotal
    ) {
    }
}
