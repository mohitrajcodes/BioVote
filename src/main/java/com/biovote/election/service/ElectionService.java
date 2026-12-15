package com.biovote.election.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.candidate.dto.CandidateResponse;
import com.biovote.candidate.entity.CandidateStatus;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.election.dto.ElectionCreateRequest;
import com.biovote.election.dto.ElectionResponse;
import com.biovote.election.dto.ElectionUpdateRequest;
import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.entity.ResultVisibility;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.entity.Organization;
import com.biovote.organization.entity.OrganizationSettings;
import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.repository.OrganizationSettingsRepository;
import com.biovote.organization.service.OrganizationService;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.repository.PollingStationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class ElectionService {

    private final ElectionRepository electionRepository;
    private final CandidateRepository candidateRepository;
    private final ElectionEligibilityRepository eligibilityRepository;
    private final PollingStationRepository pollingStationRepository;
    private final OrganizationService organizationService;
    private final OrganizationSettingsRepository organizationSettingsRepository;
    private final VoterProfileRepository voterProfileRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;

    public ElectionService(ElectionRepository electionRepository,
                           CandidateRepository candidateRepository,
                           ElectionEligibilityRepository eligibilityRepository,
                           PollingStationRepository pollingStationRepository,
                           OrganizationService organizationService,
                           OrganizationSettingsRepository organizationSettingsRepository,
                           VoterProfileRepository voterProfileRepository,
                           UserRepository userRepository,
                           AuditService auditService,
                           Clock clock) {
        this.electionRepository = electionRepository;
        this.candidateRepository = candidateRepository;
        this.eligibilityRepository = eligibilityRepository;
        this.pollingStationRepository = pollingStationRepository;
        this.organizationService = organizationService;
        this.organizationSettingsRepository = organizationSettingsRepository;
        this.voterProfileRepository = voterProfileRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public ElectionResponse createElection(ElectionCreateRequest request, BioVoteUserPrincipal actor) {
        Long orgId = actor.getRole() == Role.SUPER_ADMIN && request.organizationId() != null
                ? request.organizationId()
                : actor.getOrganizationId();
        if (orgId == null) {
            throw new BusinessRuleException("Organization ID is required", "ORGANIZATION_REQUIRED");
        }

        Organization organization = organizationService.findEntityById(orgId);
        if (organization.getStatus() != OrganizationStatus.ACTIVE) {
            throw new BusinessRuleException("Cannot create an election for a suspended organization", "ORGANIZATION_SUSPENDED");
        }

        if (!request.endTime().isAfter(request.startTime())) {
            throw new BusinessRuleException("Election end time must be after start time", "INVALID_TIME_WINDOW");
        }

        ResultVisibility defaultVis = organizationSettingsRepository.findByOrganizationId(orgId)
                .map(OrganizationSettings::getDefaultResultVisibility)
                .orElse(ResultVisibility.PRIVATE);
        ResultVisibility visibility = request.resultVisibility() != null ? request.resultVisibility() : defaultVis;

        User creator = userRepository.findById(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Creator user not found"));

        Election election = new Election(
                organization,
                request.title().trim(),
                request.description(),
                request.category(),
                request.startTime(),
                request.endTime(),
                ElectionStatus.DRAFT,
                creator
        );
        election.setResultVisibility(visibility);
        Election saved = electionRepository.save(election);

        auditService.record(actor.getUserId(), orgId, actor.getUsername(), "ELECTION_CREATED",
                "ELECTION", String.valueOf(saved.getId()), AuditOutcome.SUCCESS,
                "title=" + saved.getTitle() + ",visibility=" + saved.getResultVisibility());

        return ElectionResponse.summary(saved, 0, 0, 0);
    }

    @Transactional
    public ElectionResponse updateElection(Long electionId, ElectionUpdateRequest request, BioVoteUserPrincipal actor) {
        Election election = findAndVerifyScope(electionId, actor);
        if (!election.getStatus().isEditable()) {
            throw new BusinessRuleException(
                    "Election configuration is immutable once opened or finalized",
                    "ELECTION_IMMUTABLE"
            );
        }

        if (request.title() != null && !request.title().isBlank()) {
            election.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            election.setDescription(request.description());
        }
        if (request.category() != null) {
            election.setCategory(request.category());
        }
        if (request.resultVisibility() != null) {
            election.setResultVisibility(request.resultVisibility());
        }
        Instant newStart = request.startTime() != null ? request.startTime() : election.getStartTime();
        Instant newEnd = request.endTime() != null ? request.endTime() : election.getEndTime();
        if (!newEnd.isAfter(newStart)) {
            throw new BusinessRuleException("Election end time must be after start time", "INVALID_TIME_WINDOW");
        }
        election.setStartTime(newStart);
        election.setEndTime(newEnd);

        Election saved = electionRepository.save(election);
        auditService.record(actor.getUserId(), saved.getOrganization().getId(), actor.getUsername(), "ELECTION_UPDATED",
                "ELECTION", String.valueOf(saved.getId()), AuditOutcome.SUCCESS,
                "status=" + saved.getStatus() + ",visibility=" + saved.getResultVisibility());

        return toDetail(saved);
    }

    @Transactional
    public ElectionResponse scheduleElection(Long electionId, BioVoteUserPrincipal actor) {
        Election election = findAndVerifyScope(electionId, actor);
        if (election.getStatus() != ElectionStatus.DRAFT) {
            throw new BusinessRuleException("Only DRAFT elections can be transitioned to SCHEDULED", "INVALID_LIFECYCLE_TRANSITION");
        }
        validateReadyForPreLaunch(election);

        election.setStatus(ElectionStatus.SCHEDULED);
        Election saved = electionRepository.save(election);

        auditService.record(actor.getUserId(), saved.getOrganization().getId(), actor.getUsername(), "ELECTION_SCHEDULED",
                "ELECTION", String.valueOf(saved.getId()), AuditOutcome.SUCCESS, null);

        return toDetail(saved);
    }

    @Transactional
    public ElectionResponse openElection(Long electionId, BioVoteUserPrincipal actor) {
        Election election = findAndVerifyScope(electionId, actor);
        if (election.getStatus() != ElectionStatus.DRAFT && election.getStatus() != ElectionStatus.SCHEDULED) {
            throw new BusinessRuleException(
                    "Only DRAFT or SCHEDULED elections can be opened. Closed or cancelled elections cannot be reopened.",
                    "INVALID_LIFECYCLE_TRANSITION"
            );
        }

        validateReadyForPreLaunch(election);

        Instant now = clock.instant();
        if (now.isBefore(election.getStartTime())) {
            throw new BusinessRuleException(
                    "Election cannot be opened before its configured start time (" + election.getStartTime() + ")",
                    "ELECTION_BEFORE_START_TIME"
            );
        }
        if (!now.isBefore(election.getEndTime())) {
            throw new BusinessRuleException(
                    "Election end time has already passed. Update end time before opening.",
                    "ELECTION_END_TIME_PASSED"
            );
        }

        election.setStatus(ElectionStatus.OPEN);
        election.setOpenedAt(now);
        Election saved = electionRepository.save(election);

        auditService.record(actor.getUserId(), saved.getOrganization().getId(), actor.getUsername(), "ELECTION_OPENED",
                "ELECTION", String.valueOf(saved.getId()), AuditOutcome.SUCCESS, null);

        return toDetail(saved);
    }

    @Transactional
    public ElectionResponse closeElection(Long electionId, BioVoteUserPrincipal actor) {
        Election election = findAndVerifyScope(electionId, actor);
        if (election.getStatus() != ElectionStatus.OPEN) {
            throw new BusinessRuleException("Only OPEN elections can be closed", "INVALID_LIFECYCLE_TRANSITION");
        }

        election.setStatus(ElectionStatus.CLOSED);
        election.setClosedAt(clock.instant());
        Election saved = electionRepository.save(election);

        auditService.record(actor.getUserId(), saved.getOrganization().getId(), actor.getUsername(), "ELECTION_CLOSED",
                "ELECTION", String.valueOf(saved.getId()), AuditOutcome.SUCCESS, null);

        return toDetail(saved);
    }

    @Transactional
    public ElectionResponse publishResults(Long electionId, BioVoteUserPrincipal actor) {
        Election election = findAndVerifyScope(electionId, actor);
        if (election.getStatus() != ElectionStatus.CLOSED) {
            throw new BusinessRuleException(
                    "Election results can only be published after the election has been closed",
                    "ELECTION_NOT_CLOSED"
            );
        }

        election.setStatus(ElectionStatus.RESULTS_PUBLISHED);
        election.setResultsPublishedAt(clock.instant());
        Election saved = electionRepository.save(election);

        auditService.record(actor.getUserId(), saved.getOrganization().getId(), actor.getUsername(), "ELECTION_RESULTS_PUBLISHED",
                "ELECTION", String.valueOf(saved.getId()), AuditOutcome.SUCCESS,
                "visibility=" + saved.getResultVisibility());

        return toDetail(saved);
    }

    @Transactional
    public ElectionResponse cancelElection(Long electionId, BioVoteUserPrincipal actor) {
        Election election = findAndVerifyScope(electionId, actor);
        if (!election.getStatus().isEditable()) {
            throw new BusinessRuleException(
                    "Only DRAFT or SCHEDULED elections can be cancelled",
                    "INVALID_LIFECYCLE_TRANSITION"
            );
        }

        election.setStatus(ElectionStatus.CANCELLED);
        Election saved = electionRepository.save(election);

        auditService.record(actor.getUserId(), saved.getOrganization().getId(), actor.getUsername(), "ELECTION_CANCELLED",
                "ELECTION", String.valueOf(saved.getId()), AuditOutcome.SUCCESS, null);

        return toDetail(saved);
    }

    @Transactional(readOnly = true)
    public List<ElectionResponse> listElections(Long organizationId, ElectionStatus status, String search) {
        String searchPattern = (search == null || search.isBlank()) ? "" : "%" + search.trim().toLowerCase() + "%";
        return electionRepository.searchElections(organizationId, status, searchPattern).stream()
                .map(this::toSummary)
                .toList();
    }

    /**
     * Strict multi-tenant published election listing:
     * - Anonymous visitors: ONLY PUBLIC published elections
     * - SUPER_ADMIN: all published elections
     * - Org members (ELECTION_ADMIN / POLLING_OFFICER / VOTER): ONLY their own organization's
     *   published elections accessible under the election's ResultVisibility policy.
     */
    @Transactional(readOnly = true)
    public List<ElectionResponse> listPublishedElectionsForActor(BioVoteUserPrincipal actor) {
        if (actor == null) {
            return electionRepository.findPublishedByVisibility(ResultVisibility.PUBLIC).stream()
                    .map(this::toSummary)
                    .toList();
        }
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return electionRepository.searchElections(null, ElectionStatus.RESULTS_PUBLISHED, "").stream()
                    .map(this::toSummary)
                    .toList();
        }
        if (actor.getOrganizationId() == null) {
            return List.of();
        }

        List<Election> orgPublished = electionRepository.findPublishedByOrganizationId(actor.getOrganizationId());
        return orgPublished.stream()
                .filter(e -> canMemberAccessPublishedElection(e, actor))
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public ElectionResponse getElectionDetailForActor(Long electionId, BioVoteUserPrincipal actor) {
        if (actor == null) {
            throw new UnauthorizedOperationException("Authentication required to view election details");
        }
        Election election = findAndVerifyScope(electionId, actor);
        if (actor.getRole() == Role.VOTER && election.getStatus() == ElectionStatus.DRAFT) {
            throw new UnauthorizedOperationException("You do not have permission to access draft elections");
        }
        return toDetail(election);
    }

    @Transactional(readOnly = true)
    public Election findEntity(Long electionId) {
        return electionRepository.findByIdWithOrganization(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found: " + electionId));
    }

    private boolean canMemberAccessPublishedElection(Election e, BioVoteUserPrincipal actor) {
        if (actor.getRole() == Role.ELECTION_ADMIN) {
            return true;
        }
        if (e.getResultVisibility() == ResultVisibility.PUBLIC
                || e.getResultVisibility() == ResultVisibility.ORGANIZATION_MEMBERS) {
            return true;
        }
        // PRIVATE: only eligible voters of that election (and admins handled above)
        if (actor.getRole() == Role.VOTER) {
            return voterProfileRepository.findByUserId(actor.getUserId())
                    .flatMap(vp -> eligibilityRepository.findByElectionIdAndVoterId(e.getId(), vp.getId()))
                    .map(ee -> ee.getEligibilityStatus() == EligibilityStatus.ELIGIBLE)
                    .orElse(false);
        }
        return false;
    }

    private void validateReadyForPreLaunch(Election election) {
        long activeCandidates = candidateRepository.countByElectionIdAndStatus(election.getId(), CandidateStatus.ACTIVE);
        if (activeCandidates < 2) {
            throw new BusinessRuleException(
                    "At least 2 active candidates must be registered before scheduling or opening an election",
                    "INSUFFICIENT_CANDIDATES"
            );
        }

        long eligibleVoters = eligibilityRepository.countByElectionIdAndEligibilityStatus(
                election.getId(), EligibilityStatus.ELIGIBLE);
        if (eligibleVoters < 1) {
            throw new BusinessRuleException(
                    "At least 1 eligible voter must be assigned before scheduling or opening an election",
                    "NO_ELIGIBLE_VOTERS"
            );
        }

        if (pollingStationRepository.existsByElectionIdAndAssignedOfficerIsNull(election.getId())) {
            throw new BusinessRuleException(
                    "All polling stations must have an assigned Polling Officer before the election can be scheduled or opened",
                    "UNASSIGNED_POLLING_STATION_OFFICER"
            );
        }
    }

    private Election findAndVerifyScope(Long electionId, BioVoteUserPrincipal actor) {
        Election election = findEntity(electionId);
        if (actor == null || (actor.getRole() != Role.SUPER_ADMIN
                && (actor.getOrganizationId() == null || !election.getOrganization().getId().equals(actor.getOrganizationId())))) {
            throw new UnauthorizedOperationException("You do not have permission to access this election");
        }
        return election;
    }

    private ElectionResponse toSummary(Election e) {
        long candidateCount = candidateRepository.countByElectionIdAndStatus(e.getId(), CandidateStatus.ACTIVE);
        long eligibleCount = eligibilityRepository.countByElectionIdAndEligibilityStatus(e.getId(), EligibilityStatus.ELIGIBLE);
        long votesCast = eligibilityRepository.countByElectionIdAndEligibilityStatusAndEntitlementStatus(
                e.getId(), EligibilityStatus.ELIGIBLE, EntitlementStatus.CONSUMED);
        return ElectionResponse.summary(e, candidateCount, eligibleCount, votesCast);
    }

    private ElectionResponse toDetail(Election e) {
        List<CandidateResponse> candidates = candidateRepository.findByElectionIdOrderByIdAsc(e.getId()).stream()
                .map(CandidateResponse::from)
                .toList();
        long eligibleCount = eligibilityRepository.countByElectionIdAndEligibilityStatus(e.getId(), EligibilityStatus.ELIGIBLE);
        long votesCast = eligibilityRepository.countByElectionIdAndEligibilityStatusAndEntitlementStatus(
                e.getId(), EligibilityStatus.ELIGIBLE, EntitlementStatus.CONSUMED);
        return ElectionResponse.detail(e, candidates, eligibleCount, votesCast);
    }
}
