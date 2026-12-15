package com.biovote.election.dto;

import com.biovote.candidate.dto.CandidateResponse;
import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.entity.ResultVisibility;

import java.time.Instant;
import java.util.List;

public record ElectionResponse(
        Long id,
        Long organizationId,
        String organizationName,
        String title,
        String description,
        ElectionCategory category,
        String categoryDisplayName,
        Instant startTime,
        Instant endTime,
        ElectionStatus status,
        ResultVisibility resultVisibility,
        Instant openedAt,
        Instant closedAt,
        Instant resultsPublishedAt,
        long candidateCount,
        long eligibleVoterCount,
        long votesCastCount,
        List<CandidateResponse> candidates
) {
    public static ElectionResponse summary(Election e, long candidateCount, long eligibleCount, long votesCastCount) {
        return new ElectionResponse(
                e.getId(),
                e.getOrganization().getId(),
                e.getOrganization().getName(),
                e.getTitle(),
                e.getDescription(),
                e.getCategory(),
                e.getCategory().getDisplayName(),
                e.getStartTime(),
                e.getEndTime(),
                e.getStatus(),
                e.getResultVisibility(),
                e.getOpenedAt(),
                e.getClosedAt(),
                e.getResultsPublishedAt(),
                candidateCount,
                eligibleCount,
                votesCastCount,
                List.of()
        );
    }

    public static ElectionResponse detail(Election e, List<CandidateResponse> candidates, long eligibleCount, long votesCastCount) {
        return new ElectionResponse(
                e.getId(),
                e.getOrganization().getId(),
                e.getOrganization().getName(),
                e.getTitle(),
                e.getDescription(),
                e.getCategory(),
                e.getCategory().getDisplayName(),
                e.getStartTime(),
                e.getEndTime(),
                e.getStatus(),
                e.getResultVisibility(),
                e.getOpenedAt(),
                e.getClosedAt(),
                e.getResultsPublishedAt(),
                candidates.size(),
                eligibleCount,
                votesCastCount,
                candidates
        );
    }
}
