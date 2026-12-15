package com.biovote.biometric;

import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.provider.BiometricEnrollCommand;
import com.biovote.biometric.provider.BiometricVerifyCommand;
import com.biovote.biometric.provider.UsbFingerprintProvider;
import com.biovote.biometric.provider.WebAuthnPasskeyProvider;
import com.biovote.common.exception.BiometricException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BiometricProviderUnitTest {

    private WebAuthnPasskeyProvider webAuthnProvider;
    private UsbFingerprintProvider usbProvider;

    @BeforeEach
    void setUp() {
        webAuthnProvider = new WebAuthnPasskeyProvider();
        usbProvider = new UsbFingerprintProvider();
    }

    @Test
    void webAuthnProviderReportsActiveNonSimulatedAndEnforcesCeremonyFlow() {
        assertThat(webAuthnProvider.isAvailable()).isTrue();
        assertThat(webAuthnProvider.isSimulated()).isFalse();
        assertThat(webAuthnProvider.getProviderType()).isEqualTo(BiometricProviderType.WEBAUTHN_PASSKEY);

        assertThatThrownBy(() -> webAuthnProvider.enroll(new BiometricEnrollCommand(10L, "BCET-CSE-010")))
                .isInstanceOf(BiometricException.class)
                .hasMessageContaining("navigator.credentials.create()");

        assertThatThrownBy(() -> webAuthnProvider.verify(new BiometricVerifyCommand(10L, "cred-1")))
                .isInstanceOf(BiometricException.class)
                .hasMessageContaining("navigator.credentials.get()");
    }

    @Test
    void usbProviderReportsUnavailableAndNeverFallsBackToWebAuthnOrSimulation() {
        assertThat(usbProvider.isAvailable()).isFalse();
        assertThat(usbProvider.isSimulated()).isFalse();

        assertThatThrownBy(() -> usbProvider.enroll(new BiometricEnrollCommand(1L, "ID-1")))
                .isInstanceOf(BiometricException.class)
                .hasMessageContaining("Silent fallback");

        assertThatThrownBy(() -> usbProvider.verify(new BiometricVerifyCommand(1L, "REF")))
                .isInstanceOf(BiometricException.class)
                .hasMessageContaining("not connected or configured");
    }
}
