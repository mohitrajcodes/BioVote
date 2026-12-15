package com.biovote.eligibility.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.DuplicateResourceException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.dto.EligibilityRecordResponse;
import com.biovote.eligibility.dto.StationVoterAssignRequest;
import com.biovote.eligibility.dto.VoterElectionSummaryResponse;
import com.biovote.eligibility.entity.ElectionEligibility;
import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.dto.StationVoterRollResponse;
import com.biovote.voting.entity.PollingStation;
import com.biovote.voting.entity.PollingStationStatus;
import com.biovote.voting.repository.PollingStationRepository;
import com.biovote.voting.repository.VotingAuthorizationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class EligibilityService {

    private final ElectionEligibilityRepository eligibilityRepository;
    private final ElectionRepository electionRepository;
    private final PollingStationRepository pollingStationRepository;
    private final VotingAuthorizationRepository authorizationRepository;
    private final VoterProfileRepository voterProfileRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;

    public EligibilityService(ElectionEligibilityRepository eligibilityRepository,
                              ElectionRepository electionRepository,
                              PollingStationRepository pollingStationRepository,
                              VotingAuthorizationRepository authorizationRepository,
                              VoterProfileRepository voterProfileRepository,
                              OrganizationMembershipRepository membershipRepository,
                              UserRepository userRepository,
                              AuditService auditService,
                              Clock clock) {
        this.eligibilityRepository = eligibilityRepository;
        this.electionRepository = electionRepository;
        this.pollingStationRepository = pollingStationRepository;
        this.authorizationRepository = authorizationRepository;
        this.voterProfileRepository = voterProfileRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public List<EligibilityRecordResponse> assignVoters(Long electionId, List<Long> voterIds, BioVoteUserPrincipal actor) {
        Election election = findElectionAndVerifyAdminScope(electionId, actor);
        if (!election.getStatus().isEditable()) {
            throw new BusinessRuleException(
                    "Voter eligibility cannot be modified after the election has opened",
                    "ELECTION_IMMUTABLE"
            );
        }

        User admin = userRepository.findById(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Administrator account not found"));

        List<EligibilityRecordResponse> added = new ArrayList<>();
        for (Long voterId : voterIds) {
            VoterProfile voter = voterProfileRepository.findById(voterId)
                    .orElseThrow(() -> new ResourceNotFoundException("Voter not found: " + voterId));

            if (voter.getVerificationStatus() != VerificationStatus.VERIFIED
                    || voter.getUser().getAccountStatus() != AccountStatus.ACTIVE) {
                throw new BusinessRuleException(
                        "Only verified and active voters can be assigned election eligibility (voterId=" + voterId + ")",
                        "VOTER_NOT_VERIFIED"
                );
            }

            OrganizationMembership membership = membershipRepository
                    .findPrimaryWithDetailsByUserId(voter.getUser().getId())
                    .orElseThrow(() -> new BusinessRuleException("Voter has no organization membership", "NO_ORG_MEMBERSHIP"));

            if (!membership.getOrganization().getId().equals(election.getOrganization().getId())) {
                throw new BusinessRuleException(
                        "Voter belongs to a different organization than the election",
                        "ORGANIZATION_MISMATCH"
                );
            }

            if (eligibilityRepository.existsByElectionIdAndVoterId(electionId, voterId)) {
                throw new DuplicateResourceException(
                        "Voter " + membership.getMemberIdentifier() + " is already assigned to this election",
                        "DUPLICATE_ELIGIBILITY"
                );
            }

            ElectionEligibility saved = eligibilityRepository.save(new ElectionEligibility(
                    election,
                    voter,
                    EligibilityStatus.ELIGIBLE,
                    EntitlementStatus.AVAILABLE,
                    admin
            ));

            added.add(toRecordResponse(saved, membership));
        }

        auditService.record(actor.getUserId(), election.getOrganization().getId(), actor.getUsername(), "ELIGIBILITY_ASSIGNED",
                "ELECTION", String.valueOf(electionId), AuditOutcome.SUCCESS,
                "assignedCount=" + added.size());

        return added;
    }

    @Transactional
    public void revokeEligibility(Long electionId, Long voterId, BioVoteUserPrincipal actor) {
        Election election = findElectionAndVerifyAdminScope(electionId, actor);
        if (!election.getStatus().isEditable()) {
            throw new BusinessRuleException(
                    "Eligibility cannot be changed after an election has opened",
                    "ELECTION_IMMUTABLE"
            );
        }

        ElectionEligibility eligibility = eligibilityRepository.findByElectionIdAndVoterId(electionId, voterId)
                .orElseThrow(() -> new ResourceNotFoundException("Eligibility assignment not found"));

        if (eligibility.getEntitlementStatus() == EntitlementStatus.CONSUMED) {
            throw new BusinessRuleException(
                    "Cannot revoke eligibility for a voter who has already voted",
                    HttpStatus.CONFLICT,
                    "ALREADY_VOTED"
            );
        }

        eligibilityRepository.delete(eligibility);

        auditService.record(actor.getUserId(), election.getOrganization().getId(), actor.getUsername(), "ELIGIBILITY_REMOVED",
                "ELECTION", String.valueOf(electionId), AuditOutcome.SUCCESS,
                "voterId=" + voterId);
    }

    @Transactional
    public List<EligibilityRecordResponse> assignVotersToStation(Long electionId,
                                                                 StationVoterAssignRequest request,
                                                                 BioVoteUserPrincipal actor) {
        Election election = findElectionAndVerifyAdminScope(electionId, actor);
        if (election.getStatus() == ElectionStatus.CLOSED
                || election.getStatus() == ElectionStatus.RESULTS_PUBLISHED
                || election.getStatus() == ElectionStatus.CANCELLED) {
            throw new BusinessRuleException(
                    "Polling station voter assignments cannot be changed once an election is " + election.getStatus(),
                    "ELECTION_IMMUTABLE"
            );
        }

        PollingStation targetStation = pollingStationRepository.findWithDetailsById(request.pollingStationId())
                .orElseThrow(() -> new ResourceNotFoundException("Polling station not found: " + request.pollingStationId()));
        if (!targetStation.getElection().getId().equals(electionId)) {
            throw new BusinessRuleException(
                    "Target polling station does not belong to the selected election",
                    HttpStatus.BAD_REQUEST,
                    "STATION_ELECTION_MISMATCH"
            );
        }
        if (!targetStation.getOrganization().getId().equals(election.getOrganization().getId())) {
            throw new UnauthorizedOperationException("Target polling station belongs to another organization");
        }
        if (targetStation.getStatus() != PollingStationStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "Cannot assign voters to inactive polling station " + targetStation.getStationCode(),
                    HttpStatus.BAD_REQUEST,
                    "POLLING_STATION_INACTIVE"
            );
        }

        User admin = userRepository.findById(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Administrator account not found"));

        List<Long> sortedVoterIds = request.voterIds().stream().distinct().sorted(Comparator.naturalOrder()).toList();
        if (sortedVoterIds.isEmpty()) {
            throw new BusinessRuleException("Select at least one eligible voter to assign", "NO_VOTERS_SELECTED");
        }

        Instant now = clock.instant();
        List<ElectionEligibility> toSave = new ArrayList<>();
        List<String> reassignedDetails = new ArrayList<>();

        // Validate every voter under lock before saving any changes
        for (Long voterId : sortedVoterIds) {
            ElectionEligibility ee = eligibilityRepository.findForUpdateByElectionIdAndVoterId(electionId, voterId)
                    .orElseThrow(() -> new BusinessRuleException(
                            "Voter (id=" + voterId + ") is not eligible for this election and cannot be assigned to a polling station",
                            HttpStatus.BAD_REQUEST,
                            "VOTER_NOT_ELIGIBLE"
                    ));

            if (ee.getEligibilityStatus() != EligibilityStatus.ELIGIBLE) {
                throw new BusinessRuleException(
                        "Voter (id=" + voterId + ") does not have ELIGIBLE status for this election",
                        HttpStatus.BAD_REQUEST,
                        "VOTER_NOT_ELIGIBLE"
                );
            }

            OrganizationMembership membership = membershipRepository
                    .findPrimaryWithDetailsByUserId(ee.getVoter().getUser().getId())
                    .orElseThrow(() -> new BusinessRuleException("Voter membership missing", "NO_ORG_MEMBERSHIP"));
            if (!membership.getOrganization().getId().equals(election.getOrganization().getId())) {
                throw new UnauthorizedOperationException("Voter belongs to another organization");
            }
            String memberLabel = membership.getMemberIdentifier() + " (" + ee.getVoter().getUser().getFullName() + ")";

            if (ee.getEntitlementStatus() == EntitlementStatus.CONSUMED) {
                throw new DuplicateResourceException(
                        "Voter " + memberLabel + " has already voted and cannot be assigned or reassigned",
                        "ALREADY_VOTED"
                );
            }

            PollingStation existingStation = ee.getPollingStation();
            if (existingStation != null) {
                if (existingStation.getId().equals(targetStation.getId())) {
                    throw new DuplicateResourceException(
                            "Voter " + memberLabel + " is already assigned to polling station " + targetStation.getStationCode(),
                            "ALREADY_ASSIGNED_TO_STATION"
                    );
                }
                if (!request.confirmReassignment()) {
                    throw new DuplicateResourceException(
                            "Voter " + memberLabel + " is already assigned to polling station "
                                    + existingStation.getStationCode() + " (" + existingStation.getStationName()
                                    + "). Explicit reassignment confirmation is required to move to "
                                    + targetStation.getStationCode() + ".",
                            "REASSIGNMENT_CONFIRMATION_REQUIRED"
                    );
                }
                if (election.getStatus() == ElectionStatus.OPEN
                        && authorizationRepository.existsActiveForStation(existingStation.getId(), now)) {
                    throw new BusinessRuleException(
                            "Cannot move voter " + memberLabel + " while polling station "
                                    + existingStation.getStationCode() + " has an active voting session in progress",
                            HttpStatus.CONFLICT,
                            "ACTIVE_STATION_SESSION"
                    );
                }
                reassignedDetails.add(membership.getMemberIdentifier() + ":" + existingStation.getStationCode()
                        + "->" + targetStation.getStationCode());
            }

            ee.setPollingStation(targetStation);
            ee.setStationAssignedAt(now);
            ee.setStationAssignedBy(admin);
            toSave.add(ee);
        }

        List<ElectionEligibility> savedAll = eligibilityRepository.saveAll(toSave);
        List<EligibilityRecordResponse> responses = savedAll.stream()
                .map(ee -> {
                    OrganizationMembership m = membershipRepository
                            .findPrimaryWithDetailsByUserId(ee.getVoter().getUser().getId())
                            .orElse(null);
                    return toRecordResponse(ee, m);
                })
                .toList();

        auditService.record(
                actor.getUserId(),
                election.getOrganization().getId(),
                actor.getUsername(),
                reassignedDetails.isEmpty() ? "VOTER_STATION_ASSIGNED" : "VOTER_STATION_REASSIGNED",
                "POLLING_STATION",
                String.valueOf(targetStation.getId()),
                AuditOutcome.SUCCESS,
                "electionId=" + electionId + ",stationCode=" + targetStation.getStationCode()
                        + ",count=" + responses.size()
                        + (reassignedDetails.isEmpty() ? "" : ",moves=" + String.join(",", reassignedDetails))
        );

        return responses;
    }

    @Transactional
    public void unassignVoterFromStation(Long electionId, Long voterId, BioVoteUserPrincipal actor) {
        Election election = findElectionAndVerifyAdminScope(electionId, actor);
        if (election.getStatus() == ElectionStatus.CLOSED
                || election.getStatus() == ElectionStatus.RESULTS_PUBLISHED
                || election.getStatus() == ElectionStatus.CANCELLED) {
            throw new BusinessRuleException(
                    "Polling station assignments cannot be changed once an election is " + election.getStatus(),
                    "ELECTION_IMMUTABLE"
            );
        }

        ElectionEligibility ee = eligibilityRepository.findForUpdateByElectionIdAndVoterId(electionId, voterId)
                .orElseThrow(() -> new ResourceNotFoundException("Eligibility assignment not found"));

        if (ee.getEntitlementStatus() == EntitlementStatus.CONSUMED) {
            throw new DuplicateResourceException(
                    "Cannot remove station assignment for a voter who has already voted",
                    "ALREADY_VOTED"
            );
        }

        PollingStation currentStation = ee.getPollingStation();
        if (currentStation == null) {
            throw new BusinessRuleException("Voter does not currently have a polling station assignment", "NO_STATION_ASSIGNMENT");
        }

        if (election.getStatus() == ElectionStatus.OPEN
                && authorizationRepository.existsActiveForStation(currentStation.getId(), clock.instant())) {
            throw new BusinessRuleException(
                    "Cannot unassign voter while polling station " + currentStation.getStationCode()
                            + " has an active voting session in progress",
                    HttpStatus.CONFLICT,
                    "ACTIVE_STATION_SESSION"
            );
        }

        String previousCode = currentStation.getStationCode();
        ee.setPollingStation(null);
        ee.setStationAssignedAt(null);
        ee.setStationAssignedBy(null);
        eligibilityRepository.save(ee);

        auditService.record(
                actor.getUserId(),
                election.getOrganization().getId(),
                actor.getUsername(),
                "VOTER_STATION_UNASSIGNED",
                "ELECTION",
                String.valueOf(electionId),
                AuditOutcome.SUCCESS,
                "voterId=" + voterId + ",previousStation=" + previousCode
        );
    }

    @Transactional(readOnly = true)
    public List<EligibilityRecordResponse> listForElection(Long electionId, BioVoteUserPrincipal actor) {
        findElectionAndVerifyAdminScope(electionId, actor);
        return eligibilityRepository.findAllWithVoterByElectionId(electionId).stream()
                .map(ee -> {
                    VoterProfile vp = ee.getVoter();
                    OrganizationMembership m = membershipRepository
                            .findPrimaryWithDetailsByUserId(vp.getUser().getId())
                            .orElse(null);
                    return toRecordResponse(ee, m);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public StationVoterRollResponse getStationVoterRollForOfficer(Long stationId,
                                                                  String search,
                                                                  BioVoteUserPrincipal officer) {
        if (officer == null || officer.getRole() != Role.POLLING_OFFICER || officer.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new UnauthorizedOperationException("Only an active assigned Polling Officer may view a station voter roll");
        }
        PollingStation station = pollingStationRepository.findWithDetailsById(stationId)
                .orElseThrow(() -> new ResourceNotFoundException("Polling station not found: " + stationId));
        if (officer.getOrganizationId() == null
                || !officer.getOrganizationId().equals(station.getOrganization().getId())) {
            throw new UnauthorizedOperationException("Cannot access polling station voter roll from another organization");
        }
        if (station.getAssignedOfficer() == null || !station.getAssignedOfficer().getId().equals(officer.getUserId())) {
            throw new UnauthorizedOperationException("You are not assigned as Polling Officer for station " + station.getStationCode());
        }

        List<EligibilityRecordResponse> allAssigned = eligibilityRepository.findEligibleVotersForStation(stationId).stream()
                .map(ee -> {
                    OrganizationMembership m = membershipRepository
                            .findPrimaryWithDetailsByUserId(ee.getVoter().getUser().getId())
                            .orElse(null);
                    return toRecordResponse(ee, m);
                })
                .toList();

        long totalAssigned = allAssigned.size();
        long votedCount = allAssigned.stream().filter(v -> v.entitlementStatus() == EntitlementStatus.CONSUMED).count();
        long remainingCount = Math.max(0L, totalAssigned - votedCount);

        String q = (search == null || search.isBlank()) ? null : search.trim().toLowerCase();
        List<EligibilityRecordResponse> filtered = q == null ? allAssigned : allAssigned.stream()
                .filter(v -> v.fullName().toLowerCase().contains(q)
                        || v.memberIdentifier().toLowerCase().contains(q)
                        || v.department().toLowerCase().contains(q))
                .toList();

        return new StationVoterRollResponse(
                station.getId(),
                station.getStationCode(),
                station.getStationName(),
                station.getLocation(),
                station.getElection().getId(),
                station.getElection().getTitle(),
                totalAssigned,
                votedCount,
                remainingCount,
                filtered
        );
    }

    @Transactional(readOnly = true)
    public List<VoterElectionSummaryResponse> listEligibleElectionsForUser(Long userId) {
        VoterProfile voter = voterProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found"));

        return eligibilityRepository.findEligibleElectionsForVoter(voter.getId()).stream()
                .map(ee -> {
                    PollingStation ps = ee.getPollingStation();
                    String stationLabel = ps != null ? ps.getStationCode() + " — " + ps.getStationName() : null;
                    return new VoterElectionSummaryResponse(
                            ee.getElection().getId(),
                            ee.getElection().getTitle(),
                            ee.getElection().getDescription(),
                            ee.getElection().getCategory(),
                            ee.getElection().getOrganization().getName(),
                            ee.getElection().getStatus(),
                            ee.getElection().getStartTime(),
                            ee.getElection().getEndTime(),
                            ee.getEntitlementStatus(),
                            stationLabel
                    );
                })
                .toList();
    }

    private EligibilityRecordResponse toRecordResponse(ElectionEligibility ee, OrganizationMembership m) {
        VoterProfile vp = ee.getVoter();
        PollingStation ps = ee.getPollingStation();
        return new EligibilityRecordResponse(
                ee.getId(),
                ee.getElection().getId(),
                vp.getId(),
                vp.getUser().getFullName(),
                m != null ? m.getMemberIdentifier() : "-",
                m != null ? m.getDepartment() : "-",
                ee.getEligibilityStatus(),
                ee.getEntitlementStatus(),
                ee.getAssignedAt(),
                ps != null ? ps.getId() : null,
                ps != null ? ps.getStationCode() : null,
                ps != null ? ps.getStationName() : null,
                ee.getStationAssignedAt()
        );
    }

    private Election findElectionAndVerifyAdminScope(Long electionId, BioVoteUserPrincipal actor) {
        Election election = electionRepository.findByIdWithOrganization(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found: " + electionId));
        if (actor.getRole() != Role.SUPER_ADMIN
                && !election.getOrganization().getId().equals(actor.getOrganizationId())) {
            throw new UnauthorizedOperationException("Cannot manage eligibility for another organization's election");
        }
        return election;
    }
}
