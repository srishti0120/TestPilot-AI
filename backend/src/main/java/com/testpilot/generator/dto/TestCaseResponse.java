package com.testpilot.generator.dto;

import java.util.UUID;

public record TestCaseResponse(
        UUID id,
        UUID targetMethodId,
        String testName,
        String category,
        String generationSource,
        String expectationType,
        String sourceSnippet,
        boolean valid
) {
}
