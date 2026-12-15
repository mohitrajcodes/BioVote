package com.biovote.biometric.dto;

import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.entity.EnrollmentStatus;

import java.time.Instant;

public record BiometricStatusResponse(
        EnrollmentStatus enrollmentStatus,
        BiometricProviderType credentialProvider,
        String credentialReference,
        Instant enrolledAt,
        BiometricProviderType activeProvider,
        String activeProviderName,
        boolean simulatedMode,
        boolean hardwareAvailable,
        String notice
) {
}
