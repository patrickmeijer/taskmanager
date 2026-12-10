package com.patrick.taskmanager.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

record ProjectRequestDTO (
        @NotBlank(message = "Name is required")
        @Size(max = 50) String name,
        @Size(max = 1000) String description,
        LocalDate deadline
) {}

record ProjectArchiveRequestDTO(@NotNull Boolean archived) {}