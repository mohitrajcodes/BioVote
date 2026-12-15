package com.biovote.organization.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.DuplicateResourceException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.common.response.PageResponse;
import com.biovote.election.entity.ResultVisibility;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.dto.ApplicationDashboardStats;
import com.biovote.organization.dto.ManualVerificationRequest;
import com.biovote.organization.dto.OrganizationApplicationDetailResponse;
import com.biovote.organization.dto.OrganizationApplicationRequest;
import com.biovote.organization.dto.OrganizationApplicationSummaryResponse;
import com.biovote.organization.entity.ApplicationStatus;
import com.biovote.organization.entity.DocumentType;
import com.biovote.organization.entity.MembershipStatus;
import com.biovote.organization.entity.Organization;
import com.biovote.organization.entity.OrganizationAdminAssignment;
import com.biovote.organization.entity.OrganizationApplication;
import com.biovote.organization.entity.OrganizationApplicationDocument;
import com.biovote.organization.entity.OrganizationApplicationReview;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.entity.OrganizationSettings;
import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.entity.OrganizationVerificationStatus;
import com.biovote.organization.repository.OrganizationAdminAssignmentRepository;
import com.biovote.organization.repository.OrganizationApplicationDocumentRepository;
import com.biovote.organization.repository.OrganizationApplicationRepository;
import com.biovote.organization.repository.OrganizationApplicationReviewRepository;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.organization.repository.OrganizationRepository;
import com.biovote.organization.repository.OrganizationSettingsRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

