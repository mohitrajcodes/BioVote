package com.biovote.voter.dto;

import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.entity.EnrollmentStatus;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.voter.entity.VerificationStatus;

import java.time.Instant;

public record VoterDetailResponse(
        Long voterId,
        Long userId,
        String fullName,
        String email,
        String phoneNumber,
        String memberIdentifier,
        Long organizationId,
        String organizationName,
        String department,
        String designation,
        AccountStatus accountStatus,
        VerificationStatus verificationStatus,
        String rejectionReason,
        Instant verifiedAt,
        EnrollmentStatus biometricStatus,
        BiometricProviderType biometricProvider,
        String biometricReference,
        Instant registeredAt
) {
}
