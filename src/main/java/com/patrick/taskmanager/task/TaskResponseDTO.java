package com.patrick.taskmanager.task;

import java.time.LocalDate;
import java.time.LocalDateTime;

record TaskResponseDTO(
    Long id,
    String title,
    String description,
    TaskStatus status,
    TaskPriority priority,
    LocalDate plannedAt,
    LocalDate deadline,
    LocalDateTime startTime,
    LocalDateTime endTime,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    Long userId
) {}