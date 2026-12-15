package com.biovote.voting.dto;

import com.biovote.candidate.dto.CandidateResponse;

import java.time.Instant;
import java.util.List;

public record AuthorizeVotingResponse(
        Long electionId,
        String electionTitle,
        String organizationName,
        Long pollingStationId,
        String stationCode,
        String stationName,
        String authorizationToken,
        Instant expiresAt,
        String biometricMessage,
        List<CandidateResponse> candidates
) {
}
