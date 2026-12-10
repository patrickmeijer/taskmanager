package com.patrick.taskmanager.project;

import com.patrick.taskmanager.user.User;
import org.springframework.stereotype.Component;

@Component
class ProjectMapper {

    ProjectResponseDTO toResponseDTO(Project project) {
        if (project == null) {
            return null;
        }

        return new ProjectResponseDTO(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getDeadline(),
                project.isArchived(),
                project.getVersion(),
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }

    Project toEntity(ProjectRequestDTO dto, User owner) {
        if (dto == null) {
            return null;
        }

        Project project = new Project(dto.name(), dto.description(), owner);
        project.setDeadline(dto.deadline());
        return project;
    }

    void updateEntity(Project project, ProjectRequestDTO request) {
        project.setName(request.name());
        project.setDescription(request.description());
        project.setDeadline(request.deadline());
    }
}
