package com.testpilot.project;

import com.testpilot.common.ApiResponse;
import com.testpilot.project.dto.ProjectDetailResponse;
import com.testpilot.project.dto.ProjectSummaryResponse;
import com.testpilot.project.dto.ProjectVersionOption;
import com.testpilot.project.dto.ProjectVersionResponse;
import com.testpilot.project.dto.SourceFileResponse;
import com.testpilot.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProjectDetailResponse>> uploadProject(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam("name") String name,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam("file") MultipartFile file
    ) {
        ProjectDetailResponse created = projectService.uploadNewProject(user.getId(), name, description, file);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Project uploaded successfully", created));
    }

    @PostMapping(value = "/{projectId}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProjectVersionResponse>> uploadVersion(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID projectId,
            @RequestParam("file") MultipartFile file
    ) {
        ProjectVersionResponse version = projectService.uploadNewVersion(user.getId(), projectId, file);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Project version uploaded successfully", version));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProjectSummaryResponse>>> listProjects(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(ApiResponse.ok(projectService.listProjects(user.getId())));
    }

    @GetMapping("/versions")
    public ResponseEntity<ApiResponse<List<ProjectVersionOption>>> listAllVersions(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(ApiResponse.ok(projectService.listAllVersions(user.getId())));
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<ApiResponse<ProjectDetailResponse>> getProject(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID projectId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(projectService.getProjectDetail(user.getId(), projectId)));
    }

    @GetMapping("/versions/{versionId}/files")
    public ResponseEntity<ApiResponse<List<SourceFileResponse>>> getVersionFiles(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID versionId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(projectService.listVersionFiles(user.getId(), versionId)));
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<ApiResponse<Void>> deleteProject(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID projectId
    ) {
        projectService.deleteProject(user.getId(), projectId);
        return ResponseEntity.ok(ApiResponse.ok("Project deleted", null));
    }
}
