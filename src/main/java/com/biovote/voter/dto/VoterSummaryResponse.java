package com.biovote.voter.dto;

import com.biovote.biometric.entity.EnrollmentStatus;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.voter.entity.VerificationStatus;

import java.time.Instant;

public record VoterSummaryResponse(
        Long voterId,
        Long userId,
        String fullName,
        String email,
        String memberIdentifier,
        String organizationName,
        Long organizationId,
        String department,
        String designation,
        AccountStatus accountStatus,
        VerificationStatus verificationStatus,
        EnrollmentStatus biometricStatus,
        Instant registeredAt
) {
}
