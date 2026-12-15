package com.biovote.voting.dto;

import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.entity.EnrollmentStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
import com.biovote.voter.entity.VerificationStatus;

public record BoothCheckResponse(
        Long electionId,
        String electionTitle,
        String organizationName,
        Long pollingStationId,
        String stationCode,
        String stationName,
        String stationLocation,
        String memberIdentifier,
        String voterFullName,
        String department,
        VerificationStatus verificationStatus,
        EnrollmentStatus biometricStatus,
        boolean eligibleForElection,
        EntitlementStatus entitlementStatus,
        boolean canProceedToBiometric,
        String statusMessage,
        BiometricProviderType activeProvider
) {
}
