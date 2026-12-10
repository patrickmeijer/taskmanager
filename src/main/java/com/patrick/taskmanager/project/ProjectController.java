package com.patrick.taskmanager.project;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/projects")
class ProjectController {

    private final ProjectService projectService;

    ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    Page<ProjectResponseDTO> getMyProjects(Pageable pageable) {
        return projectService.getMyProjects(pageable);
    }

    @GetMapping("/{id}")
    ProjectResponseDTO getProject(@PathVariable Long id) {
        return projectService.getProjectById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProjectResponseDTO createProject(@RequestBody @Valid ProjectRequestDTO request) {
        return projectService.create(request);
    }

    @PutMapping("/{id}")
    ProjectResponseDTO updateProject(@PathVariable Long id, @Valid @RequestBody ProjectRequestDTO request) {
        return projectService.update(id, request);
    }

    @PatchMapping("/{id}/archived")
    ProjectResponseDTO setArchived(@PathVariable Long id, @Valid @RequestBody ProjectArchiveRequestDTO request) {
        return projectService.setArchived(id, request.archived());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteProject(@PathVariable Long id) {
        projectService.delete(id);
    }
}
