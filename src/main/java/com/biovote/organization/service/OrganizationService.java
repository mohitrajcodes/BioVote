package com.biovote.organization.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.DuplicateResourceException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.election.entity.ResultVisibility;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.dto.CreateOrgStaffRequest;
import com.biovote.organization.dto.OrganizationCreateRequest;
import com.biovote.organization.dto.OrganizationProfileUpdateRequest;
import com.biovote.organization.dto.OrganizationResponse;
import com.biovote.organization.dto.OrganizationSettingsRequest;
import com.biovote.organization.dto.OrganizationStaffResponse;
import com.biovote.organization.dto.OrganizationUpdateRequest;
import com.biovote.organization.entity.MembershipStatus;
import com.biovote.organization.entity.Organization;
import com.biovote.organization.entity.OrganizationAdminAssignment;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.entity.OrganizationSettings;
import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.repository.OrganizationAdminAssignmentRepository;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.organization.repository.OrganizationRepository;
import com.biovote.organization.repository.OrganizationSettingsRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final OrganizationAdminAssignmentRepository adminAssignmentRepository;
    private final OrganizationSettingsRepository settingsRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public OrganizationService(OrganizationRepository organizationRepository,
                               OrganizationMembershipRepository membershipRepository,
                               OrganizationAdminAssignmentRepository adminAssignmentRepository,
                               OrganizationSettingsRepository settingsRepository,
                               UserRepository userRepository,
                               PasswordEncoder passwordEncoder,
                               AuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.adminAssignmentRepository = adminAssignmentRepository;
        this.settingsRepository = settingsRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional
    public OrganizationResponse createOrganization(OrganizationCreateRequest request, Long actorId, String actorEmail) {
        String trimmedName = request.name().trim();
        if (organizationRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new DuplicateResourceException("An organization with this name already exists", "DUPLICATE_ORGANIZATION");
        }

        Organization org = new Organization(
                trimmedName,
                request.organizationType(),
                request.description(),
                request.address(),
                request.contactEmail().trim().toLowerCase(),
                OrganizationStatus.ACTIVE
        );
        Organization saved = organizationRepository.save(org);
        settingsRepository.save(new OrganizationSettings(saved, ResultVisibility.PRIVATE, false, actorId));

        auditService.record(actorId, saved.getId(), actorEmail, "ORGANIZATION_CREATED", "ORGANIZATION",
                String.valueOf(saved.getId()), AuditOutcome.SUCCESS,
                "name=" + saved.getName() + ",type=" + saved.getOrganizationType());

        return OrganizationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> listAll() {
        return organizationRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(OrganizationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> listActive() {
        return organizationRepository.findByStatusOrderByNameAsc(OrganizationStatus.ACTIVE).stream()
                .map(OrganizationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrganizationResponse getByIdForActor(Long id, BioVoteUserPrincipal actor) {
        if (actor == null || (actor.getRole() != Role.SUPER_ADMIN
                && (actor.getOrganizationId() == null || !id.equals(actor.getOrganizationId())))) {
            throw new UnauthorizedOperationException("You do not have permission to view this organization's details");
        }
        return OrganizationResponse.from(findEntityById(id));
    }

    @Transactional(readOnly = true)
    public OrganizationResponse getById(Long id) {
        return OrganizationResponse.from(findEntityById(id));
    }

    @Transactional(readOnly = true)
    public Organization findEntityById(Long id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found: " + id));
    }

    @Transactional
    public OrganizationResponse updateOrganization(Long id, OrganizationUpdateRequest request, Long actorId, String actorEmail) {
        Organization org = findEntityById(id);

        if (request.name() != null && !request.name().isBlank()) {
            String trimmedName = request.name().trim();
            if (!org.getName().equalsIgnoreCase(trimmedName) && organizationRepository.existsByNameIgnoreCase(trimmedName)) {
                throw new DuplicateResourceException("An organization with this name already exists", "DUPLICATE_ORGANIZATION");
            }
            org.setName(trimmedName);
        }
        if (request.organizationType() != null) {
            org.setOrganizationType(request.organizationType());
        }
        if (request.description() != null) {
            org.setDescription(request.description());
        }
        if (request.address() != null) {
            org.setAddress(request.address());
        }
        if (request.contactEmail() != null && !request.contactEmail().isBlank()) {
            org.setContactEmail(request.contactEmail().trim().toLowerCase());
        }
        if (request.status() != null) {
            org.setStatus(request.status());
        }

        Organization saved = organizationRepository.save(org);
        auditService.record(actorId, saved.getId(), actorEmail, "ORGANIZATION_UPDATED", "ORGANIZATION",
                String.valueOf(saved.getId()), AuditOutcome.SUCCESS,
                "status=" + saved.getStatus());

        return OrganizationResponse.from(saved);
    }

    @Transactional
    public OrganizationResponse updateOwnOrganizationProfile(
            Long orgId,
            OrganizationProfileUpdateRequest request,
            BioVoteUserPrincipal actor
    ) {
        verifyOrgScope(orgId, actor);
        Organization org = findEntityById(orgId);
        if (request.description() != null) org.setDescription(request.description().trim());
        if (request.officialWebsite() != null) org.setOfficialWebsite(request.officialWebsite().trim());
        if (request.contactPhone() != null) org.setContactPhone(request.contactPhone().trim());
        if (request.address() != null && !request.address().isBlank()) org.setAddress(request.address().trim());
        if (request.city() != null) org.setCity(request.city().trim());
        if (request.state() != null) org.setState(request.state().trim());
        if (request.country() != null) org.setCountry(request.country().trim());
        if (request.contactEmail() != null && !request.contactEmail().isBlank()) {
            org.setContactEmail(request.contactEmail().trim().toLowerCase());
        }

        Organization saved = organizationRepository.save(org);
        auditService.record(actor.getUserId(), saved.getId(), actor.getUsername(), "ORG_PROFILE_UPDATED",
                "ORGANIZATION", String.valueOf(saved.getId()), AuditOutcome.SUCCESS, null);
        return OrganizationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public OrganizationSettings getSettings(Long orgId, BioVoteUserPrincipal actor) {
        verifyOrgScope(orgId, actor);
        Organization org = findEntityById(orgId);
        return settingsRepository.findByOrganizationId(orgId)
                .orElseGet(() -> new OrganizationSettings(org, ResultVisibility.PRIVATE, false, null));
    }

    @Transactional
    public OrganizationSettings updateSettings(Long orgId, OrganizationSettingsRequest request, BioVoteUserPrincipal actor) {
        verifyOrgScope(orgId, actor);
        Organization org = findEntityById(orgId);
        OrganizationSettings settings = settingsRepository.findByOrganizationId(orgId)
                .orElseGet(() -> new OrganizationSettings(org, ResultVisibility.PRIVATE, false, actor.getUserId()));

        settings.setDefaultResultVisibility(request.defaultResultVisibility());
        settings.setAllowPublicResults(request.allowPublicResults() || request.defaultResultVisibility() == ResultVisibility.PUBLIC);
        settings.setUpdatedBy(actor.getUserId());
        OrganizationSettings saved = settingsRepository.save(settings);

        auditService.record(actor.getUserId(), orgId, actor.getUsername(), "ORG_SETTINGS_UPDATED",
                "ORGANIZATION_SETTINGS", String.valueOf(orgId), AuditOutcome.SUCCESS,
                "defaultVisibility=" + saved.getDefaultResultVisibility() + ",allowPublic=" + saved.isAllowPublicResults());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<OrganizationStaffResponse> listStaff(Long orgId, BioVoteUserPrincipal actor) {
        verifyOrgScope(orgId, actor);
        return membershipRepository.findStaffByOrganizationId(orgId).stream()
                .map(m -> new OrganizationStaffResponse(
                        m.getUser().getId(),
                        m.getUser().getFullName(),
                        m.getUser().getEmail(),
                        m.getMemberIdentifier(),
                        m.getDepartment(),
                        m.getDesignation(),
                        m.getUser().getRole(),
                        m.getUser().getAccountStatus(),
                        m.getJoinedAt()
                ))
                .toList();
    }

    @Transactional
    public Long provisionPollingOfficerForOwnOrg(Long orgId, CreateOrgStaffRequest request, BioVoteUserPrincipal actor) {
        verifyOrgScope(orgId, actor);
        if (request.role() != Role.POLLING_OFFICER && actor.getRole() != Role.SUPER_ADMIN) {
            throw new UnauthorizedOperationException("Organization Admins may only assign POLLING_OFFICER accounts");
        }
        return createOrganizationStaff(orgId, request, actor.getUserId(), actor.getUsername());
    }

    @Transactional
    public Long createOrganizationStaff(Long organizationId, CreateOrgStaffRequest request, Long actorId, String actorEmail) {
        if (request.role() != Role.ELECTION_ADMIN && request.role() != Role.POLLING_OFFICER) {
            throw new BusinessRuleException("Only ELECTION_ADMIN or POLLING_OFFICER can be created via staff provisioning", "INVALID_STAFF_ROLE");
        }
        Organization org = findEntityById(organizationId);
        String email = request.email().trim().toLowerCase();
        String memberId = request.memberIdentifier().trim();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email address is already registered", "DUPLICATE_EMAIL");
        }
        if (membershipRepository.existsByOrganizationIdAndMemberIdentifierIgnoreCase(org.getId(), memberId)) {
            throw new DuplicateResourceException("Member identifier already exists in this organization", "DUPLICATE_MEMBER_ID");
        }

        User staff = new User(
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                null,
                request.role(),
                AccountStatus.ACTIVE
        );
        User savedUser = userRepository.save(staff);

        OrganizationMembership membership = new OrganizationMembership(
                savedUser,
                org,
                memberId,
                request.department().trim(),
                request.designation().trim(),
                MembershipStatus.ACTIVE
        );
        membershipRepository.save(membership);

        if (request.role() == Role.ELECTION_ADMIN) {
            User actorUser = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
            if (!adminAssignmentRepository.existsByOrganizationIdAndUserId(org.getId(), savedUser.getId())) {
                adminAssignmentRepository.save(new OrganizationAdminAssignment(org, savedUser, actorUser, false));
            }
        }

        auditService.record(actorId, org.getId(), actorEmail, "ORG_STAFF_CREATED", "USER",
                String.valueOf(savedUser.getId()), AuditOutcome.SUCCESS,
                "orgId=" + org.getId() + ",role=" + request.role());

        return savedUser.getId();
    }

    private void verifyOrgScope(Long orgId, BioVoteUserPrincipal actor) {
        if (actor == null || (actor.getRole() != Role.SUPER_ADMIN
                && (actor.getOrganizationId() == null || !orgId.equals(actor.getOrganizationId())))) {
            throw new UnauthorizedOperationException("Cannot access or modify another organization's settings");
        }
    }
}
