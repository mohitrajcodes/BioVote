package com.biovote;

import com.biovote.audit.repository.AuditLogRepository;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.repository.WebAuthnChallengeRepository;
import com.biovote.biometric.repository.WebAuthnCredentialRepository;
import com.biovote.candidate.repository.CandidateRepository;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.eligibility.repository.ElectionEligibilityRepository;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.dto.ManualVerificationRequest;
import com.biovote.organization.dto.OrganizationApplicationRequest;
import com.biovote.organization.entity.ApplicationStatus;
import com.biovote.organization.entity.OrganizationType;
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
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrganizationOnboardingIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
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
    @Autowired private WebAuthnChallengeRepository webAuthnChallengeRepository;
    @Autowired private WebAuthnCredentialRepository webAuthnCredentialRepository;
    @Autowired private ElectionRepository electionRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private ElectionEligibilityRepository eligibilityRepository;
    @Autowired private VotingAuthorizationRepository authorizationRepository;
    @Autowired private BallotRepository ballotRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User superAdmin;
    private BioVoteUserPrincipal superPrincipal;

    @BeforeEach
    void cleanDb() {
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

        superAdmin = userRepository.save(new User(
                "Platform Super Administrator",
                "superadmin@biovote.edu",
                passwordEncoder.encode("SuperAdmin@2026"),
                null,
                Role.SUPER_ADMIN,
                AccountStatus.ACTIVE
        ));
        superPrincipal = new BioVoteUserPrincipal(
                superAdmin.getId(), superAdmin.getFullName(), superAdmin.getEmail(), "x",
                Role.SUPER_ADMIN, AccountStatus.ACTIVE, null, null, null
        );
    }

    private MockMultipartFile validPdf(String fieldName) {
        byte[] pdfBytes = "%PDF-1.4\n%BioVoteTestDocument\n".getBytes(StandardCharsets.UTF_8);
        return new MockMultipartFile(fieldName, "authorization.pdf", "application/pdf", pdfBytes);
    }

    private OrganizationApplicationRequest validOrgReq(String name, String repEmail) {
        return new OrganizationApplicationRequest(
                name,
                OrganizationType.EDUCATIONAL_INSTITUTION,
                "AICTE-BCET-991",
                "https://bcet.edu.in",
                "office@bcet.edu.in",
                "+91-343-2500001",
                "India",
                "West Bengal",
                "Durgapur",
                "Bidhannagar, Durgapur",
                "Engineering college",
                "Dr. Anirban Sen",
                "Principal",
                repEmail,
                "+91-90000-11111",
                "EMP-BCET-01",
                "Principal & Head of Institution",
                "Authorized by Governing Body resolution 2026-04.",
                "AdminPass@2026",
                "AdminPass@2026"
        );
    }

    @Test
    void invalidApplicationsAndSpoofedUploadsAreRejected() throws Exception {
        var reqJson = new MockMultipartFile(
                "application", "", MediaType.APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(validOrgReq("BCET", "rep1@bcet.edu.in"))
        );
        // Spoofed executable disguised with .pdf extension
        var fakePdf = new MockMultipartFile(
                "files", "malware.pdf", "application/pdf",
                "MZ\u0090\u0000NotAPdf".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/organization-applications")
                        .file(reqJson)
                        .file(fakePdf)
                        .param("documentTypes", "AUTHORIZATION_LETTER")
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILE_SIGNATURE"));

        // Missing supporting documents rejected
        mockMvc.perform(multipart("/api/v1/organization-applications")
                        .file(reqJson)
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SUPPORTING_DOCUMENT_REQUIRED"));

        // Missing required fields rejected
        var missingFields = new OrganizationApplicationRequest(
                "", OrganizationType.UNIVERSITY, "", "", "not-an-email", "",
                "", "", "", "", "", "", "", "bad-email", "", "", "", "", "123", "123"
        );
        var invalidJson = new MockMultipartFile(
                "application", "", MediaType.APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(missingFields)
        );
        mockMvc.perform(multipart("/api/v1/organization-applications")
                        .file(invalidJson)
                        .file(validPdf("files"))
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        assertThat(organizationRepository.count()).isZero();
    }

    @Test
    void fullManualVerificationApprovalAndDuplicateRejectionLifecycle() throws Exception {
        // 1. Submit valid organization application -> PENDING, no org created, applicant has Role.APPLICANT
        var reqJson = new MockMultipartFile(
                "application", "", MediaType.APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(validOrgReq("Bengal College of Engineering and Technology", "principal@bcet.edu.in"))
        );
        MvcResult submitRes = mockMvc.perform(multipart("/api/v1/organization-applications")
                        .file(reqJson)
                        .file(validPdf("files"))
                        .param("documentTypes", "AUTHORIZATION_LETTER")
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.approvedOrganizationId").isEmpty())
                .andReturn();

        Long appId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        Long docId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("documents").get(0).path("id").asLong();

        assertThat(organizationRepository.count()).isZero();

        User applicant = userRepository.findByEmailIgnoreCase("principal@bcet.edu.in").orElseThrow();
        assertThat(applicant.getRole()).isEqualTo(Role.APPLICANT);
        var applicantPrincipal = new BioVoteUserPrincipal(
                applicant.getId(), applicant.getFullName(), applicant.getEmail(), "x",
                Role.APPLICANT, AccountStatus.ACTIVE, null, null, null
        );

        // Applicant cannot access /admin or approve their own application
        mockMvc.perform(get("/api/v1/admin/voters").with(user(applicantPrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/super-admin/organization-applications/" + appId + "/approve")
                        .with(csrf())
                        .with(user(applicantPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ManualVerificationRequest(
                                true, true, true, true, true, "Self", "", null, null))))
                .andExpect(status().isForbidden());

        // 2. Super Admin inspects application and downloads document securely
        mockMvc.perform(get("/api/v1/super-admin/organization-applications").with(user(superPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].organizationName").value("Bengal College of Engineering and Technology"));

        mockMvc.perform(get("/api/v1/organization-applications/" + appId + "/documents/" + docId)
                        .with(user(superPrincipal)))
                .andExpect(status().isOk());

        // 3. Super Admin requests additional info -> NEEDS_MORE_INFORMATION
        mockMvc.perform(post("/api/v1/super-admin/organization-applications/" + appId + "/request-info")
                        .with(csrf())
                        .with(user(superPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ManualVerificationRequest(
                                true, false, true, false, true, "Registry lookup",
                                "Need registrar callback confirmation", "Please attach AICTE affiliation certificate", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NEEDS_MORE_INFORMATION"));

        // Applicant responds -> UNDER_REVIEW
        mockMvc.perform(multipart("/api/v1/organization-applications/my/" + appId + "/respond")
                        .file(validPdf("files"))
                        .param("notes", "Uploaded affiliation proof")
                        .param("documentTypes", "REGISTRATION_CERTIFICATE")
                        .with(csrf())
                        .with(user(applicantPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UNDER_REVIEW"));

        // 4. Incomplete manual verification checklist CANNOT approve
        mockMvc.perform(post("/api/v1/super-admin/organization-applications/" + appId + "/approve")
                        .with(csrf())
                        .with(user(superPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ManualVerificationRequest(
                                true, false, true, true, true, "Called office", "Incomplete", null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INCOMPLETE_VERIFICATION_CHECKLIST"));

        // 5. Complete manual verification -> APPROVED, org created, applicant promoted to ELECTION_ADMIN
        mockMvc.perform(post("/api/v1/super-admin/organization-applications/" + appId + "/approve")
                        .with(csrf())
                        .with(user(superPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ManualVerificationRequest(
                                true, true, true, true, true,
                                "Verified AICTE registry and confirmed via official BCET registrar phone",
                                "All checks verified manually", null, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.approvedOrganizationId").isNumber());

        assertThat(organizationRepository.count()).isEqualTo(1);
        User promotedAdmin = userRepository.findByEmailIgnoreCase("principal@bcet.edu.in").orElseThrow();
        assertThat(promotedAdmin.getRole()).isEqualTo(Role.ELECTION_ADMIN);
        assertThat(adminAssignmentRepository.findAll()).hasSize(1);

        // 6. Duplicate application is flagged AND rejection does not create an organization
        var dupJson = new MockMultipartFile(
                "application", "", MediaType.APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(validOrgReq("Bengal College of Engineering and Technology", "other@bcet.edu.in"))
        );
        MvcResult dupRes = mockMvc.perform(multipart("/api/v1/organization-applications")
                        .file(dupJson)
                        .file(validPdf("files"))
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.duplicateFlag").value(true))
                .andReturn();
        Long dupId = objectMapper.readTree(dupRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/super-admin/organization-applications/" + dupId + "/reject")
                        .with(csrf())
                        .with(user(superPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ManualVerificationRequest(
                                false, false, false, false, false, "Duplicate check",
                                "Duplicate of existing BCET org", null, "Duplicate organization registration"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        assertThat(organizationRepository.count()).isEqualTo(1);
        assertThat(applicationRepository.findById(dupId).orElseThrow().getApplicationStatus()).isEqualTo(ApplicationStatus.REJECTED);

        // 7. Existing Super Admin credentials still work
        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"superadmin@biovote.edu\",\"password\":\"SuperAdmin@2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("SUPER_ADMIN"));
    }

    @Test
    void webSuperAdminApprovalCsrfValidationConflictAndRoleEnforcement() throws Exception {
        // Submit pending application
        var reqJson = new MockMultipartFile(
                "application", "", MediaType.APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(validOrgReq("BCET Web Review", "webadmin@bcet.edu.in"))
        );
        MvcResult submitRes = mockMvc.perform(multipart("/api/v1/organization-applications")
                        .file(reqJson)
                        .file(validPdf("files"))
                        .param("documentTypes", "AUTHORIZATION_LETTER")
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andReturn();
        Long appId = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 1. Rendered review page MUST include hidden _csrf input on manualReviewForm
        mockMvc.perform(get("/super-admin/applications/" + appId).with(user(superPrincipal)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));

        // 2. Non-existent application returns 404
        mockMvc.perform(get("/api/v1/super-admin/organization-applications/999999").with(user(superPrincipal)))
                .andExpect(status().isNotFound());

        // 3. Ordinary applicant / voter cannot access Super Admin web approval endpoint (403)
        User applicant = userRepository.findByEmailIgnoreCase("webadmin@bcet.edu.in").orElseThrow();
        var applicantPrincipal = new BioVoteUserPrincipal(
                applicant.getId(), applicant.getFullName(), applicant.getEmail(), "x",
                Role.APPLICANT, AccountStatus.ACTIVE, null, null, null
        );
        mockMvc.perform(post("/super-admin/applications/" + appId + "/approve")
                        .with(csrf())
                        .with(user(applicantPrincipal))
                        .param("orgIdentityVerified", "true")
                        .param("officialContactConfirmed", "true")
                        .param("applicantIdentityReviewed", "true")
                        .param("applicantAuthorityConfirmed", "true")
                        .param("documentsReviewed", "true")
                        .param("verificationMethod", "Bypass attempt"))
                .andExpect(status().isForbidden());

        // 4. Web approval with incomplete checklist redirects with validation error (NOT 403)
        mockMvc.perform(post("/super-admin/applications/" + appId + "/approve")
                        .with(csrf())
                        .with(user(superPrincipal))
                        .param("orgIdentityVerified", "true")
                        .param("verificationMethod", "Partial check"))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attributeExists("errorMessage"));

        // 5. Web Mark Under Review & Request More Info work for Super Admin
        mockMvc.perform(post("/super-admin/applications/" + appId + "/under-review")
                        .with(csrf())
                        .with(user(superPrincipal))
                        .param("notes", "Starting manual verification"))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attributeExists("successMessage"));

        // 6. Web Approve & Activate Organization with complete checklist succeeds (302 + successMessage)
        mockMvc.perform(post("/super-admin/applications/" + appId + "/approve")
                        .with(csrf())
                        .with(user(superPrincipal))
                        .param("orgIdentityVerified", "true")
                        .param("officialContactConfirmed", "true")
                        .param("applicantIdentityReviewed", "true")
                        .param("applicantAuthorityConfirmed", "true")
                        .param("documentsReviewed", "true")
                        .param("verificationMethod", "Confirmed official phone & letter")
                        .param("notes", "Verified by Super Admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attributeExists("successMessage"));

        assertThat(organizationRepository.count()).isEqualTo(1);
        assertThat(adminAssignmentRepository.findAll()).hasSize(1);
        assertThat(auditLogRepository.findAll()).anyMatch(a -> "ORG_APPLICATION_APPROVED".equals(a.getAction()));

        // 7. Re-approving same application returns 409 Conflict via API and does NOT create duplicate org/admin
        mockMvc.perform(post("/api/v1/super-admin/organization-applications/" + appId + "/approve")
                        .with(csrf())
                        .with(user(superPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ManualVerificationRequest(
                                true, true, true, true, true, "Repeat", "Repeat", null, null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("APPLICATION_FINALIZED"));

        assertThat(organizationRepository.count()).isEqualTo(1);
        assertThat(adminAssignmentRepository.findAll()).hasSize(1);
    }
}
