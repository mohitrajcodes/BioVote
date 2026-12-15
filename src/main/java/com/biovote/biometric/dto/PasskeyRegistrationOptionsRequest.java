package com.biovote.biometric.dto;

import jakarta.validation.constraints.Size;

public record PasskeyRegistrationOptionsRequest(
        @Size(max = 120, message = "Passkey label must not exceed 120 characters")
        String label,

        String authenticatorAttachment
) {
}
