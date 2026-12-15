package com.biovote.biometric.provider;

public record BiometricVerifyCommand(
        Long voterId,
        String credentialReference
) {
}
