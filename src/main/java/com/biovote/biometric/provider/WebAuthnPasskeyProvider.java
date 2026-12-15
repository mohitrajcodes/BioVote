package com.biovote.biometric.provider;

import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.common.exception.BiometricException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * WebAuthn / FIDO2 passkey biometric provider backing device-level authentication
 * (Apple Touch ID, Face ID, Windows Hello, Android biometrics, and cross-device passkeys).
 * Ceremonies are verified cryptographically through {@code WebAuthnService}; raw fingerprint
 * images or templates are never accessed or stored by BioVote.
 */
@Component
public class WebAuthnPasskeyProvider implements BiometricProvider {

    @Override
    public BiometricProviderType getProviderType() {
        return BiometricProviderType.WEBAUTHN_PASSKEY;
    }

    @Override
    public String getProviderName() {
        return "WebAuthn Passkey Provider (Touch ID / Platform & Cross-Device Biometrics)";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean isSimulated() {
        return false;
    }

    @Override
    public BiometricEnrollResult enroll(BiometricEnrollCommand command) {
        throw new BiometricException(
                "WebAuthn registration must complete through the browser navigator.credentials.create() ceremony.",
                HttpStatus.BAD_REQUEST,
                "WEBAUTHN_CEREMONY_REQUIRED"
        );
    }

    @Override
    public BiometricVerifyResult verify(BiometricVerifyCommand command) {
        throw new BiometricException(
                "WebAuthn verification must complete through the browser navigator.credentials.get() cryptographic assertion.",
                HttpStatus.BAD_REQUEST,
                "WEBAUTHN_CEREMONY_REQUIRED"
        );
    }
}
