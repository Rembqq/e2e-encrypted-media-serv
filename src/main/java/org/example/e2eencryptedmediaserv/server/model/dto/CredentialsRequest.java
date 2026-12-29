package org.example.e2eencryptedmediaserv.server.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CredentialsRequest(
        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9_.-]{3,32}$",
                message = "Username must contain 3-32 letters, digits, dots, underscores, or hyphens")
        String username,
        @NotBlank
        @Size(max = 128, message = "Password must not exceed 128 characters")
        String password
) {}
