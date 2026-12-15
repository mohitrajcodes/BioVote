package com.biovote.results.dto;

public record CandidateResultResponse(
        Long candidateId,
        String candidateName,
        String memberIdentifier,
        String department,
        long voteCount,
        double votePercentage,
        boolean leadingOrWinner
) {
}
