package com.biovote;

import com.biovote.audit.repository.AuditLogRepository;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.repository.WebAuthnChallengeRepository;
import com.biovote.biometric.repository.WebAuthnCredentialRepository;
import com.biovote.biometric.service.BiometricService;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.config.DataSeeder;
import com.biovote.config.SystemSettingRepository;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.repository.OrganizationAdminAssignmentRepository;
import com.biovote.organization.repository.OrganizationApplicationDocumentRepository;
import com.biovote.organization.repository.OrganizationApplicationRepository;
import com.biovote.organization.repository.OrganizationApplicationReviewRepository;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.organization.repository.OrganizationRepository;
import com.biovote.organization.repository.OrganizationSettingsRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.repository.BallotRepository;
import com.biovote.voting.repository.VotingAuthorizationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "biovote.seed.enabled=true")
class WebUiSmokeIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DataSeeder dataSeeder;
    @Autowired private SystemSettingRepository settingRepository;
    @Autowired private BallotRepository ballotRepository;
    @Autowired private VotingAuthorizationRepository authorizationRepository;
    @Autowired private ElectionEligibilityRepository eligibilityRepository;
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

    @Test
    void cleanBootstrapHasOnlySuperAdminAndPublicAndSuperAdminPagesRender() throws Exception {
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
        reviewRepository.deleteAll();
        documentRepository.deleteAll();
        applicationRepository.deleteAll();
        adminAssignmentRepository.deleteAll();
        settingsRepository.deleteAll();
        membershipRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
        organizationRepository.deleteAll();

        // DataSeeder only creates Super Admin and NEVER creates BCET or test data
        dataSeeder.run();
        dataSeeder.run();

        assertThat(userRepository.count()).isEqualTo(1);
        assertThat(organizationRepository.count()).isZero();
        assertThat(electionRepository.count()).isZero();

        var superAdmin = userRepository.findByEmailIgnoreCase("superadmin@biovote.edu").orElseThrow();
        var superPrincipal = new BioVoteUserPrincipal(
                superAdmin.getId(), superAdmin.getFullName(), superAdmin.getEmail(), "x",
                Role.SUPER_ADMIN, AccountStatus.ACTIVE, null, null, null);

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Register Your Organization")));

        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/register")).andExpect(status().isOk());
        mockMvc.perform(get("/register-organization")).andExpect(status().isOk());
        mockMvc.perform(get("/results")).andExpect(status().isOk());
        mockMvc.perform(get("/super-admin").with(user(superPrincipal))).andExpect(status().isOk());
        mockMvc.perform(get("/admin/audit-logs").with(user(superPrincipal))).andExpect(status().isOk());
    }
}
