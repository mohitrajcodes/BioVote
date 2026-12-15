package com.biovote.eligibility.dto;

import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;

import java.time.Instant;

public record EligibilityRecordResponse(
        Long eligibilityId,
        Long electionId,
        Long voterId,
        String fullName,
        String memberIdentifier,
        String department,
        EligibilityStatus eligibilityStatus,
        EntitlementStatus entitlementStatus,
        Instant assignedAt,
        Long pollingStationId,
        String pollingStationCode,
        String pollingStationName,
        Instant stationAssignedAt
) {
}
