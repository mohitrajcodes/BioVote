package com.biovote.results.dto;

import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ElectionStatus;

import java.time.Instant;
import java.util.List;

public record ElectionResultsResponse(
        Long electionId,
        String electionTitle,
        String organizationName,
        ElectionCategory category,
        ElectionStatus status,
        Instant closedAt,
        Instant resultsPublishedAt,
        long totalEligibleVoters,
        long totalVotesCast,
        long totalValidBallots,
        double participationPercentage,
        boolean tie,
        List<String> winnerNames,
        List<CandidateResultResponse> candidateResults
) {
}
