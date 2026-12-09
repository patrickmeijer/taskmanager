package com.patrick.taskmanager.task;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

record TaskRequestDTO(
    @NotBlank(message = "Title is required")
    @Size(max = 100) String title,

    @Size(max = 500) String description,

    @NotNull(message = "Priority is mandatory")
    TaskPriority priority,

    @FutureOrPresent(message = "Planned date must be in the future")
    LocalDate plannedAt,

    @FutureOrPresent(message = "Deadline must be in the future")
    LocalDate deadline,

    Long userId
) {}