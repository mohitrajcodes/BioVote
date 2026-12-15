package com.biovote.eligibility.dto;

import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.eligibility.entity.EntitlementStatus;

import java.time.Instant;

public record VoterElectionSummaryResponse(
        Long electionId,
        String title,
        String description,
        ElectionCategory category,
        String organizationName,
        ElectionStatus electionStatus,
        Instant startTime,
        Instant endTime,
        EntitlementStatus entitlementStatus,
        String assignedStationLabel
) {
}
