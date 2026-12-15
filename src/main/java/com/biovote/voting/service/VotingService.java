package com.biovote.voting.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.biometric.dto.PasskeyAuthenticationOptionsResponse;
import com.biovote.biometric.entity.BiometricCredential;
import com.biovote.biometric.entity.EnrollmentStatus;
import com.biovote.biometric.entity.WebAuthnCredential;
import com.biovote.biometric.entity.WebAuthnCredentialStatus;
import com.biovote.biometric.provider.BiometricProvider;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.repository.WebAuthnCredentialRepository;
import com.biovote.biometric.service.BiometricService;
import com.biovote.biometric.service.WebAuthnService;
import com.biovote.candidate.dto.CandidateResponse;
import com.biovote.candidate.entity.Candidate;
import com.biovote.candidate.entity.CandidateStatus;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.DuplicateResourceException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.common.util.TokenHashUtil;
import com.biovote.config.BioVoteProperties;
import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.entity.ElectionEligibility;
import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.organization.entity.MembershipStatus;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.dto.AuthorizeVotingRequest;
import com.biovote.voting.dto.AuthorizeVotingResponse;
import com.biovote.voting.dto.BallotReceiptResponse;
import com.biovote.voting.dto.BoothCheckRequest;
import com.biovote.voting.dto.BoothCheckResponse;
import com.biovote.voting.dto.RevokeAuthorizationRequest;
import com.biovote.voting.dto.SubmitBallotRequest;
import com.biovote.voting.entity.AuthorizationStatus;
import com.biovote.voting.entity.Ballot;
import com.biovote.voting.entity.BallotStatus;
import com.biovote.voting.entity.PollingStation;
import com.biovote.voting.entity.PollingStationStatus;
import com.biovote.voting.entity.VotingAuthorization;
import com.biovote.voting.repository.BallotRepository;
import com.biovote.voting.repository.PollingStationRepository;
import com.biovote.voting.repository.VotingAuthorizationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class VotingService {

    private final ElectionRepository electionRepository;
    private final PollingStationRepository stationRepository;
    private final CandidateRepository candidateRepository;
    private final VoterProfileRepository voterProfileRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final ElectionEligibilityRepository eligibilityRepository;
    private final BiometricCredentialRepository biometricCredentialRepository;
    private final WebAuthnCredentialRepository webAuthnCredentialRepository;
    private final BiometricService biometricService;
    private final WebAuthnService webAuthnService;
    private final VotingAuthorizationRepository authorizationRepository;
    private final BallotRepository ballotRepository;
    private final AuditService auditService;
    private final BioVoteProperties properties;
    private final Clock clock;

    public VotingService(ElectionRepository electionRepository,
                         PollingStationRepository stationRepository,
                         CandidateRepository candidateRepository,
                         VoterProfileRepository voterProfileRepository,
                         OrganizationMembershipRepository membershipRepository,
                         ElectionEligibilityRepository eligibilityRepository,
                         BiometricCredentialRepository biometricCredentialRepository,
                         WebAuthnCredentialRepository webAuthnCredentialRepository,
                         BiometricService biometricService,
                         WebAuthnService webAuthnService,
                         VotingAuthorizationRepository authorizationRepository,
                         BallotRepository ballotRepository,
                         AuditService auditService,
                         BioVoteProperties properties,
                         Clock clock) {
        this.electionRepository = electionRepository;
        this.stationRepository = stationRepository;
        this.candidateRepository = candidateRepository;
        this.voterProfileRepository = voterProfileRepository;
        this.membershipRepository = membershipRepository;
        this.eligibilityRepository = eligibilityRepository;
        this.biometricCredentialRepository = biometricCredentialRepository;
        this.webAuthnCredentialRepository = webAuthnCredentialRepository;
        this.biometricService = biometricService;
        this.webAuthnService = webAuthnService;
        this.authorizationRepository = authorizationRepository;
        this.ballotRepository = ballotRepository;
        this.auditService = auditService;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BoothCheckResponse checkBoothEligibility(BoothCheckRequest request, BioVoteUserPrincipal actor) {
        Election election = electionRepository.findByIdWithOrganization(request.electionId())
                .orElseThrow(() -> new ResourceNotFoundException("Election not found: " + request.electionId()));

        PollingStation station = validateOfficerAndStation(request.pollingStationId(), election, actor);
        validateElectionOpen(election);

        OrganizationMembership membership = membershipRepository
                .findWithDetailsByOrgAndMemberIdentifier(election.getOrganization().getId(), request.memberIdentifier().trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No voter found with ID '" + request.memberIdentifier().trim() + "' in " + election.getOrganization().getName()));

        VoterProfile voter = voterProfileRepository.findByUserId(membership.getUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found for this member"));

        long activePasskeys = webAuthnCredentialRepository.countByVoterIdAndStatus(
                voter.getId(), WebAuthnCredentialStatus.ACTIVE);
        BiometricCredential summaryCred = biometricCredentialRepository.findByVoterId(voter.getId()).orElse(null);
        EnrollmentStatus biometricStatus = activePasskeys > 0
                ? EnrollmentStatus.ENROLLED
                : (summaryCred != null ? summaryCred.getEnrollmentStatus() : EnrollmentStatus.NOT_ENROLLED);

        ElectionEligibility eligibility = eligibilityRepository.findByElectionIdAndVoterId(election.getId(), voter.getId())
                .orElse(null);
        boolean eligible = eligibility != null && eligibility.getEligibilityStatus() == EligibilityStatus.ELIGIBLE;
        EntitlementStatus entitlement = eligibility != null ? eligibility.getEntitlementStatus() : null;

        BiometricProvider activeProvider = biometricService.getActiveProvider();

        boolean canProceed = true;
        String message = "Voter is verified, eligible at polling station " + station.getStationCode()
                + ", and ready for Touch ID / Passkey authentication.";

        if (membership.getUser().getAccountStatus() != AccountStatus.ACTIVE
                || voter.getVerificationStatus() != VerificationStatus.VERIFIED) {
            canProceed = false;
            message = "Voter account status is " + voter.getVerificationStatus() + ". Only verified active voters may vote.";
        } else if (membership.getMembershipStatus() != MembershipStatus.ACTIVE) {
            canProceed = false;
            message = "Organization membership is not active.";
        } else if (!eligible) {
            canProceed = false;
            message = "Voter is not assigned as eligible for this election.";
        } else if (eligibility.getPollingStation() == null) {
            canProceed = false;
            message = "Voter is not assigned to any polling station for this election.";
        } else if (!eligibility.getPollingStation().getId().equals(station.getId())) {
            canProceed = false;
            message = "Voter is assigned to polling station " + eligibility.getPollingStation().getStationCode()
                    + " (" + eligibility.getPollingStation().getStationName() + ") and cannot vote at station "
                    + station.getStationCode() + ".";
        } else if (entitlement == EntitlementStatus.CONSUMED) {
            canProceed = false;
            message = "Voting entitlement already consumed for this election. Duplicate voting is not permitted.";
        } else if (biometricStatus != EnrollmentStatus.ENROLLED || activePasskeys == 0) {
            canProceed = false;
            message = "Voter has not registered an active WebAuthn Passkey (Touch ID / Device Biometric).";
        } else if (!activeProvider.isAvailable()) {
            canProceed = false;
            message = activeProvider.getProviderName() + " is not available.";
        }

        return new BoothCheckResponse(
                election.getId(),
                election.getTitle(),
                election.getOrganization().getName(),
                station.getId(),
                station.getStationCode(),
                station.getStationName(),
                station.getLocation(),
                membership.getMemberIdentifier(),
                membership.getUser().getFullName(),
                membership.getDepartment(),
                voter.getVerificationStatus(),
                biometricStatus,
                eligible,
                entitlement,
                canProceed,
                message,
                activeProvider.getProviderType()
        );
    }

    /**
     * Generates a fresh short-lived WebAuthn challenge for a verified voter at an authorized station.
     */
    @Transactional
    public PasskeyAuthenticationOptionsResponse initiateBoothBiometricChallenge(BoothCheckRequest request,
                                                                              BioVoteUserPrincipal actor,
                                                                              String sessionId) {
        String memberId = request.memberIdentifier().trim();
        Election election = electionRepository.findByIdWithOrganization(request.electionId())
                .orElseThrow(() -> new ResourceNotFoundException("Election not found: " + request.electionId()));

        PollingStation station = validateOfficerAndStation(request.pollingStationId(), election, actor);
        validateElectionOpen(election);

        VoterReadyContext context = validateVoterReadyForBooth(election, station, memberId, actor, false);
        Instant now = clock.instant();
        authorizationRepository.expireStaleForStation(station.getId(), now);
        if (authorizationRepository.existsActiveForStation(station.getId(), now)) {
            throw new BusinessRuleException(
                    "An active ballot authorization is currently open at polling station " + station.getStationCode()
                            + ". Complete or cancel that session before authorizing another voter.",
                    HttpStatus.CONFLICT,
                    "STATION_SESSION_BUSY"
            );
        }

        return webAuthnService.startVotingVerificationChallenge(context.voter(), election, station, actor, sessionId);
    }

    /**
     * Performs all voter, station, officer, eligibility, entitlement, and WebAuthn cryptographic assertion
     * checks under a pessimistic row lock on election_eligibility, then issues an unlinked single-use
     * authorization bound to the authorized polling station and officer booth session.
     */
    @Transactional
    public AuthorizeVotingResponse authorizeVoting(AuthorizeVotingRequest request,
                                                   BioVoteUserPrincipal actor,
                                                   String sessionId) {
        String memberId = request.memberIdentifier().trim();
        Election election = electionRepository.findByIdWithOrganization(request.electionId())
                .orElseThrow(() -> new ResourceNotFoundException("Election not found: " + request.electionId()));

        PollingStation station = validateOfficerAndStation(request.pollingStationId(), election, actor);
        validateElectionOpen(election);

        VoterReadyContext context = validateVoterReadyForBooth(election, station, memberId, actor, true);
        VoterProfile voter = context.voter();
        ElectionEligibility eligibility = context.eligibility();

        Instant now = clock.instant();
        authorizationRepository.expireStaleForStation(station.getId(), now);
        if (authorizationRepository.existsActiveForStation(station.getId(), now)) {
            throw new BusinessRuleException(
                    "An active ballot authorization is currently open at polling station " + station.getStationCode()
                            + ". Complete or cancel that session before authorizing another voter.",
                    HttpStatus.CONFLICT,
                    "STATION_SESSION_BUSY"
            );
        }

        // Cryptographically verify the voter's WebAuthn passkey assertion before consuming entitlement
        WebAuthnCredential verifiedCredential = webAuthnService.verifyVotingAssertion(
                voter,
                election,
                station,
                request.assertion(),
                actor,
                sessionId
        );

        // Consume voter's entitlement atomically under lock, and issue an unlinked station+session-bound authorization
        eligibility.setEntitlementStatus(EntitlementStatus.CONSUMED);
        eligibilityRepository.save(eligibility);

        Instant expiresAt = now.plusSeconds(Math.max(30, properties.getVoting().getAuthorizationTtlSeconds()));
        String rawToken = TokenHashUtil.generateSecureToken();
        String tokenHash = TokenHashUtil.sha256Hex(rawToken);
        String sessionBindingHash = computeSessionBindingHash(sessionId, actor.getUserId(), station.getId());

        VotingAuthorization authorization = new VotingAuthorization(
                election,
                station,
                tokenHash,
                sessionBindingHash,
                now,
                expiresAt
        );
        authorizationRepository.save(authorization);

        List<CandidateResponse> candidates = candidateRepository
                .findByElectionIdAndStatusOrderByIdAsc(election.getId(), CandidateStatus.ACTIVE)
                .stream()
                .map(CandidateResponse::from)
                .toList();

        auditService.record(
                actor.getUserId(),
                election.getOrganization().getId(),
                actor.getUsername(),
                "VOTING_AUTHORIZED",
                "ELECTION",
                String.valueOf(election.getId()),
                AuditOutcome.SUCCESS,
                "stationCode=" + station.getStationCode() + ",provider=WEBAUTHN_PASSKEY,credRowId=" + verifiedCredential.getId()
        );

        return new AuthorizeVotingResponse(
                election.getId(),
                election.getTitle(),
                election.getOrganization().getName(),
                station.getId(),
                station.getStationCode(),
                station.getStationName(),
                rawToken,
                expiresAt,
                "Device biometric / passkey verification succeeded (" + verifiedCredential.getLabel() + ").",
                candidates
        );
    }

    /**
     * Accepts an anonymous ballot strictly through an authorized Polling Officer's active booth session
     * using a valid single-use authorization bound to that station and session.
     * Notice: no voter identifier is accepted, inspected, or persisted with the ballot.
     */
    @Transactional
    public BallotReceiptResponse submitBallot(SubmitBallotRequest request,
                                            BioVoteUserPrincipal actor,
                                            String sessionId) {
        if (actor == null || actor.getRole() != Role.POLLING_OFFICER || actor.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new UnauthorizedOperationException(
                    "Direct voter ballot submission is not permitted. Voting is exclusively available at an authorized polling station.");
        }

        String tokenHash = TokenHashUtil.sha256Hex(request.authorizationToken().trim());
        VotingAuthorization auth = authorizationRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessRuleException(
                        "Invalid voting authorization token",
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_AUTHORIZATION"
                ));

        if (!auth.getElection().getId().equals(request.electionId())) {
            throw new BusinessRuleException(
                    "Authorization token does not match the specified election",
                    HttpStatus.FORBIDDEN,
                    "ELECTION_TOKEN_MISMATCH"
            );
        }

        if (auth.getPollingStation() == null || !auth.getPollingStation().getId().equals(request.pollingStationId())) {
            throw new BusinessRuleException(
                    "Authorization token is not valid for this polling station",
                    HttpStatus.FORBIDDEN,
                    "STATION_TOKEN_MISMATCH"
            );
        }

        Election election = electionRepository.findByIdWithOrganization(request.electionId())
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));
        PollingStation station = validateOfficerAndStation(request.pollingStationId(), election, actor);
        validateElectionOpen(election);

        String expectedBinding = computeSessionBindingHash(sessionId, actor.getUserId(), station.getId());
        if (auth.getSessionBindingHash() == null
                || !MessageDigest.isEqual(
                        auth.getSessionBindingHash().getBytes(StandardCharsets.UTF_8),
                        expectedBinding.getBytes(StandardCharsets.UTF_8))) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(),
                    "BALLOT_SESSION_MISMATCH:station=" + station.getStationCode());
            throw new UnauthorizedOperationException(
                    "Voting authorization belongs to a different polling-station session and cannot be used remotely or transferred");
        }

        Instant now = clock.instant();
        int updated = authorizationRepository.consumeAtomically(auth.getId(), now);
        if (updated == 0) {
            if (auth.getStatus() == AuthorizationStatus.CONSUMED) {
                throw new DuplicateResourceException(
                        "This voting authorization has already been used to cast a ballot",
                        "AUTHORIZATION_ALREADY_CONSUMED"
                );
            }
            if (!now.isBefore(auth.getExpiresAt())) {
                auth.setStatus(AuthorizationStatus.EXPIRED);
                authorizationRepository.save(auth);
                throw new BusinessRuleException(
                        "Voting authorization has expired",
                        HttpStatus.GONE,
                        "AUTHORIZATION_EXPIRED"
                );
            }
            throw new BusinessRuleException(
                    "Voting authorization is no longer valid (" + auth.getStatus() + ")",
                    HttpStatus.BAD_REQUEST,
                    "INVALID_AUTHORIZATION_STATE"
            );
        }

        Candidate candidate = candidateRepository
                .findByIdAndElectionId(request.candidateId(), election.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Selected candidate does not exist in this election"));

        if (candidate.getStatus() != CandidateStatus.ACTIVE) {
            throw new BusinessRuleException("Selected candidate is not active", "CANDIDATE_NOT_ACTIVE");
        }

        String receiptId = generateUniqueReceiptId();
        Ballot ballot = new Ballot(election, candidate, receiptId, now, BallotStatus.VALID);
        ballotRepository.save(ballot);

        auditService.record(
                actor.getUserId(),
                election.getOrganization().getId(),
                actor.getUsername(),
                "BALLOT_RECORDED",
                "ELECTION",
                String.valueOf(election.getId()),
                AuditOutcome.SUCCESS,
                "stationCode=" + station.getStationCode()
        );

        return new BallotReceiptResponse(
                receiptId,
                election.getId(),
                election.getTitle(),
                now,
                BallotStatus.VALID,
                "Your anonymous ballot has been recorded. Your receipt confirms submission without revealing your choice."
        );
    }

    @Transactional
    public void revokeAuthorization(RevokeAuthorizationRequest request,
                                    BioVoteUserPrincipal actor,
                                    String sessionId) {
        if (actor == null || actor.getRole() != Role.POLLING_OFFICER || actor.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new UnauthorizedOperationException("Only an assigned Polling Officer may cancel an active station authorization");
        }

        String tokenHash = TokenHashUtil.sha256Hex(request.authorizationToken().trim());
        VotingAuthorization auth = authorizationRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ResourceNotFoundException("Voting authorization not found"));

        if (auth.getPollingStation() == null || !auth.getPollingStation().getId().equals(request.pollingStationId())) {
            throw new UnauthorizedOperationException("Authorization does not belong to this polling station");
        }

        PollingStation station = validateOfficerAndStation(request.pollingStationId(), auth.getElection(), actor);
        String expectedBinding = computeSessionBindingHash(sessionId, actor.getUserId(), station.getId());
        if (auth.getSessionBindingHash() == null
                || !MessageDigest.isEqual(
                        auth.getSessionBindingHash().getBytes(StandardCharsets.UTF_8),
                        expectedBinding.getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthorizedOperationException("Authorization belongs to a different polling-station session");
        }

        int revoked = authorizationRepository.revokeUnused(auth.getId());
        if (revoked > 0) {
            auditService.record(
                    actor.getUserId(),
                    station.getOrganization().getId(),
                    actor.getUsername(),
                    "VOTING_AUTHORIZATION_REVOKED",
                    "ELECTION",
                    String.valueOf(station.getElection().getId()),
                    AuditOutcome.SUCCESS,
                    "stationCode=" + station.getStationCode()
            );
        }
    }

    @Transactional(readOnly = true)
    public BallotReceiptResponse verifyReceipt(String receiptId, BioVoteUserPrincipal actor) {
        Ballot ballot = ballotRepository.findByReceiptIdWithElection(receiptId.trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("No ballot receipt found for code: " + receiptId));

        if (actor == null || (actor.getRole() != Role.SUPER_ADMIN
                && (actor.getOrganizationId() == null
                    || !ballot.getElection().getOrganization().getId().equals(actor.getOrganizationId())))) {
            throw new UnauthorizedOperationException("You do not have permission to verify receipts for another organization");
        }

        return new BallotReceiptResponse(
                ballot.getReceiptId(),
                ballot.getElection().getId(),
                ballot.getElection().getTitle(),
                ballot.getSubmittedAt(),
                ballot.getBallotStatus(),
                "Ballot receipt verified. Candidate selection is strictly confidential and is not stored on receipts."
        );
    }

    private VoterReadyContext validateVoterReadyForBooth(Election election,
                                                       PollingStation station,
                                                       String memberId,
                                                       BioVoteUserPrincipal actor,
                                                       boolean lockEligibility) {
        OrganizationMembership membership = membershipRepository
                .findWithDetailsByOrgAndMemberIdentifier(election.getOrganization().getId(), memberId)
                .orElseThrow(() -> {
                    recordAuthFailure(actor, election.getOrganization().getId(), election.getId(), "VOTER_NOT_FOUND");
                    return new ResourceNotFoundException("No member found with ID '" + memberId + "' in this organization");
                });

        VoterProfile voter = voterProfileRepository.findByUserId(membership.getUser().getId())
                .orElseThrow(() -> {
                    recordAuthFailure(actor, election.getOrganization().getId(), election.getId(), "VOTER_PROFILE_MISSING");
                    return new ResourceNotFoundException("Voter profile not found");
                });

        if (membership.getUser().getAccountStatus() != AccountStatus.ACTIVE) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(),
                    "ACCOUNT_NOT_ACTIVE:" + membership.getUser().getAccountStatus());
            throw new BusinessRuleException(
                    "Voter account is not active (" + membership.getUser().getAccountStatus() + ")",
                    HttpStatus.FORBIDDEN,
                    "VOTER_ACCOUNT_INACTIVE"
            );
        }

        if (voter.getVerificationStatus() != VerificationStatus.VERIFIED) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(),
                    "VOTER_NOT_VERIFIED:" + voter.getVerificationStatus());
            throw new BusinessRuleException(
                    "Voter identity is not verified (" + voter.getVerificationStatus() + ")",
                    HttpStatus.FORBIDDEN,
                    "VOTER_NOT_VERIFIED"
            );
        }

        if (membership.getMembershipStatus() != MembershipStatus.ACTIVE) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(), "MEMBERSHIP_INACTIVE");
            throw new BusinessRuleException("Organization membership is not active", HttpStatus.FORBIDDEN, "MEMBERSHIP_INACTIVE");
        }

        ElectionEligibility eligibility = (lockEligibility
                ? eligibilityRepository.findForUpdateByElectionIdAndVoterId(election.getId(), voter.getId())
                : eligibilityRepository.findByElectionIdAndVoterId(election.getId(), voter.getId()))
                .orElseThrow(() -> {
                    recordAuthFailure(actor, election.getOrganization().getId(), election.getId(), "NOT_ELIGIBLE");
                    return new BusinessRuleException(
                            "Voter is not eligible for this election",
                            HttpStatus.FORBIDDEN,
                            "VOTER_NOT_ELIGIBLE"
                    );
                });

        if (eligibility.getEligibilityStatus() != EligibilityStatus.ELIGIBLE) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(), "ELIGIBILITY_REVOKED");
            throw new BusinessRuleException("Voter eligibility for this election has been revoked",
                    HttpStatus.FORBIDDEN, "ELIGIBILITY_REVOKED");
        }

        if (eligibility.getPollingStation() == null) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(),
                    "VOTER_NOT_ASSIGNED_TO_STATION");
            throw new BusinessRuleException(
                    "Voter is not assigned to any polling station for this election",
                    HttpStatus.FORBIDDEN,
                    "VOTER_NOT_ASSIGNED_TO_STATION"
            );
        }

        if (!eligibility.getPollingStation().getId().equals(station.getId())) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(),
                    "WRONG_POLLING_STATION:assigned=" + eligibility.getPollingStation().getStationCode()
                            + ",requested=" + station.getStationCode());
            throw new BusinessRuleException(
                    "Voter is assigned to polling station " + eligibility.getPollingStation().getStationCode()
                            + " (" + eligibility.getPollingStation().getStationName() + ") and cannot vote at station "
                            + station.getStationCode(),
                    HttpStatus.FORBIDDEN,
                    "WRONG_POLLING_STATION"
            );
        }

        if (eligibility.getEntitlementStatus() == EntitlementStatus.CONSUMED) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(), "DUPLICATE_VOTE_ATTEMPT");
            throw new DuplicateResourceException(
                    "Voter has already cast or authorized their one-time ballot for this election",
                    "ALREADY_VOTED"
            );
        }

        return new VoterReadyContext(voter, eligibility);
    }

    private PollingStation validateOfficerAndStation(Long pollingStationId, Election election, BioVoteUserPrincipal actor) {
        if (actor == null || actor.getRole() != Role.POLLING_OFFICER) {
            throw new UnauthorizedOperationException(
                    "Voting operations are permitted exclusively through an authorized Polling Officer at an assigned polling station");
        }
        if (actor.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new UnauthorizedOperationException("Polling Officer account is not active");
        }

        PollingStation station = stationRepository.findWithDetailsById(pollingStationId)
                .orElseThrow(() -> new ResourceNotFoundException("Polling station not found: " + pollingStationId));

        if (actor.getOrganizationId() == null
                || !actor.getOrganizationId().equals(station.getOrganization().getId())
                || !station.getOrganization().getId().equals(election.getOrganization().getId())) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(), "STATION_ORG_MISMATCH");
            throw new UnauthorizedOperationException("Polling station does not belong to your organization");
        }

        if (!station.getElection().getId().equals(election.getId())) {
            throw new BusinessRuleException(
                    "Selected polling station is not assigned to this election",
                    HttpStatus.FORBIDDEN,
                    "STATION_ELECTION_MISMATCH"
            );
        }

        if (station.getStatus() != PollingStationStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "Polling station '" + station.getStationCode() + "' is currently inactive",
                    HttpStatus.FORBIDDEN,
                    "POLLING_STATION_INACTIVE"
            );
        }

        if (station.getAssignedOfficer() == null || !station.getAssignedOfficer().getId().equals(actor.getUserId())) {
            recordAuthFailure(actor, election.getOrganization().getId(), election.getId(),
                    "UNASSIGNED_OFFICER_STATION:" + station.getId());
            throw new UnauthorizedOperationException(
                    "You are not assigned as the Polling Officer for polling station " + station.getStationCode());
        }

        return station;
    }

    private String computeSessionBindingHash(String sessionId, Long officerUserId, Long pollingStationId) {
        String effectiveSession = (sessionId != null && !sessionId.isBlank()) ? sessionId.trim() : "NO_HTTP_SESSION";
        return TokenHashUtil.sha256Hex(effectiveSession + ":" + officerUserId + ":" + pollingStationId);
    }

    private void validateElectionOpen(Election election) {
        if (election.getStatus() != ElectionStatus.OPEN) {
            throw new BusinessRuleException(
                    "Election is not currently open for voting (status: " + election.getStatus() + ")",
                    "ELECTION_NOT_OPEN"
            );
        }
        Instant now = clock.instant();
        if (now.isBefore(election.getStartTime())) {
            throw new BusinessRuleException("Voting window has not started yet", "ELECTION_NOT_STARTED");
        }
        if (now.isAfter(election.getEndTime())) {
            throw new BusinessRuleException("Election voting window has ended", "ELECTION_ENDED");
        }
    }

    private String generateUniqueReceiptId() {
        String code = TokenHashUtil.generateReceiptCode();
        while (ballotRepository.existsByReceiptId(code)) {
            code = TokenHashUtil.generateReceiptCode();
        }
        return code;
    }

    private void recordAuthFailure(BioVoteUserPrincipal actor, Long orgId, Long electionId, String reason) {
        auditService.recordDetached(
                actor != null ? actor.getUserId() : null,
                orgId,
                actor != null ? actor.getUsername() : "booth",
                "VOTING_AUTHORIZATION_DENIED",
                "ELECTION",
                String.valueOf(electionId),
                AuditOutcome.DENIED,
                "reason=" + reason
        );
    }

    private record VoterReadyContext(VoterProfile voter, ElectionEligibility eligibility) {
    }
}
