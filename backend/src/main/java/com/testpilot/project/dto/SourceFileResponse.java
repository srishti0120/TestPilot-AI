package com.testpilot.project.dto;

import java.util.UUID;

public record SourceFileResponse(
        UUID id,
        String relativePath,
        String packageName,
        String sha256Hash,
        int lineCount,
        boolean testFile
) {
}
