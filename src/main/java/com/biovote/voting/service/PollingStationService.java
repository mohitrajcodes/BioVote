package com.biovote.voting.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.DuplicateResourceException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.entity.MembershipStatus;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voting.dto.PollingStationCreateRequest;
import com.biovote.voting.dto.PollingStationResponse;
import com.biovote.voting.entity.PollingStation;
import com.biovote.voting.entity.PollingStationStatus;
import com.biovote.voting.repository.PollingStationRepository;
import com.biovote.voting.repository.VotingAuthorizationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Service
public class PollingStationService {

    private final PollingStationRepository stationRepository;
    private final ElectionRepository electionRepository;
    private final UserRepository userRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final ElectionEligibilityRepository eligibilityRepository;
    private final VotingAuthorizationRepository authorizationRepository;
    private final AuditService auditService;
    private final Clock clock;

    public PollingStationService(PollingStationRepository stationRepository,
                                 ElectionRepository electionRepository,
                                 UserRepository userRepository,
                                 OrganizationMembershipRepository membershipRepository,
                                 ElectionEligibilityRepository eligibilityRepository,
                                 VotingAuthorizationRepository authorizationRepository,
                                 AuditService auditService,
                                 Clock clock) {
        this.stationRepository = stationRepository;
        this.electionRepository = electionRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.eligibilityRepository = eligibilityRepository;
        this.authorizationRepository = authorizationRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public PollingStationResponse createStation(Long electionId,
                                                PollingStationCreateRequest request,
                                                BioVoteUserPrincipal actor) {
        Election election = electionRepository.findByIdWithOrganization(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found: " + electionId));
        enforceAdminScope(election, actor);

        if (election.getStatus() == ElectionStatus.CLOSED
                || election.getStatus() == ElectionStatus.RESULTS_PUBLISHED
                || election.getStatus() == ElectionStatus.CANCELLED) {
            throw new BusinessRuleException(
                    "Cannot add polling stations to an election with status " + election.getStatus(),
                    "ELECTION_IMMUTABLE"
            );
        }

        String normalizedCode = request.stationCode().trim().toUpperCase();
        if (stationRepository.existsByElectionIdAndStationCodeIgnoreCase(electionId, normalizedCode)) {
            throw new DuplicateResourceException(
                    "Polling station code '" + normalizedCode + "' already exists for this election",
                    "DUPLICATE_POLLING_STATION_CODE"
            );
        }

        User officer = null;
        if (request.assignedOfficerId() != null) {
            officer = validateOfficerForAssignment(request.assignedOfficerId(), election, null);
        }

        User actorEntity = userRepository.findById(actor.getUserId()).orElse(null);
        PollingStation saved = stationRepository.save(new PollingStation(
                election.getOrganization(),
                election,
                normalizedCode,
                request.stationName().trim(),
                request.location() != null ? request.location().trim() : null,
                officer,
                PollingStationStatus.ACTIVE,
                actorEntity
        ));

        auditService.record(
                actor.getUserId(),
                election.getOrganization().getId(),
                actor.getUsername(),
                "POLLING_STATION_CREATED",
                "POLLING_STATION",
                String.valueOf(saved.getId()),
                AuditOutcome.SUCCESS,
                "electionId=" + electionId + ",stationCode=" + saved.getStationCode()
                        + ",officerId=" + (officer != null ? officer.getId() : "UNASSIGNED")
        );

        return toResponse(saved);
    }

    @Transactional
    public PollingStationResponse assignOfficer(Long electionId,
                                                Long stationId,
                                                Long officerId,
                                                BioVoteUserPrincipal actor) {
        PollingStation station = stationRepository.findWithDetailsById(stationId)
                .orElseThrow(() -> new ResourceNotFoundException("Polling station not found: " + stationId));
        if (!station.getElection().getId().equals(electionId)) {
            throw new BusinessRuleException("Polling station does not belong to the specified election", "STATION_ELECTION_MISMATCH");
        }
        enforceAdminScope(station.getElection(), actor);

        if (station.getElection().getStatus() == ElectionStatus.CLOSED
                || station.getElection().getStatus() == ElectionStatus.RESULTS_PUBLISHED
                || station.getElection().getStatus() == ElectionStatus.CANCELLED) {
            throw new BusinessRuleException(
                    "Polling officer assignments cannot be changed after election closure",
                    "ELECTION_IMMUTABLE"
            );
        }

        if (authorizationRepository.existsActiveForStation(stationId, clock.instant())) {
            throw new BusinessRuleException(
                    "Cannot reassign Polling Officer while an active voting authorization is in progress at station "
                            + station.getStationCode(),
                    "ACTIVE_STATION_SESSION"
            );
        }

        User officer = validateOfficerForAssignment(officerId, station.getElection(), stationId);
        station.setAssignedOfficer(officer);
        PollingStation saved = stationRepository.save(station);

        auditService.record(
                actor.getUserId(),
                station.getOrganization().getId(),
                actor.getUsername(),
                "POLLING_STATION_OFFICER_ASSIGNED",
                "POLLING_STATION",
                String.valueOf(saved.getId()),
                AuditOutcome.SUCCESS,
                "electionId=" + electionId + ",stationCode=" + saved.getStationCode()
                        + ",officerId=" + officer.getId()
        );

        return toResponse(saved);
    }

    @Transactional
    public PollingStationResponse updateStatus(Long electionId,
                                               Long stationId,
                                               PollingStationStatus status,
                                               BioVoteUserPrincipal actor) {
        PollingStation station = stationRepository.findWithDetailsById(stationId)
                .orElseThrow(() -> new ResourceNotFoundException("Polling station not found: " + stationId));
        if (!station.getElection().getId().equals(electionId)) {
            throw new BusinessRuleException("Polling station does not belong to the specified election", "STATION_ELECTION_MISMATCH");
        }
        enforceAdminScope(station.getElection(), actor);

        if (status == PollingStationStatus.INACTIVE
                && authorizationRepository.existsActiveForStation(stationId, clock.instant())) {
            throw new BusinessRuleException(
                    "Cannot deactivate polling station while an active ballot authorization is open",
                    "ACTIVE_STATION_SESSION"
            );
        }

        station.setStatus(status);
        PollingStation saved = stationRepository.save(station);

        auditService.record(
                actor.getUserId(),
                station.getOrganization().getId(),
                actor.getUsername(),
                "POLLING_STATION_STATUS_UPDATED",
                "POLLING_STATION",
                String.valueOf(saved.getId()),
                AuditOutcome.SUCCESS,
                "electionId=" + electionId + ",status=" + status
        );

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PollingStationResponse> listForElection(Long electionId, BioVoteUserPrincipal actor) {
        Election election = electionRepository.findByIdWithOrganization(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found: " + electionId));
        enforceAdminScope(election, actor);
        return stationRepository.findByElectionIdWithDetails(electionId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PollingStationResponse> listAllAssignedForOfficer(BioVoteUserPrincipal officer) {
        if (officer == null || officer.getRole() != Role.POLLING_OFFICER || officer.getOrganizationId() == null) {
            return List.of();
        }
        return stationRepository.findAssignedToOfficer(officer.getUserId(), officer.getOrganizationId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PollingStationResponse> listActiveOpenBoothsForOfficer(BioVoteUserPrincipal officer) {
        if (officer == null || officer.getRole() != Role.POLLING_OFFICER || officer.getOrganizationId() == null) {
            return List.of();
        }
        return stationRepository.findActiveBoothStationsForOfficer(
                        officer.getUserId(),
                        officer.getOrganizationId(),
                        PollingStationStatus.ACTIVE,
                        ElectionStatus.OPEN
                ).stream()
                .map(this::toResponse)
                .toList();
    }

    private User validateOfficerForAssignment(Long officerId, Election election, Long excludeStationId) {
        User officer = userRepository.findById(officerId)
                .orElseThrow(() -> new ResourceNotFoundException("Assigned officer user not found"));
        if (officer.getRole() != Role.POLLING_OFFICER || officer.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "Assigned user must be an active POLLING_OFFICER account",
                    "INVALID_POLLING_OFFICER"
            );
        }

        OrganizationMembership officerMembership = membershipRepository.findPrimaryWithDetailsByUserId(officer.getId())
                .orElseThrow(() -> new BusinessRuleException(
                        "Assigned officer does not belong to an organization",
                        "OFFICER_ORG_MISMATCH"
                ));
        if (!officerMembership.getOrganization().getId().equals(election.getOrganization().getId())
                || officerMembership.getMembershipStatus() != MembershipStatus.ACTIVE) {
            throw new UnauthorizedOperationException(
                    "Assigned Polling Officer must actively belong to " + election.getOrganization().getName());
        }

        boolean alreadyAssignedSameElection = excludeStationId == null
                ? stationRepository.existsByElectionIdAndAssignedOfficerId(election.getId(), officer.getId())
                : stationRepository.existsByElectionIdAndAssignedOfficerIdAndIdNot(
                        election.getId(), officer.getId(), excludeStationId);
        if (alreadyAssignedSameElection) {
            throw new DuplicateResourceException(
                    "Polling Officer " + officer.getFullName() + " is already assigned to another polling station in this election",
                    "DUPLICATE_STATION_OFFICER"
            );
        }

        List<PollingStation> otherStations = stationRepository.findOtherActiveStationsForOfficer(
                officer.getId(), election.getId());
        for (PollingStation other : otherStations) {
            Election otherElection = other.getElection();
            boolean overlaps = otherElection.getStartTime().isBefore(election.getEndTime())
                    && otherElection.getEndTime().isAfter(election.getStartTime());
            if (overlaps) {
                throw new DuplicateResourceException(
                        "Polling Officer " + officer.getFullName()
                                + " is already assigned to station " + other.getStationCode()
                                + " in overlapping election '" + otherElection.getTitle() + "'",
                        "OFFICER_OVERLAPPING_ELECTION"
                );
            }
        }

        return officer;
    }

    private PollingStationResponse toResponse(PollingStation ps) {
        String memberId = null;
        if (ps.getAssignedOfficer() != null) {
            memberId = membershipRepository.findPrimaryWithDetailsByUserId(ps.getAssignedOfficer().getId())
                    .map(OrganizationMembership::getMemberIdentifier)
                    .orElse(null);
        }
        long assignedCount = eligibilityRepository.countByPollingStationIdAndEligibilityStatus(
                ps.getId(), EligibilityStatus.ELIGIBLE);
        long votedCount = eligibilityRepository.countByPollingStationIdAndEligibilityStatusAndEntitlementStatus(
                ps.getId(), EligibilityStatus.ELIGIBLE, EntitlementStatus.CONSUMED);
        return PollingStationResponse.from(ps, memberId, assignedCount, votedCount);
    }

    private void enforceAdminScope(Election election, BioVoteUserPrincipal actor) {
        if (actor == null) {
            throw new UnauthorizedOperationException("Authentication required");
        }
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (actor.getRole() == Role.ELECTION_ADMIN
                && actor.getOrganizationId() != null
                && actor.getOrganizationId().equals(election.getOrganization().getId())) {
            return;
        }
        throw new UnauthorizedOperationException("You do not have permission to manage polling stations for this organization");
    }
}
