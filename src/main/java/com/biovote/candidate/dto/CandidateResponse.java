package com.biovote.candidate.dto;

import com.biovote.candidate.entity.Candidate;
import com.biovote.candidate.entity.CandidateStatus;

import java.time.Instant;

public record CandidateResponse(
        Long id,
        Long electionId,
        String name,
        String memberIdentifier,
        String department,
        String manifesto,
        String profileImagePath,
        CandidateStatus status,
        Instant createdAt
) {
    public static CandidateResponse from(Candidate c) {
        return new CandidateResponse(
                c.getId(),
                c.getElection().getId(),
                c.getName(),
                c.getMemberIdentifier(),
                c.getDepartment(),
                c.getManifesto(),
                c.getProfileImagePath(),
                c.getStatus(),
                c.getCreatedAt()
        );
    }
}
