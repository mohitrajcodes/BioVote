package com.biovote.biometric.provider;

import com.biovote.biometric.entity.BiometricProviderType;

public record BiometricVerifyResult(
        boolean verified,
        BiometricProviderType providerType,
        String message,
        boolean simulated
) {
}
