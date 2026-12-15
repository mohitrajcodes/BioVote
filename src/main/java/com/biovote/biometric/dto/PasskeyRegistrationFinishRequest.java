package com.biovote.biometric.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PasskeyRegistrationFinishRequest(
        @NotBlank(message = "Challenge is required")
        String challenge,

        @Size(max = 120, message = "Passkey label must not exceed 120 characters")
        String label,

        @NotBlank(message = "Credential ID is required")
        String id,

        @NotBlank(message = "Raw credential ID is required")
        String rawId,

        @NotBlank(message = "Credential type is required")
        String type,

        @NotNull(message = "Attestation response is required")
        @Valid
        AttestationResponse response
) {
    public record AttestationResponse(
            @NotBlank(message = "clientDataJSON is required")
            String clientDataJSON,

            @NotBlank(message = "attestationObject is required")
            String attestationObject,

            List<String> transports
    ) {
    }
}
