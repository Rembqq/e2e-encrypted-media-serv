package org.example.e2eencryptedmediaserv.server.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EncryptionVerifierRequest(
        @NotBlank
        @Size(max = 256)
        String verifier
) {}
