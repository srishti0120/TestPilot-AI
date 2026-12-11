package com.testpilot.generator.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateTestSuiteRequest(
        @NotBlank(message = "Test suite source code must not be blank")
        String sourceCode
) {
}
