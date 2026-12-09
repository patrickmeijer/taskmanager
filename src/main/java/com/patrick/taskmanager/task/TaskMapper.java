package com.patrick.taskmanager.task;

import org.springframework.stereotype.Component;

@Component
class TaskMapper {

    public TaskResponseDTO toResponseDTO(Task task) {
        if (task == null) {
            return null;
        }

        Long userId = task.getUser() != null ? task.getUser().getId() : null;

        return new TaskResponseDTO(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getPlannedAt(),
                task.getDeadline(),
                task.getStartTime(),
                task.getEndTime(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                userId
        );
    }

    public Task toEntity(TaskRequestDTO dto) {
        if (dto == null) {
            return null;
        }

        Task task = new Task();
        task.setTitle(dto.title());
        task.setDescription(dto.description());
        task.setPriority(dto.priority());
        task.setPlannedAt(dto.plannedAt());
        task.setDeadline(dto.deadline());
        task.setUser(null);

        return task;
    }
}
