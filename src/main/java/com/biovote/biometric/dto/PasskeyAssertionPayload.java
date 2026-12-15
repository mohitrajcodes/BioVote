package com.biovote.biometric.dto;

import jakarta.validation.constraints.NotBlank;

public record PasskeyAssertionPayload(
        @NotBlank(message = "WebAuthn challenge is required")
        String challenge,

        @NotBlank(message = "Credential ID is required")
        String credentialId,

        @NotBlank(message = "Raw credential ID is required")
        String rawId,

        @NotBlank(message = "clientDataJSON is required")
        String clientDataJSON,

        @NotBlank(message = "authenticatorData is required")
        String authenticatorData,

        @NotBlank(message = "Signature is required")
        String signature,

        String userHandle
) {
}
