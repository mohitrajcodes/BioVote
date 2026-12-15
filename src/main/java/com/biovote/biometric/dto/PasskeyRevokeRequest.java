package com.biovote.biometric.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

public record PasskeyRevokeRequest(
        String currentPassword,

        @Valid
        PasskeyAssertionPayload assertion,

        @Size(max = 300, message = "Revocation reason must not exceed 300 characters")
        String reason
) {
}
