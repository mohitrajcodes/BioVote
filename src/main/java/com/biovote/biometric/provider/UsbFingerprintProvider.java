package com.biovote.biometric.provider;

import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.common.exception.BiometricException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Adapter skeleton for a future USB fingerprint scanner backed by a local Java agent
 * and vendor SDK. Intentionally unimplemented in this version.
 * Never silently falls back to WebAuthn passkeys or any simulated mode.
 */
@Component
public class UsbFingerprintProvider implements BiometricProvider {

    @Override
    public BiometricProviderType getProviderType() {
        return BiometricProviderType.USB_FINGERPRINT;
    }

    @Override
    public String getProviderName() {
        return "USB Fingerprint Hardware Provider (Local Agent Adapter - Not Configured)";
    }

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public boolean isSimulated() {
        return false;
    }

    @Override
    public BiometricEnrollResult enroll(BiometricEnrollCommand command) {
        throw new BiometricException(
                "USB fingerprint scanner hardware is not connected or configured. "
                        + "Silent fallback to another authentication mode is prohibited.",
                HttpStatus.SERVICE_UNAVAILABLE,
                "USB_BIOMETRIC_UNAVAILABLE"
        );
    }

    @Override
    public BiometricVerifyResult verify(BiometricVerifyCommand command) {
        throw new BiometricException(
                "USB fingerprint scanner hardware is not connected or configured. "
                        + "Silent fallback to another authentication mode is prohibited.",
                HttpStatus.SERVICE_UNAVAILABLE,
                "USB_BIOMETRIC_UNAVAILABLE"
        );
    }
}
