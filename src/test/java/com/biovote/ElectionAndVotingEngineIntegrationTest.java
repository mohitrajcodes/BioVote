package com.biovote;

import com.biovote.audit.repository.AuditLogRepository;
import com.biovote.biometric.WebAuthnTestHelper;
import com.biovote.biometric.dto.PasskeyAssertionPayload;
import com.biovote.biometric.dto.PasskeyRegistrationOptionsRequest;
import com.biovote.biometric.dto.PasskeyRegistrationOptionsResponse;
import com.biovote.biometric.entity.WebAuthnCredentialStatus;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.repository.WebAuthnChallengeRepository;
import com.biovote.biometric.repository.WebAuthnCredentialRepository;
import com.biovote.biometric.service.WebAuthnService;
import com.biovote.candidate.dto.CandidateCreateRequest;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.common.util.TokenHashUtil;
import com.biovote.election.dto.ElectionCreateRequest;
import com.biovote.election.dto.ElectionUpdateRequest;
import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.dto.EligibilityAssignRequest;
import com.biovote.eligibility.dto.StationVoterAssignRequest;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.eligibility.service.EligibilityService;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.entity.MembershipStatus;
import com.biovote.organization.entity.Organization;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.entity.OrganizationType;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.organization.repository.OrganizationRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.dto.AuthorizeVotingRequest;
import com.biovote.voting.dto.AuthorizeVotingResponse;
import com.biovote.voting.dto.BoothCheckRequest;
import com.biovote.voting.dto.PollingStationCreateRequest;
import com.biovote.voting.dto.RevokeAuthorizationRequest;
import com.biovote.voting.dto.StationOfficerAssignRequest;
import com.biovote.voting.dto.SubmitBallotRequest;
import com.biovote.voting.entity.VotingAuthorization;
import com.biovote.voting.repository.BallotRepository;
import com.biovote.voting.repository.PollingStationRepository;
import com.biovote.voting.repository.VotingAuthorizationRepository;
import com.biovote.voting.service.VotingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ElectionAndVotingEngineIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EntityManager entityManager;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMembershipRepository membershipRepository;
    @Autowired private VoterProfileRepository voterProfileRepository;
    @Autowired private BiometricCredentialRepository biometricRepository;
    @Autowired private WebAuthnChallengeRepository webAuthnChallengeRepository;
    @Autowired private WebAuthnCredentialRepository webAuthnCredentialRepository;
    @Autowired private WebAuthnService webAuthnService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ElectionRepository electionRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private ElectionEligibilityRepository eligibilityRepository;
    @Autowired private VotingAuthorizationRepository authorizationRepository;
    @Autowired private PollingStationRepository pollingStationRepository;
    @Autowired private BallotRepository ballotRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private EligibilityService eligibilityService;
    @Autowired private VotingService votingService;
    @Autowired private com.biovote.config.SystemSettingRepository settingRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Organization bcet;
    private User electionAdmin;
    private User pollingOfficer;
    private BioVoteUserPrincipal adminPrincipal;
    private BioVoteUserPrincipal officerPrincipal;
    private BioVoteUserPrincipal otherOfficerPrincipal;

    private VoterProfile verifiedVoter1;
    private VoterProfile verifiedVoter2;
    private VoterProfile verifiedVoter3;
    private VoterProfile ineligibleVoter;
    private VoterProfile pendingVoter;
    private VoterProfile rejectedVoter;
    private VoterProfile suspendedVoter;

    private final Map<String, WebAuthnTestHelper.TestPasskeyAuthenticator> authenticators = new HashMap<>();

    @BeforeEach
    void setUp() {
        authenticators.clear();
        settingRepository.findById(com.biovote.biometric.service.BiometricService.ACTIVE_PROVIDER_KEY).ifPresent(s -> {
            s.setSettingValue("WEBAUTHN_PASSKEY");
            s.setUpdatedBy(null);
            settingRepository.save(s);
        });
        ballotRepository.deleteAll();
        authorizationRepository.deleteAll();
        webAuthnChallengeRepository.deleteAll();
        webAuthnCredentialRepository.deleteAll();
        eligibilityRepository.deleteAll();
        pollingStationRepository.deleteAll();
        candidateRepository.deleteAll();
        electionRepository.deleteAll();
        biometricRepository.deleteAll();
        voterProfileRepository.deleteAll();
        membershipRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
        organizationRepository.deleteAll();

        bcet = organizationRepository.save(new Organization(
                "BCET", OrganizationType.COLLEGE, "", "", "elections@bcet.edu", OrganizationStatus.ACTIVE));

        electionAdmin = userRepository.save(new User(
                "Admin", "admin@bcet.edu", passwordEncoder.encode("Pass@123"), null, Role.ELECTION_ADMIN, AccountStatus.ACTIVE));
        membershipRepository.save(new OrganizationMembership(
                electionAdmin, bcet, "ADM-01", "Admin", "Officer", MembershipStatus.ACTIVE));
        adminPrincipal = new BioVoteUserPrincipal(
                electionAdmin.getId(), electionAdmin.getFullName(), electionAdmin.getEmail(), "x",
                Role.ELECTION_ADMIN, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "ADM-01");

        User officer = userRepository.save(new User(
                "Officer", "officer@bcet.edu", passwordEncoder.encode("Pass@123"), null, Role.POLLING_OFFICER, AccountStatus.ACTIVE));
        pollingOfficer = officer;
        membershipRepository.save(new OrganizationMembership(
                officer, bcet, "PO-01", "CSE", "Polling Officer", MembershipStatus.ACTIVE));
        officerPrincipal = new BioVoteUserPrincipal(
                officer.getId(), officer.getFullName(), officer.getEmail(), "x",
                Role.POLLING_OFFICER, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "PO-01");

        User otherOfficer = userRepository.save(new User(
                "Unassigned Officer", "officer2@bcet.edu", passwordEncoder.encode("Pass@123"), null, Role.POLLING_OFFICER, AccountStatus.ACTIVE));
        membershipRepository.save(new OrganizationMembership(
                otherOfficer, bcet, "PO-02", "ECE", "Polling Officer", MembershipStatus.ACTIVE));
        otherOfficerPrincipal = new BioVoteUserPrincipal(
                otherOfficer.getId(), otherOfficer.getFullName(), otherOfficer.getEmail(), "x",
                Role.POLLING_OFFICER, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "PO-02");

        verifiedVoter1 = createVoter("Voter One", "v1@bcet.edu", "V-001", VerificationStatus.VERIFIED, AccountStatus.ACTIVE, true);
        verifiedVoter2 = createVoter("Voter Two", "v2@bcet.edu", "V-002", VerificationStatus.VERIFIED, AccountStatus.ACTIVE, true);
        verifiedVoter3 = createVoter("Voter Three", "v3@bcet.edu", "V-003", VerificationStatus.VERIFIED, AccountStatus.ACTIVE, true);
        ineligibleVoter = createVoter("Ineligible", "v4@bcet.edu", "V-004", VerificationStatus.VERIFIED, AccountStatus.ACTIVE, true);
        pendingVoter = createVoter("Pending", "v5@bcet.edu", "V-005", VerificationStatus.PENDING, AccountStatus.PENDING, false);
        rejectedVoter = createVoter("Rejected", "v6@bcet.edu", "V-006", VerificationStatus.REJECTED, AccountStatus.REJECTED, false);
        suspendedVoter = createVoter("Suspended", "v7@bcet.edu", "V-007", VerificationStatus.SUSPENDED, AccountStatus.SUSPENDED, false);
    }

    private VoterProfile createVoter(String name, String email, String memberId,
                                     VerificationStatus verStatus, AccountStatus accStatus, boolean enroll) {
        User u = userRepository.save(new User(name, email, passwordEncoder.encode("Pass@123"), null, Role.VOTER, accStatus));
        MembershipStatus mStatus = accStatus == AccountStatus.ACTIVE
                ? MembershipStatus.ACTIVE
                : (accStatus == AccountStatus.PENDING ? MembershipStatus.PENDING : MembershipStatus.SUSPENDED);
        membershipRepository.save(new OrganizationMembership(u, bcet, memberId, "CSE", "Student", mStatus));
        VoterProfile vp = voterProfileRepository.save(new VoterProfile(u, verStatus, "test"));
        if (enroll) {
            String setupSession = "SETUP-SESSION-" + memberId;
            PasskeyRegistrationOptionsResponse opts = webAuthnService.startRegistration(
                    u.getId(), new PasskeyRegistrationOptionsRequest("Device Passkey", "platform"), setupSession);
            WebAuthnTestHelper.TestPasskeyAuthenticator auth = WebAuthnTestHelper.newAuthenticator(
                    "localhost", "http://localhost:8080", opts.user().id());
            webAuthnService.finishRegistration(
                    u.getId(), auth.createRegistrationResponse(opts.challenge(), "Device Passkey"), setupSession, email);
            authenticators.put(memberId, auth);
        }
        return vp;
    }

    private String requestVotingChallenge(MockHttpSession session, BioVoteUserPrincipal officer,
                                        Long electionId, Long stationId, String memberId) throws Exception {
        MvcResult optRes = mockMvc.perform(post("/api/v1/voting/biometric/options")
                        .session(session)
                        .with(csrf()).with(user(officer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BoothCheckRequest(electionId, stationId, memberId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.challenge").isNotEmpty())
                .andExpect(jsonPath("$.data.userVerification").value("required"))
                .andReturn();
        return objectMapper.readTree(optRes.getResponse().getContentAsString()).path("data").path("challenge").asText();
    }

    private PasskeyAssertionPayload signDummyValidationPayload(String memberId) {
        return authenticators.getOrDefault(memberId, authenticators.get("V-001")).signAssertion("dummy-challenge-token");
    }

    @Test
    void fullElectionLifecycleVotingPrivacyResultsAndAudit() throws Exception {
        Instant now = Instant.now();

        // 13. Election creation
        MvcResult createRes = mockMvc.perform(post("/api/v1/elections")
                        .with(csrf())
                        .with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ElectionCreateRequest(
                                bcet.getId(), "CR Election 2026", "Class Rep",
                                ElectionCategory.CLASS_REPRESENTATIVE,
                                now.minus(1, ChronoUnit.HOURS),
                                now.plus(2, ChronoUnit.HOURS)
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();
        Long electionId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 14a. Cannot open without candidates
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/open")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_CANDIDATES"));

        // 15. Candidate creation & duplicate prevention
        MvcResult c1Res = mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest(
                                "Aditi Roy", "C-101", "CSE", "Platform A", null))))
                .andExpect(status().isCreated())
                .andReturn();
        Long cand1Id = objectMapper.readTree(c1Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult c2Res = mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest(
                                "Rishabh Sen", "C-102", "CSE", "Platform B", null))))
                .andExpect(status().isCreated())
                .andReturn();
        Long cand2Id = objectMapper.readTree(c2Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 14b. Cannot open without eligible voters
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/open")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("NO_ELIGIBLE_VOTERS"));

        // 16. Eligibility assignment
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/eligibility")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EligibilityAssignRequest(
                                List.of(verifiedVoter1.getId(), verifiedVoter2.getId(), verifiedVoter3.getId())))))
                .andExpect(status().isCreated());

        // 17. Duplicate eligibility prevention
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/eligibility")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EligibilityAssignRequest(
                                List.of(verifiedVoter1.getId())))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_ELIGIBILITY"));

        // 14c. Future startTime election cannot open early
        MvcResult futureRes = mockMvc.perform(post("/api/v1/elections")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ElectionCreateRequest(
                                bcet.getId(), "Future Election", "Later",
                                ElectionCategory.CLUB,
                                now.plus(2, ChronoUnit.DAYS),
                                now.plus(4, ChronoUnit.DAYS)
                        ))))
                .andExpect(status().isCreated()).andReturn();
        Long futureId = objectMapper.readTree(futureRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(post("/api/v1/elections/" + futureId + "/candidates").with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("X", null, "CSE", "", null))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/elections/" + futureId + "/candidates").with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("Y", null, "CSE", "", null))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/elections/" + futureId + "/eligibility").with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EligibilityAssignRequest(List.of(verifiedVoter1.getId())))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/elections/" + futureId + "/open").with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("ELECTION_BEFORE_START_TIME"));

        // Open primary election & assign an authorized polling station
        MvcResult stationRes = mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PollingStationCreateRequest(
                                "BOOTH-1", "CSE Main Booth", "Block A Room 101", pollingOfficer.getId()))))
                .andExpect(status().isCreated())
                .andReturn();
        Long stationId = objectMapper.readTree(stationRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(
                                stationId, List.of(verifiedVoter1.getId(), verifiedVoter2.getId(), verifiedVoter3.getId()), false))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/open")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        var v1Principal = new BioVoteUserPrincipal(
                verifiedVoter1.getUser().getId(), "Voter One", "v1@bcet.edu", "x",
                Role.VOTER, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "V-001");

        // Booth-only enforcement: Voter CANNOT access /booth, direct voter UI voting, or voting APIs
        mockMvc.perform(get("/voter").with(user(v1Principal)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Vote Now"))))
                .andExpect(content().string(not(containsString("Open Voting Booth"))))
                .andExpect(content().string(containsString("Vote at Authorized Polling Station")));
        mockMvc.perform(get("/booth").with(user(v1Principal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/voting/booth-check")
                        .with(csrf()).with(user(v1Principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BoothCheckRequest(electionId, stationId, "V-001"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .with(csrf()).with(user(v1Principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001", signDummyValidationPayload("V-001")))))
                .andExpect(status().isForbidden());

        // Unassigned Polling Officer CANNOT process voters at this station
        mockMvc.perform(post("/api/v1/voting/booth-check")
                        .with(csrf()).with(user(otherOfficerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BoothCheckRequest(electionId, stationId, "V-001"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .with(csrf()).with(user(otherOfficerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001", signDummyValidationPayload("V-001")))))
                .andExpect(status().isForbidden());

        // 14d & 15b. Election & candidates are immutable once OPEN
        mockMvc.perform(patch("/api/v1/elections/" + electionId)
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ElectionUpdateRequest("Tampered", null, null, null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("ELECTION_IMMUTABLE"));

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("Late Entry", null, "CSE", "", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("ELECTION_IMMUTABLE"));

        // 6, 7, 8, 18. Unverified, rejected, suspended, and ineligible voters cannot authorize voting
        MockHttpSession officerSession = new MockHttpSession();
        for (String blockedId : List.of("V-004", "V-005", "V-006", "V-007")) {
            mockMvc.perform(post("/api/v1/voting/biometric/options")
                            .session(officerSession)
                            .with(csrf()).with(user(officerPrincipal))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new BoothCheckRequest(electionId, stationId, blockedId))))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/voting/authorize")
                            .session(officerSession)
                            .with(csrf()).with(user(officerPrincipal))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                    electionId, stationId, blockedId, signDummyValidationPayload("V-001")))))
                    .andExpect(status().isForbidden());
        }

        // Failed WebAuthn verification checks (tampered signature, UV=false, wrong origin, unregistered, cross-voter, revoked, expired, reused challenge)
        String badSigChallenge = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-001");
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-001").signAssertion(badSigChallenge, true, true, true, "http://localhost:8080", 99L)))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("BIOMETRIC_VERIFICATION_FAILED"));

        // Reusing the already-consumed challenge fails
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-001").signAssertion(badSigChallenge)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("WEBAUTHN_CHALLENGE_REUSED"));

        // Assertion without User Verification (UV=false) fails
        String noUvChallenge = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-001");
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-001").signAssertion(noUvChallenge, true, false, false, "http://localhost:8080", 100L)))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("BIOMETRIC_VERIFICATION_FAILED"));

        // Wrong origin fails
        String wrongOriginChallenge = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-001");
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-001").signAssertion(wrongOriginChallenge, true, true, false, "https://evil.example", 101L)))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("BIOMETRIC_VERIFICATION_FAILED"));

        // Another voter's credential cannot authenticate V-001
        String crossVoterChallenge = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-001");
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-002").signAssertion(crossVoterChallenge)))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("CROSS_VOTER_CREDENTIAL_REJECTED"));

        // Unregistered credential rejected
        String unregisteredChallenge = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-001");
        var unknownAuthenticator = WebAuthnTestHelper.newAuthenticator("localhost", "http://localhost:8080", "unknown-handle");
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                unknownAuthenticator.signAssertion(unregisteredChallenge)))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNREGISTERED_CREDENTIAL"));

        // Expired challenge rejected
        String expiredChallengeStr = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-001");
        jdbcTemplate.update(
                "UPDATE webauthn_challenges SET expires_at = ? WHERE challenge = ?",
                java.sql.Timestamp.from(Instant.now().minusSeconds(10)),
                expiredChallengeStr
        );
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-001").signAssertion(expiredChallengeStr)))))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.errorCode").value("WEBAUTHN_CHALLENGE_EXPIRED"));

        // Revoked credential rejected
        var v1CredEntity = webAuthnCredentialRepository.findByVoterIdOrderByCreatedAtDesc(verifiedVoter1.getId()).getFirst();
        v1CredEntity.setStatus(WebAuthnCredentialStatus.REVOKED);
        v1CredEntity.setRevokedAt(Instant.now());
        v1CredEntity.setRevocationReason("Temporary test revocation");
        webAuthnCredentialRepository.save(v1CredEntity);
        // Add a second active passkey for V-001 so challenge generation succeeds, then attempt assertion using the revoked first passkey
        PasskeyRegistrationOptionsResponse v1SecondOpts = webAuthnService.startRegistration(
                verifiedVoter1.getUser().getId(),
                new PasskeyRegistrationOptionsRequest("Backup Key", "platform"), officerSession.getId());
        var backupV1Auth = WebAuthnTestHelper.newAuthenticator("localhost", "http://localhost:8080", v1SecondOpts.user().id());
        webAuthnService.finishRegistration(
                verifiedVoter1.getUser().getId(),
                backupV1Auth.createRegistrationResponse(v1SecondOpts.challenge(), "Backup Key"),
                officerSession.getId(),
                verifiedVoter1.getUser().getEmail());
        String revokedAttemptChallenge = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-001");
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-001").signAssertion(revokedAttemptChallenge)))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("CREDENTIAL_REVOKED"));
        authenticators.put("V-001", backupV1Auth);

        // 4 & 8 & 20. Eligible voter check + successful WebAuthn passkey authorization in assigned officer's station session
        mockMvc.perform(post("/api/v1/voting/booth-check")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BoothCheckRequest(electionId, stationId, "V-001"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canProceedToBiometric").value(true))
                .andExpect(jsonPath("$.data.stationCode").value("BOOTH-1"));

        String v1Challenge = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-001");
        MvcResult authRes = mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-001").signAssertion(v1Challenge)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorizationToken").isNotEmpty())
                .andReturn();
        String rawToken1 = objectMapper.readTree(authRes.getResponse().getContentAsString())
                .path("data").path("authorizationToken").asText();

        // Voter cannot submit a ballot via direct API call even with a valid token
        mockMvc.perform(post("/api/v1/voting/ballots")
                        .with(csrf()).with(user(v1Principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitBallotRequest(
                                electionId, stationId, rawToken1, cand1Id))))
                .andExpect(status().isForbidden());

        // Token cannot be replayed or transferred from a different remote HTTP session
        mockMvc.perform(post("/api/v1/voting/ballots")
                        .session(new MockHttpSession())
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitBallotRequest(
                                electionId, stationId, rawToken1, cand1Id))))
                .andExpect(status().isForbidden());

        // 23 & 27. Successful ballot submission from the bound booth session (receipt excludes candidate)
        MvcResult ballotRes = mockMvc.perform(post("/api/v1/voting/ballots")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitBallotRequest(
                                electionId, stationId, rawToken1, cand1Id))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.receiptId").isNotEmpty())
                .andExpect(jsonPath("$.data.candidateId").doesNotExist())
                .andReturn();
        String receiptId = objectMapper.readTree(ballotRes.getResponse().getContentAsString())
                .path("data").path("receiptId").asText();

        // Receipt lookup never exposes candidate choice
        mockMvc.perform(get("/api/v1/voting/receipt/" + receiptId).with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.receiptId").value(receiptId))
                .andExpect(jsonPath("$.data.candidateId").doesNotExist())
                .andExpect(jsonPath("$.data.candidateName").doesNotExist());

        // 22. Consumed authorization rejection
        mockMvc.perform(post("/api/v1/voting/ballots")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitBallotRequest(
                                electionId, stationId, rawToken1, cand2Id))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("AUTHORIZATION_ALREADY_CONSUMED"));

        // 24. Duplicate vote rejection (same voter tries to re-authorize)
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001", signDummyValidationPayload("V-001")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ALREADY_VOTED"));

        // 21. Expired authorization rejection
        String expiredRaw = TokenHashUtil.generateSecureToken();
        var electionEntity = electionRepository.findById(electionId).orElseThrow();
        var stationEntity = pollingStationRepository.findById(stationId).orElseThrow();
        String sessionBindHash = TokenHashUtil.sha256Hex(officerSession.getId() + ":" + pollingOfficer.getId() + ":" + stationId);
        authorizationRepository.save(new VotingAuthorization(
                electionEntity,
                stationEntity,
                TokenHashUtil.sha256Hex(expiredRaw),
                sessionBindHash,
                now.minus(10, ChronoUnit.MINUTES),
                now.minus(1, ChronoUnit.MINUTES)
        ));
        mockMvc.perform(post("/api/v1/voting/ballots")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitBallotRequest(
                                electionId, stationId, expiredRaw, cand2Id))))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.errorCode").value("AUTHORIZATION_EXPIRED"));

        // Second voter casts vote for candidate 2 to verify tally math
        String v2Challenge = requestVotingChallenge(officerSession, officerPrincipal, electionId, stationId, "V-002");
        MvcResult authRes2 = mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-002",
                                authenticators.get("V-002").signAssertion(v2Challenge)))))
                .andExpect(status().isOk()).andReturn();
        String rawToken2 = objectMapper.readTree(authRes2.getResponse().getContentAsString())
                .path("data").path("authorizationToken").asText();
        mockMvc.perform(post("/api/v1/voting/ballots")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitBallotRequest(
                                electionId, stationId, rawToken2, cand2Id))))
                .andExpect(status().isCreated());

        // 28. Results cannot be published before closure & voter cannot view unpublished results
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/publish-results")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("ELECTION_NOT_CLOSED"));

        mockMvc.perform(get("/api/v1/elections/" + electionId + "/results").with(user(v1Principal)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("RESULTS_NOT_PUBLISHED"));

        mockMvc.perform(get("/api/v1/elections/" + electionId + "/results"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_OPERATION"));

        // 26. Verify PostgreSQL schema of ballots and voting_authorizations has NO voter_id / user_id
        @SuppressWarnings("unchecked")
        List<String> ballotCols = entityManager.createNativeQuery(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'ballots'").getResultList();
        assertThat(ballotCols).doesNotContain("voter_id", "user_id", "authorization_id");

        @SuppressWarnings("unchecked")
        List<String> authCols = entityManager.createNativeQuery(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'voting_authorizations'").getResultList();
        assertThat(authCols).doesNotContain("voter_id", "user_id");

        // Close election -> 19. closed election cannot accept votes -> cannot reopen
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/close")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/open")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_LIFECYCLE_TRANSITION"));

        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerSession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-003", signDummyValidationPayload("V-003")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("ELECTION_NOT_OPEN"));

        // Publish results & verify calculation (2 votes across 2 candidates = 50% each, tie!)
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/publish-results")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESULTS_PUBLISHED"));

        // Default PRIVATE visibility: anonymous still blocked, eligible voter allowed
        mockMvc.perform(get("/api/v1/elections/" + electionId + "/results"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/elections/" + electionId + "/results").with(user(v1Principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalEligibleVoters").value(3))
                .andExpect(jsonPath("$.data.totalValidBallots").value(2))
                .andExpect(jsonPath("$.data.tie").value(true));

        // 27b. Voter participation endpoint returns entitlement status only, never candidate choice
        assertThat(eligibilityService.listEligibleElectionsForUser(v1Principal.getUserId()))
                .filteredOn(summary -> summary.electionId().equals(electionId))
                .singleElement()
                .satisfies(summary -> assertThat(summary.entitlementStatus().name()).isEqualTo("CONSUMED"));

        // 30. Verify audit logs recorded key administrative & ballot operations without exposing candidate choice
        var actions = auditLogRepository.findAll().stream().map(a -> a.getAction()).toList();
        assertThat(actions).contains("POLLING_STATION_CREATED", "ELECTION_CREATED", "CANDIDATE_ADDED",
                "ELIGIBILITY_ASSIGNED", "ELECTION_OPENED", "BALLOT_RECORDED", "ELECTION_CLOSED", "ELECTION_RESULTS_PUBLISHED");
        assertThat(auditLogRepository.findAll())
                .filteredOn(a -> "BALLOT_RECORDED".equals(a.getAction()))
                .allSatisfy(a -> assertThat(a.getMetadata()).doesNotContain("Aditi Roy", "Rishabh Sen", "V-001", "V-002"));
    }

    @Test
    void concurrentDuplicateVotingAttemptsAreStrictlyRejected() throws Exception {
        Instant now = Instant.now();
        MvcResult createRes = mockMvc.perform(post("/api/v1/elections")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ElectionCreateRequest(
                                bcet.getId(), "Concurrency Test Election", "",
                                ElectionCategory.CLASS_REPRESENTATIVE,
                                now.minus(1, ChronoUnit.HOURS),
                                now.plus(2, ChronoUnit.HOURS)
                        ))))
                .andExpect(status().isCreated()).andReturn();
        Long electionId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult c1Res = mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("Cand A", null, "CSE", "", null))))
                .andExpect(status().isCreated()).andReturn();
        Long cand1Id = objectMapper.readTree(c1Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("Cand B", null, "CSE", "", null))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/eligibility")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EligibilityAssignRequest(
                                List.of(verifiedVoter1.getId(), verifiedVoter2.getId())))))
                .andExpect(status().isCreated());

        MvcResult stationRes = mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PollingStationCreateRequest(
                                "CONC-1", "Concurrency Station", "Lab 1", pollingOfficer.getId()))))
                .andExpect(status().isCreated()).andReturn();
        Long stationId = objectMapper.readTree(stationRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(
                                stationId, List.of(verifiedVoter1.getId(), verifiedVoter2.getId()), false))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/open")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isOk());

        // 25a. 6 concurrent threads attempt to authorize the SAME voter simultaneously with the same assertion -> only 1 succeeds
        int threads = 6;
        final String concurrentSessionId = "CONCURRENT_BOOTH_SESSION";
        var concurrentChallenge = votingService.initiateBoothBiometricChallenge(
                new BoothCheckRequest(electionId, stationId, "V-001"), officerPrincipal, concurrentSessionId);
        PasskeyAssertionPayload concurrentAssertion = authenticators.get("V-001").signAssertion(concurrentChallenge.challenge());
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch go = new CountDownLatch(1);
            List<Callable<String>> authTasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                authTasks.add(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        AuthorizeVotingResponse resp = votingService.authorizeVoting(
                                new AuthorizeVotingRequest(electionId, stationId, "V-001", concurrentAssertion),
                                officerPrincipal,
                                concurrentSessionId
                        );
                        return resp.authorizationToken();
                    } catch (Exception ex) {
                        return null;
                    }
                });
            }
            List<Future<String>> futures = new ArrayList<>();
            for (Callable<String> task : authTasks) {
                futures.add(pool.submit(task));
            }
            ready.await();
            go.countDown();

            List<String> issuedTokens = new ArrayList<>();
            for (Future<String> f : futures) {
                String tok = f.get();
                if (tok != null) {
                    issuedTokens.add(tok);
                }
            }
            assertThat(issuedTokens).hasSize(1);

            // 25b. 6 concurrent threads attempt to submit ballots with that SAME token -> only 1 ballot recorded
            String winningToken = issuedTokens.getFirst();
            CountDownLatch ready2 = new CountDownLatch(threads);
            CountDownLatch go2 = new CountDownLatch(1);
            List<Future<Boolean>> ballotFutures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                ballotFutures.add(pool.submit(() -> {
                    ready2.countDown();
                    go2.await();
                    try {
                        votingService.submitBallot(
                                new SubmitBallotRequest(electionId, stationId, winningToken, cand1Id),
                                officerPrincipal,
                                concurrentSessionId
                        );
                        return true;
                    } catch (Exception ex) {
                        return false;
                    }
                }));
            }
            ready2.await();
            go2.countDown();

            int acceptedCount = 0;
            for (Future<Boolean> bf : ballotFutures) {
                if (bf.get()) acceptedCount++;
            }
            assertThat(acceptedCount).isEqualTo(1);
            assertThat(ballotRepository.countByElectionIdAndBallotStatus(electionId, com.biovote.voting.entity.BallotStatus.VALID))
                    .isEqualTo(1L);
        }
    }

    @Test
    void pollingStationConsoleAndAuthorizationRevocationAndCrossOrgIsolation() throws Exception {
        Instant now = Instant.now();
        MvcResult createRes = mockMvc.perform(post("/api/v1/elections")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ElectionCreateRequest(
                                bcet.getId(), "Station Access Election", "Station test",
                                ElectionCategory.DEPARTMENT,
                                now.minus(1, ChronoUnit.HOURS),
                                now.plus(2, ChronoUnit.HOURS)
                        ))))
                .andExpect(status().isCreated()).andReturn();
        Long electionId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult c1Res = mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("Cand One", null, "CSE", "", null))))
                .andExpect(status().isCreated()).andReturn();
        Long cand1Id = objectMapper.readTree(c1Res.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("Cand Two", null, "CSE", "", null))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/eligibility")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EligibilityAssignRequest(
                                List.of(verifiedVoter1.getId(), verifiedVoter2.getId())))))
                .andExpect(status().isCreated());

        MvcResult stationRes = mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PollingStationCreateRequest(
                                "ST-99", "Main Gate Booth", "Gate 1", pollingOfficer.getId()))))
                .andExpect(status().isCreated()).andReturn();
        Long stationId = objectMapper.readTree(stationRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(
                                stationId, List.of(verifiedVoter1.getId(), verifiedVoter2.getId()), false))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/open")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isOk());

        // Polling Officer renders /booth showing assigned station; Admin & Voter are forbidden from /booth
        mockMvc.perform(get("/booth").with(user(officerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ST-99")))
                .andExpect(content().string(containsString("Main Gate Booth")));
        mockMvc.perform(get("/booth").with(user(adminPrincipal)))
                .andExpect(status().isForbidden());

        // Other org's Polling Officer cannot access this station
        Organization otherOrg = organizationRepository.save(new Organization(
                "Other College", OrganizationType.COLLEGE, "", "", "other@edu", OrganizationStatus.ACTIVE));
        User foreignOfficer = userRepository.save(new User(
                "Foreign Officer", "po@other.edu", passwordEncoder.encode("Pass@123"), null, Role.POLLING_OFFICER, AccountStatus.ACTIVE));
        membershipRepository.save(new OrganizationMembership(
                foreignOfficer, otherOrg, "FO-1", "Admin", "Officer", MembershipStatus.ACTIVE));
        BioVoteUserPrincipal foreignOfficerPrincipal = new BioVoteUserPrincipal(
                foreignOfficer.getId(), foreignOfficer.getFullName(), foreignOfficer.getEmail(), "x",
                Role.POLLING_OFFICER, AccountStatus.ACTIVE, otherOrg.getId(), otherOrg.getName(), "FO-1");

        mockMvc.perform(post("/api/v1/voting/booth-check")
                        .with(csrf()).with(user(foreignOfficerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BoothCheckRequest(electionId, stationId, "V-001"))))
                .andExpect(status().isForbidden());

        // Unused authorization can be revoked cleanly, invalidating it and unblocking the station for the next voter
        MockHttpSession session = new MockHttpSession();
        String ch1 = requestVotingChallenge(session, officerPrincipal, electionId, stationId, "V-001");
        MvcResult authRes = mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(session)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-001",
                                authenticators.get("V-001").signAssertion(ch1)))))
                .andExpect(status().isOk()).andReturn();
        String tok = objectMapper.readTree(authRes.getResponse().getContentAsString()).path("data").path("authorizationToken").asText();

        // Simultaneous second voter authorization on same active station is blocked while first token is open
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(session)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-002", signDummyValidationPayload("V-002")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("STATION_SESSION_BUSY"));

        // Officer cancels/revokes unused authorization -> token rejected if used, and V-002 can now proceed
        mockMvc.perform(post("/api/v1/voting/authorizations/revoke")
                        .session(session)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RevokeAuthorizationRequest(stationId, tok))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/voting/ballots")
                        .session(session)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitBallotRequest(
                                electionId, stationId, tok, cand1Id))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_AUTHORIZATION_STATE"));

        String ch2 = requestVotingChallenge(session, officerPrincipal, electionId, stationId, "V-002");
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(session)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, stationId, "V-002",
                                authenticators.get("V-002").signAssertion(ch2)))))
                .andExpect(status().isOk());
    }

    @Test
    void uniqueOfficerAssignmentAndManualVoterDistributionAcrossStations() throws Exception {
        // Create 10 verified eligible voters (reusing 3 + creating 7 more)
        List<VoterProfile> tenVoters = new ArrayList<>(List.of(verifiedVoter1, verifiedVoter2, verifiedVoter3));
        for (int i = 4; i <= 10; i++) {
            String num = String.format("%03d", i);
            tenVoters.add(createVoter("Student " + i, "s" + num + "@bcet.edu", "S-" + num,
                    VerificationStatus.VERIFIED, AccountStatus.ACTIVE, true));
        }

        Instant now = Instant.now();
        MvcResult createRes = mockMvc.perform(post("/api/v1/elections")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ElectionCreateRequest(
                                bcet.getId(), "Student Distribution Election", "2-station test",
                                ElectionCategory.STUDENT_COUNCIL,
                                now.minus(1, ChronoUnit.HOURS),
                                now.plus(2, ChronoUnit.HOURS)
                        ))))
                .andExpect(status().isCreated()).andReturn();
        Long electionId = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult c1Res = mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("Candidate Alpha", null, "CSE", "", null))))
                .andExpect(status().isCreated()).andReturn();
        Long cand1Id = objectMapper.readTree(c1Res.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/candidates")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CandidateCreateRequest("Candidate Beta", null, "CSE", "", null))))
                .andExpect(status().isCreated());

        // Assign all 10 eligible voters to the election (ineligibleVoter remains unassigned to election)
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/eligibility")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EligibilityAssignRequest(
                                tenVoters.stream().map(VoterProfile::getId).toList()))))
                .andExpect(status().isCreated());

        // 1 & 2. Create Station 1 assigned to Officer A (officerPrincipal)
        MvcResult s1Res = mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PollingStationCreateRequest(
                                "ST-01", "North Wing Station", "Room 101", officerPrincipal.getUserId()))))
                .andExpect(status().isCreated()).andReturn();
        Long station1Id = objectMapper.readTree(s1Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 4. Verify Officer A cannot ALSO be assigned to Station 2 in the same election
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PollingStationCreateRequest(
                                "ST-02", "South Wing Station", "Room 202", officerPrincipal.getUserId()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_STATION_OFFICER"));

        // 5. Verify officer from another organization cannot be assigned
        Organization otherOrg = organizationRepository.save(new Organization(
                "External University", OrganizationType.UNIVERSITY, "", "", "ext@edu", OrganizationStatus.ACTIVE));
        User externalOfficer = userRepository.save(new User(
                "Ext Officer", "ext@ext.edu", passwordEncoder.encode("Pass@123"), null, Role.POLLING_OFFICER, AccountStatus.ACTIVE));
        membershipRepository.save(new OrganizationMembership(
                externalOfficer, otherOrg, "EXT-PO", "Admin", "Officer", MembershipStatus.ACTIVE));

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PollingStationCreateRequest(
                                "ST-02", "South Wing Station", "Room 202", externalOfficer.getId()))))
                .andExpect(status().isForbidden());

        // Create Station 2 without officer initially -> election CANNOT open while a station lacks an officer
        MvcResult s2Res = mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PollingStationCreateRequest(
                                "ST-02", "South Wing Station", "Room 202", null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.officerAssigned").value(false))
                .andReturn();
        Long station2Id = objectMapper.readTree(s2Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/open")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("UNASSIGNED_POLLING_STATION_OFFICER"));

        // Reassigning Officer A onto Station 2 is rejected too; assigning Officer B succeeds
        mockMvc.perform(patch("/api/v1/elections/" + electionId + "/polling-stations/" + station2Id + "/officer")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationOfficerAssignRequest(officerPrincipal.getUserId()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_STATION_OFFICER"));

        mockMvc.perform(patch("/api/v1/elections/" + electionId + "/polling-stations/" + station2Id + "/officer")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationOfficerAssignRequest(otherOfficerPrincipal.getUserId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.officerAssigned").value(true));

        // 7, 8, 9. Manually distribute 5 selected voters to Station 1 and 5 remaining voters to Station 2
        List<Long> group1Ids = tenVoters.subList(0, 5).stream().map(VoterProfile::getId).toList();
        List<Long> group2Ids = tenVoters.subList(5, 10).stream().map(VoterProfile::getId).toList();

        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(station1Id, group1Ids, false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5));

        // 10. Attempt to assign a voter already in Station 1 to Station 2 without confirmation -> 409 REASSIGNMENT_CONFIRMATION_REQUIRED
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(
                                station2Id, List.of(tenVoters.get(0).getId()), false))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("REASSIGNMENT_CONFIRMATION_REQUIRED"));

        // 11. Attempt to assign an election-ineligible voter -> 400 VOTER_NOT_ELIGIBLE
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(
                                station2Id, List.of(ineligibleVoter.getId()), false))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VOTER_NOT_ELIGIBLE"));

        // Assign remaining 5 voters to Station 2
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(station2Id, group2Ids, false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5));

        // Verify station counts on admin endpoint (5 + 5 = 10, 0 unassigned)
        mockMvc.perform(get("/api/v1/elections/" + electionId + "/polling-stations").with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].assignedVoterCount").value(5))
                .andExpect(jsonPath("$.data[1].assignedVoterCount").value(5));

        // Open election now that all stations have distinct officers
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/open")
                        .with(csrf()).with(user(adminPrincipal)))
                .andExpect(status().isOk());

        // 12 & 13 & 14. Officer A sees ONLY Station 1's 5 voters; Officer B sees ONLY Station 2's 5 voters; cross-station rejected
        mockMvc.perform(get("/api/v1/voting/stations/" + station1Id + "/voters").with(user(officerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAssigned").value(5))
                .andExpect(jsonPath("$.data.voters.length()").value(5))
                .andExpect(content().string(containsString("V-001")))
                .andExpect(content().string(not(containsString("S-010"))));

        mockMvc.perform(get("/api/v1/voting/stations/" + station2Id + "/voters").with(user(otherOfficerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAssigned").value(5))
                .andExpect(jsonPath("$.data.voters.length()").value(5))
                .andExpect(content().string(containsString("S-010")))
                .andExpect(content().string(not(containsString("V-001"))));

        mockMvc.perform(get("/api/v1/voting/stations/" + station2Id + "/voters").with(user(officerPrincipal)))
                .andExpect(status().isForbidden());

        // Officer A CANNOT process a voter assigned to Station 2 (S-006)
        mockMvc.perform(post("/api/v1/voting/authorize")
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, station1Id, "S-006", signDummyValidationPayload("S-006")))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("WRONG_POLLING_STATION"));

        // 15. Reassign unvoted voter V-003 (index 2) from Station 1 to Station 2 with explicit confirmation
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(
                                station2Id, List.of(verifiedVoter3.getId()), true))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/voting/stations/" + station1Id + "/voters").with(user(officerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAssigned").value(4));
        mockMvc.perform(get("/api/v1/voting/stations/" + station2Id + "/voters").with(user(otherOfficerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAssigned").value(6));

        // 17. Voter V-001 votes at Station 1 through Officer A's session
        MockHttpSession officerASession = new MockHttpSession();
        String station1V1Challenge = requestVotingChallenge(officerASession, officerPrincipal, electionId, station1Id, "V-001");
        MvcResult v1Auth = mockMvc.perform(post("/api/v1/voting/authorize")
                        .session(officerASession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthorizeVotingRequest(
                                electionId, station1Id, "V-001",
                                authenticators.get("V-001").signAssertion(station1V1Challenge)))))
                .andExpect(status().isOk()).andReturn();
        String v1Token = objectMapper.readTree(v1Auth.getResponse().getContentAsString()).path("data").path("authorizationToken").asText();

        mockMvc.perform(post("/api/v1/voting/ballots")
                        .session(officerASession)
                        .with(csrf()).with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SubmitBallotRequest(
                                electionId, station1Id, v1Token, cand1Id))))
                .andExpect(status().isCreated());

        // Station 1 voter roll now shows 4 assigned, 1 voted, 3 remaining
        mockMvc.perform(get("/api/v1/voting/stations/" + station1Id + "/voters").with(user(officerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAssigned").value(4))
                .andExpect(jsonPath("$.data.votedCount").value(1))
                .andExpect(jsonPath("$.data.remainingCount").value(3));

        // 16. Attempt to reassign already-voted V-001 to Station 2 -> 409 ALREADY_VOTED
        mockMvc.perform(post("/api/v1/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(csrf()).with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StationVoterAssignRequest(
                                station2Id, List.of(verifiedVoter1.getId()), true))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ALREADY_VOTED"));

        // 18. Admin election detail page and booth page render cleanly
        mockMvc.perform(get("/admin/elections/" + electionId).with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Manual Voter Distribution Across Polling Stations")))
                .andExpect(content().string(containsString("ST-01")))
                .andExpect(content().string(containsString("ST-02")));

        mockMvc.perform(get("/booth").with(user(officerPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ST-01")))
                .andExpect(content().string(not(containsString("Assigned Voters at This Polling Station"))))
                .andExpect(content().string(not(containsString("My Assigned Polling Stations"))))
                .andExpect(content().string(not(containsString("V-001"))));
    }
}
