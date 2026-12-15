package com.biovote;

import com.biovote.audit.repository.AuditLogRepository;
import com.biovote.biometric.WebAuthnTestHelper;
import com.biovote.biometric.dto.PasskeyRegistrationOptionsRequest;
import com.biovote.biometric.dto.PasskeyRevokeRequest;
import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.entity.WebAuthnCredentialStatus;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.repository.WebAuthnChallengeRepository;
import com.biovote.biometric.repository.WebAuthnCredentialRepository;
import com.biovote.biometric.service.BiometricService;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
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
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.repository.BallotRepository;
import com.biovote.voting.repository.VotingAuthorizationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthAndVoterLifecycleIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMembershipRepository membershipRepository;
    @Autowired private VoterProfileRepository voterProfileRepository;
    @Autowired private BiometricCredentialRepository biometricRepository;
    @Autowired private WebAuthnChallengeRepository webAuthnChallengeRepository;
    @Autowired private WebAuthnCredentialRepository webAuthnCredentialRepository;
    @Autowired private ElectionRepository electionRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private ElectionEligibilityRepository eligibilityRepository;
    @Autowired private VotingAuthorizationRepository authorizationRepository;
    @Autowired private BallotRepository ballotRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private BiometricService biometricService;
    @Autowired private com.biovote.config.SystemSettingRepository settingRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Organization bcet;
    private User superAdmin;
    private User electionAdmin;
    private User pollingOfficer;

    @BeforeEach
    void cleanAndSetupBase() {
        settingRepository.findById(BiometricService.ACTIVE_PROVIDER_KEY).ifPresent(s -> {
            s.setSettingValue("WEBAUTHN_PASSKEY");
            s.setUpdatedBy(null);
            settingRepository.save(s);
        });
        ballotRepository.deleteAll();
        authorizationRepository.deleteAll();
        webAuthnChallengeRepository.deleteAll();
        webAuthnCredentialRepository.deleteAll();
        eligibilityRepository.deleteAll();
        candidateRepository.deleteAll();
        electionRepository.deleteAll();
        biometricRepository.deleteAll();
        voterProfileRepository.deleteAll();
        membershipRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
        organizationRepository.deleteAll();

        bcet = organizationRepository.save(new Organization(
                "Bengal College of Engineering and Technology (BCET)",
                OrganizationType.COLLEGE,
                "Test College",
                "Durgapur",
                "elections@bcet.edu",
                OrganizationStatus.ACTIVE
        ));

        superAdmin = userRepository.save(new User(
                "Super Admin", "super@biovote.edu", passwordEncoder.encode("Secret@123"), null,
                Role.SUPER_ADMIN, AccountStatus.ACTIVE
        ));
        electionAdmin = userRepository.save(new User(
                "Election Admin", "admin@bcet.edu", passwordEncoder.encode("Secret@123"), null,
                Role.ELECTION_ADMIN, AccountStatus.ACTIVE
        ));
        membershipRepository.save(new OrganizationMembership(
                electionAdmin, bcet, "ADM-01", "Admin", "Chief Officer", MembershipStatus.ACTIVE
        ));

        pollingOfficer = userRepository.save(new User(
                "Polling Officer", "officer@bcet.edu", passwordEncoder.encode("Secret@123"), null,
                Role.POLLING_OFFICER, AccountStatus.ACTIVE
        ));
        membershipRepository.save(new OrganizationMembership(
                pollingOfficer, bcet, "PO-01", "CSE", "Officer", MembershipStatus.ACTIVE
        ));
    }

    @Test
    void registrationDuplicateLoginAndRbacWorkEndToEnd() throws Exception {
        // 1. Successful voter registration (creates PENDING voter)
        var regPayload = Map.of(
                "fullName", "Aarav Sharma",
                "email", "aarav@bcet.edu",
                "password", "Password@123",
                "confirmPassword", "Password@123",
                "memberIdentifier", "BCET-CSE-100",
                "organizationId", bcet.getId(),
                "department", "CSE",
                "designation", "B.Tech CSE-A"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accountStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.verificationStatus").value("PENDING"));

        // 2a. Duplicate email rejection
        var dupEmail = Map.of(
                "fullName", "Other Student",
                "email", "aarav@bcet.edu",
                "password", "Password@123",
                "confirmPassword", "Password@123",
                "memberIdentifier", "BCET-CSE-101",
                "organizationId", bcet.getId(),
                "department", "CSE",
                "designation", "B.Tech CSE-A"
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupEmail)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_EMAIL"));

        // 2b. Duplicate member ID rejection in same organization
        var dupMemberId = Map.of(
                "fullName", "Another Student",
                "email", "another@bcet.edu",
                "password", "Password@123",
                "confirmPassword", "Password@123",
                "memberIdentifier", "BCET-CSE-100",
                "organizationId", bcet.getId(),
                "department", "CSE",
                "designation", "B.Tech CSE-A"
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupMemberId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_MEMBER_ID"));

        // 3. Successful login via API
        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "aarav@bcet.edu",
                                "password", "Password@123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("VOTER"));

        // 4. Role-based access restrictions
        var voterPrincipal = new com.biovote.security.service.BioVoteUserPrincipal(
                999L, "V", "v@bcet.edu", "x", Role.VOTER, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "X1");
        var officerPrincipal = new com.biovote.security.service.BioVoteUserPrincipal(
                pollingOfficer.getId(), pollingOfficer.getFullName(), pollingOfficer.getEmail(), "x",
                Role.POLLING_OFFICER, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "PO-01");
        var adminPrincipal = new com.biovote.security.service.BioVoteUserPrincipal(
                electionAdmin.getId(), electionAdmin.getFullName(), electionAdmin.getEmail(), "x",
                Role.ELECTION_ADMIN, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "ADM-01");

        // Voter cannot access admin endpoints
        mockMvc.perform(get("/api/v1/admin/voters").with(user(voterPrincipal)))
                .andExpect(status().isForbidden());

        // Polling officer cannot create elections or approve voters
        mockMvc.perform(get("/api/v1/admin/voters").with(user(officerPrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/elections")
                        .with(csrf())
                        .with(user(officerPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unauthorized\",\"category\":\"CLUB\",\"startTime\":\"2026-12-20T10:00:00Z\",\"endTime\":\"2026-12-21T10:00:00Z\"}"))
                .andExpect(status().isForbidden());

        // Election admin cannot access super-admin organization creation
        mockMvc.perform(post("/api/v1/organizations")
                        .with(csrf())
                        .with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Other Org\",\"organizationType\":\"COMPANY\",\"contactEmail\":\"a@b.c\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void approvalBiometricEnrollmentVerificationAndResetFlow() throws Exception {
        // Register voter
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Priya Sen",
                                "email", "priya@bcet.edu",
                                "password", "Password@123",
                                "confirmPassword", "Password@123",
                                "memberIdentifier", "BCET-CSE-200",
                                "organizationId", bcet.getId(),
                                "department", "CSE",
                                "designation", "B.Tech CSE-A"
                        ))))
                .andExpect(status().isCreated());

        User priyaUser = userRepository.findByEmailIgnoreCase("priya@bcet.edu").orElseThrow();
        var voterProfile = voterProfileRepository.findByUserId(priyaUser.getId()).orElseThrow();

        var priyaPrincipal = new com.biovote.security.service.BioVoteUserPrincipal(
                priyaUser.getId(), priyaUser.getFullName(), priyaUser.getEmail(), "x",
                Role.VOTER, AccountStatus.PENDING, bcet.getId(), bcet.getName(), "BCET-CSE-200");
        var adminPrincipal = new com.biovote.security.service.BioVoteUserPrincipal(
                electionAdmin.getId(), electionAdmin.getFullName(), electionAdmin.getEmail(), "x",
                Role.ELECTION_ADMIN, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "ADM-01");

        MockHttpSession priyaSession = new MockHttpSession();

        // Unverified voter cannot enroll a WebAuthn passkey
        mockMvc.perform(post("/api/v1/webauthn/register/options")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(priyaPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PasskeyRegistrationOptionsRequest("My Touch ID", "platform"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VOTER_NOT_VERIFIED"));

        // 5. Admin approval
        mockMvc.perform(patch("/api/v1/admin/voters/" + voterProfile.getId() + "/approve")
                        .with(csrf())
                        .with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"));

        var activePriyaPrincipal = new com.biovote.security.service.BioVoteUserPrincipal(
                priyaUser.getId(), priyaUser.getFullName(), priyaUser.getEmail(), "x",
                Role.VOTER, AccountStatus.ACTIVE, bcet.getId(), bcet.getName(), "BCET-CSE-200");

        // 9. Real cryptographic WebAuthn passkey registration
        MvcResult regOptRes = mockMvc.perform(post("/api/v1/webauthn/register/options")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(activePriyaPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PasskeyRegistrationOptionsRequest("MacBook Touch ID", "platform"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.challenge").isNotEmpty())
                .andExpect(jsonPath("$.data.authenticatorSelection.userVerification").value("required"))
                .andReturn();
        var regOptJson = objectMapper.readTree(regOptRes.getResponse().getContentAsString()).path("data");
        String regChallenge = regOptJson.path("challenge").asText();
        String userHandle = regOptJson.path("user").path("id").asText();

        var authenticator1 = WebAuthnTestHelper.newAuthenticator("localhost", "http://localhost:8080", userHandle);
        var finishReq = authenticator1.createRegistrationResponse(regChallenge, "MacBook Touch ID");

        MvcResult regFinishRes = mockMvc.perform(post("/api/v1/webauthn/register/finish")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(activePriyaPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(finishReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.label").value("MacBook Touch ID"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn();
        Long passkey1RowId = objectMapper.readTree(regFinishRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Check persisted passkey in DB (public key present, no simulated secret/template)
        var savedCred = webAuthnCredentialRepository.findById(passkey1RowId).orElseThrow();
        assertThat(savedCred.getCosePublicKey()).isNotEmpty();
        assertThat(savedCred.getStatus()).isEqualTo(WebAuthnCredentialStatus.ACTIVE);

        // 10. Challenge cannot be reused / replayed for registration
        mockMvc.perform(post("/api/v1/webauthn/register/finish")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(activePriyaPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(finishReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("WEBAUTHN_CHALLENGE_REUSED"));

        // Register a second passkey (cross-device phone passkey) -> multi-passkey support
        MvcResult regOpt2Res = mockMvc.perform(post("/api/v1/webauthn/register/options")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(activePriyaPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PasskeyRegistrationOptionsRequest("iPhone Passkey", null))))
                .andExpect(status().isOk())
                .andReturn();
        String regChallenge2 = objectMapper.readTree(regOpt2Res.getResponse().getContentAsString())
                .path("data").path("challenge").asText();
        var authenticator2 = WebAuthnTestHelper.newAuthenticator("localhost", "http://localhost:8080", userHandle);
        MvcResult regFinish2Res = mockMvc.perform(post("/api/v1/webauthn/register/finish")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(activePriyaPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(authenticator2.createRegistrationResponse(regChallenge2, "iPhone Passkey"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long passkey2RowId = objectMapper.readTree(regFinish2Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 11. Passkey revocation requires reauthentication; succeeds with passkey assertion
        mockMvc.perform(post("/api/v1/webauthn/credentials/" + passkey2RowId + "/revoke")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(activePriyaPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PasskeyRevokeRequest(null, null, "Lost phone"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("REAUTHENTICATION_REQUIRED"));

        MvcResult manageOptRes = mockMvc.perform(post("/api/v1/webauthn/credentials/manage-options")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(activePriyaPrincipal)))
                .andExpect(status().isOk())
                .andReturn();
        String manageChallenge = objectMapper.readTree(manageOptRes.getResponse().getContentAsString())
                .path("data").path("challenge").asText();
        var manageAssertion = authenticator1.signAssertion(manageChallenge);

        mockMvc.perform(post("/api/v1/webauthn/credentials/" + passkey2RowId + "/revoke")
                        .session(priyaSession)
                        .with(csrf())
                        .with(user(activePriyaPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PasskeyRevokeRequest(null, manageAssertion, "Lost phone"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));

        // 12. Switching to USB_FINGERPRINT never silently falls back to WebAuthn or simulation
        biometricService.setActiveProvider(BiometricProviderType.USB_FINGERPRINT, superAdmin.getId(), superAdmin.getEmail());
        try {
            mockMvc.perform(post("/api/v1/webauthn/register/options")
                            .session(priyaSession)
                            .with(csrf())
                            .with(user(activePriyaPrincipal))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new PasskeyRegistrationOptionsRequest("Blocked", "platform"))))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.errorCode").value("BIOMETRIC_HARDWARE_UNAVAILABLE"));
        } finally {
            biometricService.setActiveProvider(BiometricProviderType.WEBAUTHN_PASSKEY, superAdmin.getId(), superAdmin.getEmail());
        }

        // 30. Audit logs record passkey registration/revocation cleanly without secrets
        var logs = auditLogRepository.findAll();
        assertThat(logs).isNotEmpty();
        assertThat(logs).anyMatch(l -> "PASSKEY_REGISTERED".equals(l.getAction()));
        assertThat(logs).anyMatch(l -> "PASSKEY_REVOKED".equals(l.getAction()));
    }
}
