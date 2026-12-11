package com.testpilot.generator.dto;

import com.testpilot.generator.GenerationMode;

public record GenerateTestsRequest(
        GenerationMode mode,
        String classFqcn,
        Boolean compileCheck
) {
    public GenerationMode resolvedMode() {
        return mode != null ? mode : GenerationMode.HYBRID;
    }

    public boolean shouldCompileCheck() {
        return compileCheck == null || compileCheck;
    }
}
