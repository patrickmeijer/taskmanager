package com.patrick.taskmanager.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record AuthRequestDTO (
    @NotBlank(message = "Username is required")
    @Size(max = 30)
    String username,

    @NotBlank(message = "Password is required")
    @Size(max = 128)
    String password
) {}
