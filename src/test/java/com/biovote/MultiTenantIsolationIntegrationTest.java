package com.biovote;

import com.biovote.audit.repository.AuditLogRepository;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.candidate.entity.Candidate;
import com.biovote.candidate.entity.CandidateStatus;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.common.util.TokenHashUtil;
import com.biovote.election.entity.Election;
import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.entity.ResultVisibility;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.entity.ElectionEligibility;
import com.biovote.eligibility.entity.EligibilityStatus;
import com.biovote.eligibility.entity.EntitlementStatus;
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
import com.biovote.voting.entity.Ballot;
import com.biovote.voting.entity.BallotStatus;
import com.biovote.voting.repository.BallotRepository;
import com.biovote.voting.repository.VotingAuthorizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MultiTenantIsolationIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMembershipRepository membershipRepository;
    @Autowired private OrganizationAdminAssignmentRepository adminAssignmentRepository;
    @Autowired private OrganizationSettingsRepository settingsRepository;
    @Autowired private OrganizationApplicationRepository applicationRepository;
    @Autowired private OrganizationApplicationDocumentRepository documentRepository;
    @Autowired private OrganizationApplicationReviewRepository reviewRepository;
    @Autowired private VoterProfileRepository voterProfileRepository;
    @Autowired private BiometricCredentialRepository biometricRepository;
    @Autowired private com.biovote.biometric.repository.WebAuthnChallengeRepository webAuthnChallengeRepository;
    @Autowired private com.biovote.biometric.repository.WebAuthnCredentialRepository webAuthnCredentialRepository;
    @Autowired private ElectionRepository electionRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private ElectionEligibilityRepository eligibilityRepository;
    @Autowired private VotingAuthorizationRepository authorizationRepository;
    @Autowired private BallotRepository ballotRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Organization orgA;
    private Organization orgB;
    private BioVoteUserPrincipal adminAPrincipal;
    private BioVoteUserPrincipal voterAPrincipal;
    private VoterProfile voterBProfile;
    private Election orgAPrivatePublished;
    private Election orgBPrivatePublished;
    private Election orgBPublicPublished;
    private Election orgBUnpublished;

    @BeforeEach
    void setUpTenants() {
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

        orgA = organizationRepository.save(new Organization(
                "Organization Alpha", OrganizationType.COLLEGE, "", "", "alpha@edu", OrganizationStatus.ACTIVE));
        orgB = organizationRepository.save(new Organization(
                "Organization Beta", OrganizationType.UNIVERSITY, "", "", "beta@edu", OrganizationStatus.ACTIVE));

        User adminA = userRepository.save(new User("Admin A", "adminA@alpha.edu", passwordEncoder.encode("Pass@123"), null, Role.ELECTION_ADMIN, AccountStatus.ACTIVE));
        membershipRepository.save(new OrganizationMembership(adminA, orgA, "A-ADM", "Admin", "Officer", MembershipStatus.ACTIVE));
        adminAPrincipal = new BioVoteUserPrincipal(adminA.getId(), adminA.getFullName(), adminA.getEmail(), "x", Role.ELECTION_ADMIN, AccountStatus.ACTIVE, orgA.getId(), orgA.getName(), "A-ADM");

        User adminB = userRepository.save(new User("Admin B", "adminB@beta.edu", passwordEncoder.encode("Pass@123"), null, Role.ELECTION_ADMIN, AccountStatus.ACTIVE));
        membershipRepository.save(new OrganizationMembership(adminB, orgB, "B-ADM", "Admin", "Officer", MembershipStatus.ACTIVE));

        User voterA = userRepository.save(new User("Voter A", "voterA@alpha.edu", passwordEncoder.encode("Pass@123"), null, Role.VOTER, AccountStatus.ACTIVE));
        membershipRepository.save(new OrganizationMembership(voterA, orgA, "A-001", "CSE", "Student", MembershipStatus.ACTIVE));
        VoterProfile vpA = voterProfileRepository.save(new VoterProfile(voterA, VerificationStatus.VERIFIED, ""));
        voterAPrincipal = new BioVoteUserPrincipal(voterA.getId(), voterA.getFullName(), voterA.getEmail(), "x", Role.VOTER, AccountStatus.ACTIVE, orgA.getId(), orgA.getName(), "A-001");

        User voterB = userRepository.save(new User("Voter B", "voterB@beta.edu", passwordEncoder.encode("Pass@123"), null, Role.VOTER, AccountStatus.ACTIVE));
        membershipRepository.save(new OrganizationMembership(voterB, orgB, "B-001", "ECE", "Student", MembershipStatus.ACTIVE));
        voterBProfile = voterProfileRepository.save(new VoterProfile(voterB, VerificationStatus.VERIFIED, ""));

        Instant now = Instant.now();

        orgAPrivatePublished = createPublishedElection(orgA, adminA, vpA, "Alpha Private Council", ResultVisibility.PRIVATE, ElectionStatus.RESULTS_PUBLISHED);
        orgBPrivatePublished = createPublishedElection(orgB, adminB, voterBProfile, "Beta Confidential Election", ResultVisibility.PRIVATE, ElectionStatus.RESULTS_PUBLISHED);
        orgBPublicPublished = createPublishedElection(orgB, adminB, voterBProfile, "Beta Public Showcase", ResultVisibility.PUBLIC, ElectionStatus.RESULTS_PUBLISHED);
        orgBUnpublished = createPublishedElection(orgB, adminB, voterBProfile, "Beta Closed Unpublished", ResultVisibility.PUBLIC, ElectionStatus.CLOSED);
    }

    private Election createPublishedElection(Organization org, User creator, VoterProfile eligibleVoter,
                                             String title, ResultVisibility visibility, ElectionStatus status) {
        Instant now = Instant.now();
        Election e = new Election(org, title, "Description", ElectionCategory.STUDENT_COUNCIL,
                now.minus(3, ChronoUnit.DAYS), now.minus(1, ChronoUnit.DAYS), status, creator);
        e.setResultVisibility(visibility);
        e.setOpenedAt(now.minus(3, ChronoUnit.DAYS));
        e.setClosedAt(now.minus(1, ChronoUnit.DAYS));
        if (status == ElectionStatus.RESULTS_PUBLISHED) {
            e.setResultsPublishedAt(now.minus(12, ChronoUnit.HOURS));
        }
        e = electionRepository.save(e);

        Candidate c1 = candidateRepository.save(new Candidate(e, title + " Cand 1", null, "Dept", "", null, CandidateStatus.ACTIVE));
        candidateRepository.save(new Candidate(e, title + " Cand 2", null, "Dept", "", null, CandidateStatus.ACTIVE));
        eligibilityRepository.save(new ElectionEligibility(e, eligibleVoter, EligibilityStatus.ELIGIBLE, EntitlementStatus.CONSUMED, creator));
        ballotRepository.save(new Ballot(e, c1, TokenHashUtil.generateReceiptCode(), now.minus(2, ChronoUnit.DAYS), BallotStatus.VALID));
        return e;
    }

    @Test
    void enforcesStrictCrossOrganizationIsolationAndVisibilityPolicies() throws Exception {
        // 1. Org A Admin cannot access Org B's elections, candidates, voters, or private results
        mockMvc.perform(get("/api/v1/elections/" + orgBPrivatePublished.getId()).with(user(adminAPrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/elections/" + orgBPrivatePublished.getId()).with(user(adminAPrincipal)))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("FORBIDDEN_OPERATION")));

        mockMvc.perform(get("/api/v1/admin/voters/" + voterBProfile.getId()).with(user(adminAPrincipal)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/elections/" + orgBPrivatePublished.getId() + "/candidates")
                        .with(csrf()).with(user(adminAPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Intruder\",\"department\":\"CSE\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/elections/" + orgBPrivatePublished.getId() + "/results").with(user(adminAPrincipal)))
                .andExpect(status().isForbidden());

        // Substituting ?organizationId=orgB parameter does not leak Org B elections
        mockMvc.perform(get("/api/v1/elections?organizationId=" + orgB.getId()).with(user(adminAPrincipal)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Beta Confidential Election"))));

        // 2. Org A Voter cannot access Org B's private results or election details
        mockMvc.perform(get("/api/v1/elections/" + orgBPrivatePublished.getId() + "/results").with(user(voterAPrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/elections/" + orgBPrivatePublished.getId()).with(user(voterAPrincipal)))
                .andExpect(status().isForbidden());

        // Org A Voter CAN access their own eligible PRIVATE election results
        mockMvc.perform(get("/api/v1/elections/" + orgAPrivatePublished.getId() + "/results").with(user(voterAPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.electionTitle").value("Alpha Private Council"));

        // 3. Unauthenticated visitor cannot view PRIVATE or UNPUBLISHED results or enumerate them on /results
        mockMvc.perform(get("/api/v1/elections/" + orgBPrivatePublished.getId() + "/results"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/elections/" + orgBUnpublished.getId() + "/results"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/results"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Beta Confidential Election"))))
                .andExpect(content().string(containsString("Beta Public Showcase")));

        // 4. Explicit PUBLIC published results ARE accessible without voter identity leakage
        mockMvc.perform(get("/api/v1/elections/" + orgBPublicPublished.getId() + "/results"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.electionTitle").value("Beta Public Showcase"))
                .andExpect(jsonPath("$.data.totalValidBallots").value(1))
                .andExpect(content().string(not(containsString("voterB@beta.edu"))));
    }
}
