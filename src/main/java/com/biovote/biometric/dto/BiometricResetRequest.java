package com.biovote.biometric.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BiometricResetRequest(
        @NotBlank(message = "A reason is required to reset biometric enrollment")
        @Size(max = 300)
        String reason
) {
}
