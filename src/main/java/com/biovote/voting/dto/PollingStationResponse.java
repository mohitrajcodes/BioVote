package com.biovote.voting.dto;

import com.biovote.election.entity.ElectionStatus;
import com.biovote.voting.entity.PollingStation;
import com.biovote.voting.entity.PollingStationStatus;

import java.time.Instant;

public record PollingStationResponse(
        Long id,
        Long organizationId,
        String organizationName,
        Long electionId,
        String electionTitle,
        ElectionStatus electionStatus,
        String stationCode,
        String stationName,
        String location,
        Long assignedOfficerId,
        String assignedOfficerName,
        String assignedOfficerMemberId,
        String assignedOfficerEmail,
        boolean officerAssigned,
        PollingStationStatus status,
        long assignedVoterCount,
        long votedCount,
        long pendingVoterCount,
        Instant createdAt
) {
    public static PollingStationResponse from(PollingStation ps) {
        return from(ps, null, 0L, 0L);
    }

    public static PollingStationResponse from(PollingStation ps,
                                              String officerMemberId,
                                              long assignedVoterCount,
                                              long votedCount) {
        var officer = ps.getAssignedOfficer();
        long pending = Math.max(0L, assignedVoterCount - votedCount);
        return new PollingStationResponse(
                ps.getId(),
                ps.getOrganization().getId(),
                ps.getOrganization().getName(),
                ps.getElection().getId(),
                ps.getElection().getTitle(),
                ps.getElection().getStatus(),
                ps.getStationCode(),
                ps.getStationName(),
                ps.getLocation(),
                officer != null ? officer.getId() : null,
                officer != null ? officer.getFullName() : null,
                officerMemberId,
                officer != null ? officer.getEmail() : null,
                officer != null,
                ps.getStatus(),
                assignedVoterCount,
                votedCount,
                pending,
                ps.getCreatedAt()
        );
    }
}
