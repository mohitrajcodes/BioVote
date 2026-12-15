package com.biovote.voting.dto;

import com.biovote.eligibility.dto.EligibilityRecordResponse;

import java.util.List;

public record StationVoterRollResponse(
        Long stationId,
        String stationCode,
        String stationName,
        String location,
        Long electionId,
        String electionTitle,
        long totalAssigned,
        long votedCount,
        long remainingCount,
        List<EligibilityRecordResponse> voters
) {
}
