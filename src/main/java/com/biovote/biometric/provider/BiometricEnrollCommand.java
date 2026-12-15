package com.biovote.biometric.provider;

public record BiometricEnrollCommand(
        Long voterId,
        String memberIdentifier
) {
}
