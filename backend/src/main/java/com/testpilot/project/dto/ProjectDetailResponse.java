package com.testpilot.project.dto;

import java.util.List;

public record ProjectDetailResponse(
        ProjectSummaryResponse project,
        List<ProjectVersionResponse> versions
) {
}
