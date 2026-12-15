package com.biovote.biometric.provider;

import com.biovote.biometric.entity.BiometricProviderType;

/**
 * Abstraction for biometric enrollment and verification providers.
 * Implementations may back onto the built-in simulation provider or a future
 * USB fingerprint scanner adapter without altering the voting engine.
 */
public interface BiometricProvider {

    BiometricProviderType getProviderType();

    String getProviderName();

    boolean isAvailable();

    boolean isSimulated();

    BiometricEnrollResult enroll(BiometricEnrollCommand command);

    BiometricVerifyResult verify(BiometricVerifyCommand command);
}
