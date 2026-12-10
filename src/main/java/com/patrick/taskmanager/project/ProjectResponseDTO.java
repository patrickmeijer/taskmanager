package com.patrick.taskmanager.project;

import java.time.LocalDate;
import java.time.LocalDateTime;

record ProjectResponseDTO (
        Long id,
        String name,
        String description,
        LocalDate deadline,
        Boolean archived,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
