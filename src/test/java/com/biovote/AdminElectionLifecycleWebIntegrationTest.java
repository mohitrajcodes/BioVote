package com.biovote;

import com.biovote.audit.repository.AuditLogRepository;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.repository.WebAuthnChallengeRepository;
import com.biovote.biometric.repository.WebAuthnCredentialRepository;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.entity.ResultVisibility;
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
import com.biovote.organization.repository.OrganizationAdminAssignmentRepository;
import com.biovote.organization.repository.OrganizationApplicationDocumentRepository;
import com.biovote.organization.repository.OrganizationApplicationRepository;
import com.biovote.organization.repository.OrganizationApplicationReviewRepository;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.organization.repository.OrganizationRepository;
import com.biovote.organization.repository.OrganizationSettingsRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.repository.BallotRepository;
import com.biovote.voting.repository.PollingStationRepository;
import com.biovote.voting.repository.VotingAuthorizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminElectionLifecycleWebIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private BallotRepository ballotRepository;
    @Autowired private VotingAuthorizationRepository authorizationRepository;
    @Autowired private ElectionEligibilityRepository eligibilityRepository;
    @Autowired private PollingStationRepository pollingStationRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private ElectionRepository electionRepository;
    @Autowired private BiometricCredentialRepository biometricRepository;
    @Autowired private VoterProfileRepository voterProfileRepository;
    @Autowired private WebAuthnChallengeRepository webAuthnChallengeRepository;
    @Autowired private WebAuthnCredentialRepository webAuthnCredentialRepository;
    @Autowired private OrganizationApplicationReviewRepository reviewRepository;
    @Autowired private OrganizationApplicationDocumentRepository documentRepository;
    @Autowired private OrganizationApplicationRepository applicationRepository;
    @Autowired private OrganizationAdminAssignmentRepository adminAssignmentRepository;
    @Autowired private OrganizationSettingsRepository settingsRepository;
    @Autowired private OrganizationMembershipRepository membershipRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private UserRepository userRepository;

    private Organization org;
    private User adminUser;
    private User officerUser;
    private VoterProfile verifiedVoter;
    private BioVoteUserPrincipal adminPrincipal;

    @BeforeEach
    void cleanAndSeed() {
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
        reviewRepository.deleteAll();
        documentRepository.deleteAll();
        applicationRepository.deleteAll();
        adminAssignmentRepository.deleteAll();
        settingsRepository.deleteAll();
        membershipRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
        organizationRepository.deleteAll();

        org = organizationRepository.save(new Organization(
                "Bengal College of Engineering",
                OrganizationType.EDUCATIONAL_INSTITUTION,
                "Engineering College",
                "Durgapur, India",
                "admin@bcet.edu",
                OrganizationStatus.ACTIVE
        ));

        adminUser = userRepository.save(new User(
                "Org Admin",
                "orgadmin@bcet.edu",
                passwordEncoder.encode("InitialAdmin@123"),
                null,
                Role.ELECTION_ADMIN,
                AccountStatus.ACTIVE
        ));
        membershipRepository.save(new OrganizationMembership(
                adminUser, org, "ADMIN-01", "Administration", "Coordinator", MembershipStatus.ACTIVE
        ));
        adminPrincipal = new BioVoteUserPrincipal(
                adminUser.getId(), adminUser.getFullName(), adminUser.getEmail(), adminUser.getPasswordHash(),
                Role.ELECTION_ADMIN, AccountStatus.ACTIVE, org.getId(), org.getName(), "ADMIN-01");

        officerUser = userRepository.save(new User(
                "Booth Officer",
                "officer@bcet.edu",
                passwordEncoder.encode("Officer@123"),
                null,
                Role.POLLING_OFFICER,
                AccountStatus.ACTIVE
        ));
        membershipRepository.save(new OrganizationMembership(
                officerUser, org, "PO-01", "CSE", "Polling Officer", MembershipStatus.ACTIVE
        ));

        User voterUser = userRepository.save(new User(
                "Student Voter",
                "voter@bcet.edu",
                passwordEncoder.encode("Voter@123"),
                null,
                Role.VOTER,
                AccountStatus.ACTIVE
        ));
        membershipRepository.save(new OrganizationMembership(
                voterUser, org, "CSE-001", "CSE", "Student", MembershipStatus.ACTIVE
        ));
        verifiedVoter = voterProfileRepository.save(new VoterProfile(voterUser, VerificationStatus.VERIFIED, "Verified"));
    }

    @Test
    void fullAdminElectionWebFlowWithClientTimezoneAndAccountPasswordChange() throws Exception {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        String istStart = Instant.now().minus(5, ChronoUnit.MINUTES).atZone(ist).format(fmt);
        String istEnd = Instant.now().plus(2, ChronoUnit.DAYS).atZone(ist).format(fmt);

        // 1. Create election using browser local timezone (Asia/Kolkata)
        MvcResult createRes = mockMvc.perform(post("/admin/elections")
                        .with(user(adminPrincipal))
                        .with(csrf())
                        .param("title", "DUSU Web Test Election")
                        .param("category", ElectionCategory.UNION_REPRESENTATIVE.name())
                        .param("resultVisibility", ResultVisibility.ORGANIZATION_MEMBERS.name())
                        .param("startTime", istStart)
                        .param("endTime", istEnd)
                        .param("timeZone", "Asia/Kolkata")
                        .param("utcOffsetMinutes", "330")
                        .param("description", "Full web flow check"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"))
                .andReturn();

        String redirectLocation = createRes.getResponse().getRedirectedUrl();
        assertThat(redirectLocation).startsWith("/admin/elections/");
        long electionId = Long.parseLong(redirectLocation.substring("/admin/elections/".length()));

        // Verify detail page includes data-utc-instant attribute for browser localization
        mockMvc.perform(get("/admin/elections/" + electionId).with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-utc-instant=")));

        // 2. Update election details with IST timezone
        mockMvc.perform(post("/admin/elections/" + electionId + "/update")
                        .with(user(adminPrincipal))
                        .with(csrf())
                        .param("title", "DUSU Updated Election")
                        .param("category", ElectionCategory.UNION_REPRESENTATIVE.name())
                        .param("resultVisibility", ResultVisibility.PUBLIC.name())
                        .param("startTime", istStart)
                        .param("endTime", istEnd)
                        .param("timeZone", "Asia/Kolkata")
                        .param("utcOffsetMinutes", "330")
                        .param("description", "Updated description"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        // 3. Add 2 candidates
        mockMvc.perform(post("/admin/elections/" + electionId + "/candidates")
                        .with(user(adminPrincipal)).with(csrf())
                        .param("name", "Candidate Alpha"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        mockMvc.perform(post("/admin/elections/" + electionId + "/candidates")
                        .with(user(adminPrincipal)).with(csrf())
                        .param("name", "Candidate Beta"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        // 4. Assign eligible voter
        mockMvc.perform(post("/admin/elections/" + electionId + "/eligibility")
                        .with(user(adminPrincipal)).with(csrf())
                        .param("voterIds", String.valueOf(verifiedVoter.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        // 5. Create polling station with assigned officer
        mockMvc.perform(post("/admin/elections/" + electionId + "/polling-stations")
                        .with(user(adminPrincipal)).with(csrf())
                        .param("stationCode", "BOOTH-1")
                        .param("stationName", "Main Hall")
                        .param("assignedOfficerId", String.valueOf(officerUser.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        long stationId = pollingStationRepository.findByElectionIdWithDetails(electionId).get(0).getId();

        // 6. Assign voter to polling station
        mockMvc.perform(post("/admin/elections/" + electionId + "/polling-stations/assign-voters")
                        .with(user(adminPrincipal)).with(csrf())
                        .param("pollingStationId", String.valueOf(stationId))
                        .param("voterIds", String.valueOf(verifiedVoter.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        // 7. Schedule and Open election — succeeds because IST startTime converted properly to UTC past!
        mockMvc.perform(post("/admin/elections/" + electionId + "/schedule")
                        .with(user(adminPrincipal)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        mockMvc.perform(post("/admin/elections/" + electionId + "/open")
                        .with(user(adminPrincipal)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertThat(electionRepository.findById(electionId).orElseThrow().getStatus()).isEqualTo(ElectionStatus.OPEN);

        // 8. Close and Publish election results
        mockMvc.perform(post("/admin/elections/" + electionId + "/close")
                        .with(user(adminPrincipal)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        mockMvc.perform(post("/admin/elections/" + electionId + "/publish")
                        .with(user(adminPrincipal)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertThat(electionRepository.findById(electionId).orElseThrow().getStatus()).isEqualTo(ElectionStatus.RESULTS_PUBLISHED);

        // 9. Password rotation form renders & updates password cleanly
        mockMvc.perform(get("/account/password").with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Account Password Settings")));

        mockMvc.perform(post("/account/password")
                        .with(user(adminPrincipal)).with(csrf())
                        .param("currentPassword", "InitialAdmin@123")
                        .param("newPassword", "RotatedAdmin@456")
                        .param("confirmPassword", "RotatedAdmin@456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account/password"))
                .andExpect(flash().attributeExists("successMessage"));

        User updatedAdmin = userRepository.findById(adminUser.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("RotatedAdmin@456", updatedAdmin.getPasswordHash())).isTrue();
    }
}
