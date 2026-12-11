package com.testpilot.project;

import com.testpilot.auth.UserEntity;
import com.testpilot.auth.UserRepository;
import com.testpilot.common.BadRequestException;
import com.testpilot.common.ResourceNotFoundException;
import com.testpilot.project.dto.ProjectDetailResponse;
import com.testpilot.project.dto.ProjectSummaryResponse;
import com.testpilot.project.dto.ProjectVersionOption;
import com.testpilot.project.dto.ProjectVersionResponse;
import com.testpilot.project.dto.SourceFileResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectVersionRepository versionRepository;
    private final SourceFileRepository sourceFileRepository;
    private final UserRepository userRepository;
    private final ProjectStorageService storageService;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectVersionRepository versionRepository,
            SourceFileRepository sourceFileRepository,
            UserRepository userRepository,
            ProjectStorageService storageService
    ) {
        this.projectRepository = projectRepository;
        this.versionRepository = versionRepository;
        this.sourceFileRepository = sourceFileRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
    }

    @Transactional
    public ProjectDetailResponse uploadNewProject(UUID userId, String name, String description, MultipartFile file) {
        String trimmedName = name == null ? "" : name.trim();
        if (trimmedName.isBlank() || trimmedName.length() > 150) {
            throw new BadRequestException("Project name must be between 1 and 150 characters.");
        }
        if (projectRepository.existsByUserIdAndNameIgnoreCase(userId, trimmedName)) {
            throw new BadRequestException("A project with this name already exists. Upload a new version instead.");
        }

        UserEntity owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        ProjectEntity project = new ProjectEntity();
        project.setId(UUID.randomUUID());
        project.setUser(owner);
        project.setName(trimmedName);
        project.setDescription(description != null ? description.trim() : null);
        projectRepository.save(project);

        saveVersion(project, 1, file);
        return getProjectDetail(userId, project.getId());
    }

    @Transactional
    public ProjectVersionResponse uploadNewVersion(UUID userId, UUID projectId, MultipartFile file) {
        ProjectEntity project = projectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found."));

        int nextVersion = versionRepository.findTopByProjectIdOrderByVersionNumberDesc(projectId)
                .map(v -> v.getVersionNumber() + 1)
                .orElse(1);

        ProjectVersionEntity saved = saveVersion(project, nextVersion, file);
        return toVersionResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ProjectSummaryResponse> listProjects(UUID userId) {
        return projectRepository.findByUserIdOrderByUpdatedAtDesc(userId)
                .stream()
                .map(this::toSummaryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProjectVersionOption> listAllVersions(UUID userId) {
        List<ProjectVersionOption> options = new java.util.ArrayList<>();
        for (ProjectEntity project : projectRepository.findByUserIdOrderByUpdatedAtDesc(userId)) {
            for (ProjectVersionEntity version : versionRepository
                    .findByProjectIdOrderByVersionNumberDesc(project.getId())) {
                options.add(new ProjectVersionOption(
                        version.getId(),
                        project.getId(),
                        project.getName(),
                        version.getVersionNumber(),
                        version.getOriginalFilename(),
                        version.getAnalysisStatus(),
                        version.getUploadedAt()));
            }
        }
        return options;
    }

    @Transactional(readOnly = true)
    public ProjectDetailResponse getProjectDetail(UUID userId, UUID projectId) {
        ProjectEntity project = projectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found."));

        List<ProjectVersionResponse> versions = versionRepository
                .findByProjectIdOrderByVersionNumberDesc(project.getId())
                .stream()
                .map(this::toVersionResponse)
                .toList();

        return new ProjectDetailResponse(toSummaryResponse(project), versions);
    }

    @Transactional(readOnly = true)
    public List<SourceFileResponse> listVersionFiles(UUID userId, UUID versionId) {
        ProjectVersionEntity version = versionRepository.findByIdAndUserId(versionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project version not found."));

        return sourceFileRepository.findByVersionIdOrderByRelativePathAsc(version.getId())
                .stream()
                .map(sf -> new SourceFileResponse(
                        sf.getId(),
                        sf.getRelativePath(),
                        sf.getPackageName(),
                        sf.getSha256Hash(),
                        sf.getLineCount(),
                        sf.isTestFile()
                ))
                .toList();
    }

    @Transactional
    public void deleteProject(UUID userId, UUID projectId) {
        ProjectEntity project = projectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found."));

        List<ProjectVersionEntity> versions = versionRepository.findByProjectIdOrderByVersionNumberDesc(projectId);
        for (ProjectVersionEntity v : versions) {
            storageService.deleteDirectoryQuietly(Paths.get(v.getStoragePath()).getParent());
        }
        projectRepository.delete(project);
    }

    private ProjectVersionEntity saveVersion(ProjectEntity project, int versionNumber, MultipartFile file) {
        UUID versionId = UUID.randomUUID();
        ProjectStorageService.ExtractedProjectResult extracted =
                storageService.storeAndExtract(project.getId(), versionId, file);

        ProjectVersionEntity version = new ProjectVersionEntity();
        version.setId(versionId);
        version.setProject(project);
        version.setVersionNumber(versionNumber);
        version.setOriginalFilename(file.getOriginalFilename() != null ? file.getOriginalFilename() : "project.zip");
        version.setStoragePath(extracted.storagePath());
        version.setZipChecksum(extracted.zipChecksum());
        version.setSizeBytes(file.getSize());
        version.setFileCount(extracted.totalFileCount());
        version.setJavaFileCount(extracted.javaFiles().size());
        version.setBuildTool("MAVEN");
        version.setAnalysisStatus("UPLOADED");

        ProjectVersionEntity savedVersion = versionRepository.save(version);

        List<SourceFileEntity> sourceFiles = extracted.javaFiles().stream().map(jf -> {
            SourceFileEntity sf = new SourceFileEntity();
            sf.setVersion(savedVersion);
            sf.setRelativePath(jf.relativePath());
            sf.setPackageName(jf.packageName());
            sf.setSha256Hash(jf.sha256Hash());
            sf.setLineCount(jf.lineCount());
            sf.setTestFile(jf.isTestFile());
            return sf;
        }).toList();
        sourceFileRepository.saveAll(sourceFiles);

        return savedVersion;
    }

    private ProjectSummaryResponse toSummaryResponse(ProjectEntity project) {
        List<ProjectVersionEntity> versions = versionRepository.findByProjectIdOrderByVersionNumberDesc(project.getId());
        ProjectVersionEntity latest = versions.isEmpty() ? null : versions.get(0);
        return new ProjectSummaryResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                latest != null ? latest.getVersionNumber() : 0,
                latest != null ? latest.getId() : null,
                latest != null ? latest.getAnalysisStatus() : "NONE",
                versions.size(),
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }

    private ProjectVersionResponse toVersionResponse(ProjectVersionEntity v) {
        return new ProjectVersionResponse(
                v.getId(),
                v.getProject().getId(),
                v.getVersionNumber(),
                v.getOriginalFilename(),
                v.getZipChecksum(),
                v.getSizeBytes(),
                v.getFileCount(),
                v.getJavaFileCount(),
                v.getBuildTool(),
                v.getAnalysisStatus(),
                v.getUploadedAt()
        );
    }
}