@Service
public class OrganizationApplicationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String REF_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final OrganizationApplicationRepository applicationRepository;
    private final OrganizationApplicationDocumentRepository documentRepository;
    private final OrganizationApplicationReviewRepository reviewRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final OrganizationAdminAssignmentRepository adminAssignmentRepository;
    private final OrganizationSettingsRepository settingsRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final DocumentStorageService documentStorageService;
    private final AuditService auditService;

    public OrganizationApplicationService(OrganizationApplicationRepository applicationRepository,
                                          OrganizationApplicationDocumentRepository documentRepository,
                                          OrganizationApplicationReviewRepository reviewRepository,
                                          OrganizationRepository organizationRepository,
                                          OrganizationMembershipRepository membershipRepository,
                                          OrganizationAdminAssignmentRepository adminAssignmentRepository,
                                          OrganizationSettingsRepository settingsRepository,
                                          UserRepository userRepository,
                                          PasswordEncoder passwordEncoder,
                                          DocumentStorageService documentStorageService,
                                          AuditService auditService) {
        this.applicationRepository = applicationRepository;
        this.documentRepository = documentRepository;
        this.reviewRepository = reviewRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.adminAssignmentRepository = adminAssignmentRepository;
        this.settingsRepository = settingsRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.documentStorageService = documentStorageService;
        this.auditService = auditService;
    }

    @Transactional
    public OrganizationApplicationDetailResponse submitApplication(
            OrganizationApplicationRequest request,
            List<MultipartFile> files,
            List<DocumentType> documentTypes,
            BioVoteUserPrincipal currentPrincipal
    ) {
        List<MultipartFile> nonEmptyFiles = files == null ? List.of() : files.stream()
                .filter(f -> f != null && !f.isEmpty())
                .toList();
        if (nonEmptyFiles.isEmpty()) {
            throw new BusinessRuleException(
                    "At least one supporting authorization document (PDF, PNG, or JPG) is required: "
                            + request.organizationType().getDocumentRequirementHint(),
                    "SUPPORTING_DOCUMENT_REQUIRED"
            );
        }

        User applicantUser = resolveOrCreateApplicantUser(request, currentPrincipal);

        String orgName = request.organizationName().trim();
        String regId = request.registrationIdentifier() != null ? request.registrationIdentifier().trim() : "";
        String website = request.officialWebsite() != null ? request.officialWebsite().trim() : "";

        // Detect potential duplicates without auto-merging
        List<String> dupReasons = new ArrayList<>();
        List<Organization> matchingOrgs = organizationRepository.findMatchingOrganizations(
                orgName, regId.toLowerCase(), website.toLowerCase());
        if (!matchingOrgs.isEmpty()) {
            dupReasons.add("Matches existing registered organization(s): "
                    + matchingOrgs.stream().map(Organization::getName).reduce((a, b) -> a + ", " + b).orElse(""));
        }
        List<OrganizationApplication> matchingApps = applicationRepository.findPotentialDuplicates(
                -1L, orgName, regId.toLowerCase(), website.toLowerCase());
        if (!matchingApps.isEmpty()) {
            dupReasons.add("Matches active/pending application reference(s): "
                    + matchingApps.stream().map(OrganizationApplication::getApplicationReference).reduce((a, b) -> a + ", " + b).orElse(""));
        }

        String ref = generateUniqueReference();
        OrganizationApplication application = new OrganizationApplication(
                ref,
                applicantUser,
                orgName,
                request.organizationType(),
                regId.isEmpty() ? null : regId,
                website.isEmpty() ? null : website,
                request.officialEmail().trim().toLowerCase(),
                request.officialPhone().trim(),
                request.country().trim(),
                request.state().trim(),
                request.city().trim(),
                request.address().trim(),
                request.description() != null ? request.description().trim() : null,
                request.representativeName().trim(),
                request.representativeDesignation().trim(),
                request.representativeEmail().trim().toLowerCase(),
                request.representativePhone().trim(),
                request.representativeIdDetails() != null ? request.representativeIdDetails().trim() : null,
                request.relationshipToOrg().trim(),
                request.authorizationExplanation().trim()
        );
        if (!dupReasons.isEmpty()) {
            application.setDuplicateFlag(true);
            application.setDuplicateNotes(String.join(" | ", dupReasons));
        }

        OrganizationApplication savedApp = applicationRepository.save(application);
        List<OrganizationApplicationDocument> storedDocs = storeDocuments(savedApp, files, documentTypes, applicantUser);

        OrganizationApplicationReview initialReview = reviewRepository.save(new OrganizationApplicationReview(
                savedApp,
                applicantUser,
                null,
                ApplicationStatus.PENDING,
                false, false, false, false, false,
                "Applicant Submission",
                "Application submitted with " + storedDocs.size() + " supporting document(s)."
        ));

        auditService.record(
                applicantUser.getId(),
                null,
                applicantUser.getEmail(),
                "ORG_APPLICATION_SUBMITTED",
                "ORGANIZATION_APPLICATION",
                savedApp.getApplicationReference(),
                AuditOutcome.SUCCESS,
                "orgName=" + savedApp.getOrganizationName() + ",duplicateFlag=" + savedApp.isDuplicateFlag()
        );

        return OrganizationApplicationDetailResponse.from(savedApp, storedDocs, List.of(initialReview));
    }

    @Transactional(readOnly = true)
    public List<OrganizationApplicationSummaryResponse> getMyApplications(Long userId) {
        return applicationRepository.findByApplicantUserIdOrderBySubmittedAtDesc(userId).stream()
                .map(OrganizationApplicationSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrganizationApplicationDetailResponse getApplicationForApplicant(Long appId, Long userId) {
        OrganizationApplication app = findApplication(appId);
        if (app.getApplicantUser() == null || !app.getApplicantUser().getId().equals(userId)) {
            throw new UnauthorizedOperationException("You do not have permission to view this organization application");
        }
        return toDetailResponse(app);
    }

    @Transactional
    public OrganizationApplicationDetailResponse respondWithAdditionalInfo(
            Long appId,
            Long userId,
            String responseNotes,
            List<MultipartFile> files,
            List<DocumentType> documentTypes
    ) {
        OrganizationApplication app = findApplication(appId);
        if (app.getApplicantUser() == null || !app.getApplicantUser().getId().equals(userId)) {
            throw new UnauthorizedOperationException("You do not have permission to update this application");
        }
        if (app.getApplicationStatus().isFinalized()) {
            throw new BusinessRuleException("Finalized applications cannot be modified", "APPLICATION_FINALIZED");
        }

        List<MultipartFile> nonEmptyFiles = files == null ? List.of() : files.stream()
                .filter(f -> f != null && !f.isEmpty())
                .toList();
        if ((responseNotes == null || responseNotes.isBlank()) && nonEmptyFiles.isEmpty()) {
            throw new BusinessRuleException("Please provide an explanation or attach updated supporting documents", "EMPTY_RESPONSE");
        }

        ApplicationStatus previous = app.getApplicationStatus();
        if (responseNotes != null && !responseNotes.isBlank()) {
            app.setAuthorizationExplanation(app.getAuthorizationExplanation()
                    + "\n\n[Applicant Follow-Up]: " + responseNotes.trim());
        }
        if (previous == ApplicationStatus.NEEDS_MORE_INFORMATION) {
            app.setApplicationStatus(ApplicationStatus.UNDER_REVIEW);
        }
        OrganizationApplication saved = applicationRepository.save(app);

        List<OrganizationApplicationDocument> newDocs = storeDocuments(saved, files, documentTypes, app.getApplicantUser());
        reviewRepository.save(new OrganizationApplicationReview(
                saved,
                app.getApplicantUser(),
                previous,
                saved.getApplicationStatus(),
                false, false, false, false, false,
                "Applicant Follow-Up",
                "Applicant submitted additional details" + (newDocs.isEmpty() ? "." : " and " + newDocs.size() + " document(s).")
        ));

        auditService.record(userId, null, app.getApplicantUser().getEmail(), "ORG_APPLICATION_UPDATED_BY_APPLICANT",
                "ORGANIZATION_APPLICATION", app.getApplicationReference(), AuditOutcome.SUCCESS,
                "newDocs=" + newDocs.size());

        return toDetailResponse(saved);
    }

    @Transactional
    public void withdrawApplication(Long appId, Long userId) {
        OrganizationApplication app = findApplication(appId);
        if (app.getApplicantUser() == null || !app.getApplicantUser().getId().equals(userId)) {
            throw new UnauthorizedOperationException("You do not have permission to withdraw this application");
        }
        if (app.getApplicationStatus().isFinalized()) {
            throw new BusinessRuleException("This application is already finalized", "APPLICATION_FINALIZED");
        }
        ApplicationStatus previous = app.getApplicationStatus();
        app.setApplicationStatus(ApplicationStatus.WITHDRAWN);
        applicationRepository.save(app);

        reviewRepository.save(new OrganizationApplicationReview(
                app, app.getApplicantUser(), previous, ApplicationStatus.WITHDRAWN,
                false, false, false, false, false,
                "Applicant Withdrawal", "Withdrawn by applicant"
        ));

        auditService.record(userId, null, app.getApplicantUser().getEmail(), "ORG_APPLICATION_WITHDRAWN",
                "ORGANIZATION_APPLICATION", app.getApplicationReference(), AuditOutcome.SUCCESS, null);
    }

    @Transactional(readOnly = true)
    public ApplicationDashboardStats getDashboardStats(BioVoteUserPrincipal actor) {
        requireSuperAdmin(actor);
        return new ApplicationDashboardStats(
                applicationRepository.count(),
                applicationRepository.countByApplicationStatus(ApplicationStatus.PENDING),
                applicationRepository.countByApplicationStatus(ApplicationStatus.UNDER_REVIEW),
                applicationRepository.countByApplicationStatus(ApplicationStatus.NEEDS_MORE_INFORMATION),
                applicationRepository.countByApplicationStatus(ApplicationStatus.APPROVED),
                applicationRepository.countByApplicationStatus(ApplicationStatus.REJECTED)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<OrganizationApplicationSummaryResponse> searchApplications(
            BioVoteUserPrincipal actor,
            ApplicationStatus status,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        requireSuperAdmin(actor);
        String searchPattern = (search == null || search.isBlank()) ? "" : "%" + search.trim().toLowerCase() + "%";
        String safeSort = switch (sortBy != null ? sortBy : "") {
            case "organizationName" -> "organizationName";
            case "status" -> "applicationStatus";
            default -> "submittedAt";
        };
        Sort.Direction dir = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(dir, safeSort));
        return PageResponse.from(
                applicationRepository.searchApplications(status, searchPattern, pageable)
                        .map(OrganizationApplicationSummaryResponse::from)
        );
    }

    @Transactional(readOnly = true)
    public OrganizationApplicationDetailResponse getApplicationDetailForSuperAdmin(Long appId, BioVoteUserPrincipal actor) {
        requireSuperAdmin(actor);
        return toDetailResponse(findApplication(appId));
    }

    @Transactional
    public OrganizationApplicationDetailResponse markUnderReview(Long appId, String notes, BioVoteUserPrincipal actor) {
        requireSuperAdmin(actor);
        OrganizationApplication app = findApplicationForUpdate(appId);
        if (app.getApplicationStatus().isFinalized()) {
            throw new BusinessRuleException(
                    "Finalized applications cannot move back to UNDER_REVIEW",
                    HttpStatus.CONFLICT,
                    "APPLICATION_FINALIZED"
            );
        }
        User reviewer = findUser(actor.getUserId());
        ApplicationStatus previous = app.getApplicationStatus();
        app.setApplicationStatus(ApplicationStatus.UNDER_REVIEW);
        app.setReviewer(reviewer);
        if (notes != null && !notes.isBlank()) {
            app.setReviewNotes(notes.trim());
        }
        OrganizationApplication saved = applicationRepository.save(app);

        reviewRepository.save(new OrganizationApplicationReview(
                saved, reviewer, previous, ApplicationStatus.UNDER_REVIEW,
                false, false, false, false, false,
                "Initial Triage", notes
        ));

        auditService.record(actor.getUserId(), null, actor.getUsername(), "ORG_APPLICATION_UNDER_REVIEW",
                "ORGANIZATION_APPLICATION", app.getApplicationReference(), AuditOutcome.SUCCESS, null);

        return toDetailResponse(saved);
    }

    @Transactional
    public OrganizationApplicationDetailResponse requestMoreInfo(
            Long appId,
            ManualVerificationRequest request,
            BioVoteUserPrincipal actor
    ) {
        requireSuperAdmin(actor);
        if (request.requestedInfoDetails() == null || request.requestedInfoDetails().isBlank()) {
            throw new BusinessRuleException("Please specify exactly what additional information or documents are missing", "MISSING_INFO_DETAILS");
        }
        OrganizationApplication app = findApplicationForUpdate(appId);
        if (app.getApplicationStatus().isFinalized()) {
            throw new BusinessRuleException(
                    "Cannot request info for a finalized application",
                    HttpStatus.CONFLICT,
                    "APPLICATION_FINALIZED"
            );
        }

        User reviewer = findUser(actor.getUserId());
        ApplicationStatus previous = app.getApplicationStatus();
        app.setApplicationStatus(ApplicationStatus.NEEDS_MORE_INFORMATION);
        app.setReviewer(reviewer);
        app.setRequestedInfoDetails(request.requestedInfoDetails().trim());
        if (request.notes() != null && !request.notes().isBlank()) {
            app.setReviewNotes(request.notes().trim());
        }
        app.setReviewedAt(Instant.now());
        OrganizationApplication saved = applicationRepository.save(app);

        reviewRepository.save(new OrganizationApplicationReview(
                saved, reviewer, previous, ApplicationStatus.NEEDS_MORE_INFORMATION,
                request.orgIdentityVerified(), request.officialContactConfirmed(),
                request.applicantIdentityReviewed(), request.applicantAuthorityConfirmed(),
                request.documentsReviewed(), request.verificationMethod(),
                "Requested Info: " + request.requestedInfoDetails().trim()
        ));

        auditService.record(actor.getUserId(), null, actor.getUsername(), "ORG_APPLICATION_MORE_INFO_REQUESTED",
                "ORGANIZATION_APPLICATION", app.getApplicationReference(), AuditOutcome.SUCCESS, null);

        return toDetailResponse(saved);
    }

    /**
     * Manually verifies and approves an organization application in a single transaction:
     * creates the organization, organization settings, promotes applicant to ELECTION_ADMIN,
     * creates membership & organization_admin_assignments, and records checklist history.
     */
    @Transactional
    public OrganizationApplicationDetailResponse approveApplication(
            Long appId,
            ManualVerificationRequest request,
            BioVoteUserPrincipal actor
    ) {
        requireSuperAdmin(actor);

        if (!request.orgIdentityVerified()
                || !request.officialContactConfirmed()
                || !request.applicantIdentityReviewed()
                || !request.applicantAuthorityConfirmed()
                || !request.documentsReviewed()) {
            throw new BusinessRuleException(
                    "All manual verification checklist items must be completed and confirmed before approval.",
                    "INCOMPLETE_VERIFICATION_CHECKLIST"
            );
        }
        if (request.verificationMethod() == null || request.verificationMethod().isBlank()) {
            throw new BusinessRuleException(
                    "Please document the manual verification method used before approving.",
                    "VERIFICATION_METHOD_REQUIRED"
            );
        }

        OrganizationApplication app = findApplicationForUpdate(appId);
        if (app.getApplicationStatus().isFinalized()) {
            throw new BusinessRuleException(
                    "This application has already been finalized (" + app.getApplicationStatus() + ")",
                    HttpStatus.CONFLICT,
                    "APPLICATION_FINALIZED"
            );
        }

        if (organizationRepository.existsByNameIgnoreCase(app.getOrganizationName())) {
            throw new DuplicateResourceException(
                    "An active or existing organization with the name '" + app.getOrganizationName() + "' already exists. Reject or resolve duplicate manually.",
                    "DUPLICATE_ORGANIZATION"
            );
        }

        User reviewer = findUser(actor.getUserId());
        User applicantUser = app.getApplicantUser();
        if (applicantUser == null) {
            throw new BusinessRuleException("Application has no associated representative account", "MISSING_APPLICANT_ACCOUNT");
        }
        if (applicantUser.getRole() == Role.SUPER_ADMIN) {
            throw new BusinessRuleException("Super Admin account cannot be reassigned as Organization Admin", "INVALID_APPLICANT_ROLE");
        }

        // 1. Create Organization
        Organization org = new Organization(
                app.getOrganizationName(),
                app.getOrganizationType(),
                app.getDescription(),
                app.getAddress() + ", " + app.getCity() + ", " + app.getState() + ", " + app.getCountry(),
                app.getOfficialEmail(),
                OrganizationStatus.ACTIVE
        );
        org.setRegistrationIdentifier(app.getRegistrationIdentifier());
        org.setOfficialWebsite(app.getOfficialWebsite());
        org.setContactPhone(app.getOfficialPhone());
        org.setCountry(app.getCountry());
        org.setState(app.getState());
        org.setCity(app.getCity());
        org.setVerificationStatus(OrganizationVerificationStatus.VERIFIED);
        org.setApprovedFromApplicationId(app.getId());
        Organization savedOrg = organizationRepository.save(org);

        // 2. Default strict organization settings (PRIVATE by default)
        settingsRepository.save(new OrganizationSettings(savedOrg, ResultVisibility.PRIVATE, false, reviewer.getId()));

        // 3. Activate applicant user as organization-scoped ELECTION_ADMIN
        applicantUser.setRole(Role.ELECTION_ADMIN);
        applicantUser.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(applicantUser);

        // 4. Create OrganizationMembership & OrganizationAdminAssignment
        String adminMemberId = "ORG-ADM-" + savedOrg.getId();
        if (!membershipRepository.existsByOrganizationIdAndMemberIdentifierIgnoreCase(savedOrg.getId(), adminMemberId)) {
            membershipRepository.save(new OrganizationMembership(
                    applicantUser,
                    savedOrg,
                    adminMemberId,
                    "Administration",
                    app.getRepresentativeDesignation(),
                    MembershipStatus.ACTIVE
            ));
        }
        if (!adminAssignmentRepository.existsByOrganizationIdAndUserId(savedOrg.getId(), applicantUser.getId())) {
            adminAssignmentRepository.save(new OrganizationAdminAssignment(savedOrg, applicantUser, reviewer, true));
        }

        // 5. Finalize application
        ApplicationStatus previous = app.getApplicationStatus();
        app.setApplicationStatus(ApplicationStatus.APPROVED);
        app.setApprovedOrganization(savedOrg);
        app.setReviewer(reviewer);
        app.setReviewNotes(request.notes());
        app.setReviewedAt(Instant.now());
        OrganizationApplication savedApp = applicationRepository.save(app);

        reviewRepository.save(new OrganizationApplicationReview(
                savedApp, reviewer, previous, ApplicationStatus.APPROVED,
                true, true, true, true, true,
                request.verificationMethod().trim(),
                request.notes()
        ));

        auditService.record(
                reviewer.getId(),
                savedOrg.getId(),
                reviewer.getEmail(),
                "ORG_APPLICATION_APPROVED",
                "ORGANIZATION_APPLICATION",
                savedApp.getApplicationReference(),
                AuditOutcome.SUCCESS,
                "orgId=" + savedOrg.getId() + ",adminUserId=" + applicantUser.getId()
        );

        return toDetailResponse(savedApp);
    }

    @Transactional
    public OrganizationApplicationDetailResponse rejectApplication(
            Long appId,
            ManualVerificationRequest request,
            BioVoteUserPrincipal actor
    ) {
        requireSuperAdmin(actor);
        if (request.rejectionReason() == null || request.rejectionReason().isBlank()) {
            throw new BusinessRuleException("A clear rejection reason is required", "REJECTION_REASON_REQUIRED");
        }
        OrganizationApplication app = findApplicationForUpdate(appId);
        if (app.getApplicationStatus().isFinalized()) {
            throw new BusinessRuleException(
                    "Application is already finalized (" + app.getApplicationStatus() + ")",
                    HttpStatus.CONFLICT,
                    "APPLICATION_FINALIZED"
            );
        }

        User reviewer = findUser(actor.getUserId());
        ApplicationStatus previous = app.getApplicationStatus();
        app.setApplicationStatus(ApplicationStatus.REJECTED);
        app.setReviewer(reviewer);
        app.setRejectionReason(request.rejectionReason().trim());
        if (request.notes() != null && !request.notes().isBlank()) {
            app.setReviewNotes(request.notes().trim());
        }
        app.setReviewedAt(Instant.now());
        OrganizationApplication savedApp = applicationRepository.save(app);

        reviewRepository.save(new OrganizationApplicationReview(
                savedApp, reviewer, previous, ApplicationStatus.REJECTED,
                request.orgIdentityVerified(), request.officialContactConfirmed(),
                request.applicantIdentityReviewed(), request.applicantAuthorityConfirmed(),
                request.documentsReviewed(),
                request.verificationMethod(),
                "Rejected: " + request.rejectionReason().trim()
        ));

        auditService.record(
                reviewer.getId(),
                null,
                reviewer.getEmail(),
                "ORG_APPLICATION_REJECTED",
                "ORGANIZATION_APPLICATION",
                savedApp.getApplicationReference(),
                AuditOutcome.SUCCESS,
                "reason=" + savedApp.getRejectionReason()
        );

        return toDetailResponse(savedApp);
    }

    @Transactional(readOnly = true)
    public DocumentDownload loadDocumentForActor(Long appId, Long docId, BioVoteUserPrincipal actor) {
        if (actor == null) {
            throw new UnauthorizedOperationException("Authentication required to inspect application documents");
        }
        OrganizationApplication app = findApplication(appId);
        boolean isSuperAdmin = actor.getRole() == Role.SUPER_ADMIN;
        boolean isOwningApplicant = app.getApplicantUser() != null && app.getApplicantUser().getId().equals(actor.getUserId());
        if (!isSuperAdmin && !isOwningApplicant) {
            throw new UnauthorizedOperationException("You do not have permission to access this supporting document");
        }

        OrganizationApplicationDocument doc = documentRepository.findByIdAndApplicationId(docId, appId)
                .orElseThrow(() -> new ResourceNotFoundException("Supporting document not found"));

        Resource resource = documentStorageService.loadAsResource(doc.getStoredFilename());
        return new DocumentDownload(doc.getOriginalFilename(), doc.getContentType(), resource);
    }

    private User resolveOrCreateApplicantUser(OrganizationApplicationRequest request, BioVoteUserPrincipal currentPrincipal) {
        String repEmail = request.representativeEmail().trim().toLowerCase();

        if (currentPrincipal != null) {
            if (currentPrincipal.getRole() == Role.SUPER_ADMIN) {
                throw new BusinessRuleException(
                        "Super Admin cannot submit an organization application on behalf of their own Super Admin account. Sign out to test applicant registration.",
                        "SUPER_ADMIN_CANNOT_APPLY"
                );
            }
            if (currentPrincipal.getRole() == Role.ELECTION_ADMIN) {
                throw new BusinessRuleException(
                        "Existing Organization Admins cannot register a second organization from the same account.",
                        "ALREADY_ORG_ADMIN"
                );
            }
            User existing = findUser(currentPrincipal.getUserId());
            if (!existing.getEmail().equalsIgnoreCase(repEmail)) {
                throw new BusinessRuleException(
                        "Representative email must match your currently signed-in account email (" + existing.getEmail() + ")",
                        "EMAIL_MISMATCH"
                );
            }
            return existing;
        }

        if (request.accountPassword() == null || request.accountPassword().length() < 8) {
            throw new BusinessRuleException("Please provide an account password (minimum 8 characters) to track your application", "PASSWORD_REQUIRED");
        }
        if (!request.accountPassword().equals(request.confirmAccountPassword())) {
            throw new BusinessRuleException("Account password and confirm password do not match", "PASSWORD_MISMATCH");
        }
        if (userRepository.existsByEmailIgnoreCase(repEmail)) {
            throw new DuplicateResourceException(
                    "An account with representative email '" + repEmail + "' already exists. Sign in first or use a distinct institutional email.",
                    "DUPLICATE_EMAIL"
            );
        }

        // Account gets Role.APPLICANT ONLY — no admin or voter privileges until Super Admin manually approves!
        User applicant = new User(
                request.representativeName().trim(),
                repEmail,
                passwordEncoder.encode(request.accountPassword()),
                request.representativePhone().trim(),
                Role.APPLICANT,
                AccountStatus.ACTIVE
        );
        return userRepository.save(applicant);
    }

    private List<OrganizationApplicationDocument> storeDocuments(
            OrganizationApplication app,
            List<MultipartFile> files,
            List<DocumentType> documentTypes,
            User uploader
    ) {
        List<OrganizationApplicationDocument> saved = new ArrayList<>();
        if (files == null) {
            return saved;
        }
        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);
            if (file == null || file.isEmpty()) {
                continue;
            }
            DocumentType type = (documentTypes != null && i < documentTypes.size() && documentTypes.get(i) != null)
                    ? documentTypes.get(i)
                    : DocumentType.AUTHORIZATION_LETTER;
            DocumentStorageService.StoredDocumentResult stored = documentStorageService.store(file);
            OrganizationApplicationDocument doc = new OrganizationApplicationDocument(
                    app,
                    type,
                    stored.originalFilename(),
                    stored.storedFilename(),
                    stored.contentType(),
                    stored.fileSize(),
                    stored.sha256Checksum(),
                    uploader
            );
            saved.add(documentRepository.save(doc));
        }
        return saved;
    }

    private OrganizationApplication findApplication(Long appId) {
        return applicationRepository.findById(appId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization application not found: " + appId));
    }

    private OrganizationApplication findApplicationForUpdate(Long appId) {
        return applicationRepository.findForUpdateById(appId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization application not found: " + appId));
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private void requireSuperAdmin(BioVoteUserPrincipal actor) {
        if (actor == null || actor.getRole() != Role.SUPER_ADMIN) {
            throw new UnauthorizedOperationException("Only the Super Admin can review or decide organization applications");
        }
    }

    private OrganizationApplicationDetailResponse toDetailResponse(OrganizationApplication app) {
        List<OrganizationApplicationDocument> docs = documentRepository.findByApplicationIdOrderByUploadedAtAsc(app.getId());
        List<OrganizationApplicationReview> reviews = reviewRepository.findByApplicationIdWithReviewer(app.getId());
        return OrganizationApplicationDetailResponse.from(app, docs, reviews);
    }

    private String generateUniqueReference() {
        String year = String.valueOf(Year.now().getValue());
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder("APP-").append(year).append("-");
            for (int i = 0; i < 6; i++) {
                sb.append(REF_CHARS.charAt(RANDOM.nextInt(REF_CHARS.length())));
            }
            String ref = sb.toString();
            if (applicationRepository.findByApplicationReferenceIgnoreCase(ref).isEmpty()) {
                return ref;
            }
        }
        return "APP-" + year + "-" + System.currentTimeMillis();
    }

    public record DocumentDownload(String filename, String contentType, Resource resource) {
    }
}
