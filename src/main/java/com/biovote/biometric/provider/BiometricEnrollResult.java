package com.biovote.biometric.provider;

import com.biovote.biometric.entity.BiometricProviderType;

public record BiometricEnrollResult(
        boolean success,
        BiometricProviderType providerType,
        String credentialReference,
        String encodedSecret,
        String message
) {
}
