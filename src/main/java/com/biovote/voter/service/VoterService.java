package com.biovote.voter.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.biometric.entity.BiometricCredential;
import com.biovote.biometric.entity.EnrollmentStatus;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.common.response.PageResponse;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.entity.MembershipStatus;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.dto.VoterDetailResponse;
import com.biovote.voter.dto.VoterSummaryResponse;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voter.repository.VoterProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class VoterService {

    private final VoterProfileRepository voterProfileRepository;
    private final UserRepository userRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final BiometricCredentialRepository biometricRepository;
    private final AuditService auditService;

    public VoterService(VoterProfileRepository voterProfileRepository,
                        UserRepository userRepository,
                        OrganizationMembershipRepository membershipRepository,
                        BiometricCredentialRepository biometricRepository,
                        AuditService auditService) {
        this.voterProfileRepository = voterProfileRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.biometricRepository = biometricRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public VoterDetailResponse getMyProfile(Long userId) {
        VoterProfile voter = voterProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found"));
        return mapToDetail(voter);
    }

    @Transactional(readOnly = true)
    public PageResponse<VoterSummaryResponse> searchVoters(BioVoteUserPrincipal actor,
                                                           Long organizationId,
                                                           VerificationStatus status,
                                                           String department,
                                                           String search,
                                                           int page,
                                                           int size,
                                                           String sortBy,
                                                           String sortDir) {
        Long scopedOrgId = actor.getRole() == Role.SUPER_ADMIN ? organizationId : actor.getOrganizationId();
        String deptLower = (department == null || department.isBlank()) ? "" : department.trim().toLowerCase();
        String searchPattern = (search == null || search.isBlank()) ? "" : "%" + search.trim().toLowerCase() + "%";

        String safeSort = switch (sortBy != null ? sortBy : "") {
            case "fullName" -> "user.fullName";
            case "status" -> "verificationStatus";
            default -> "createdAt";
        };
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(direction, safeSort));

        Page<VoterSummaryResponse> results = voterProfileRepository
                .searchVoters(scopedOrgId, status, deptLower, searchPattern, pageable)
                .map(this::mapToSummary);

        return PageResponse.from(results);
    }

    @Transactional(readOnly = true)
    public VoterDetailResponse getVoterDetail(Long voterId, BioVoteUserPrincipal actor) {
        VoterProfile voter = findAndCheckScope(voterId, actor);
        return mapToDetail(voter);
    }

    @Transactional
    public VoterDetailResponse approveVoter(Long voterId, BioVoteUserPrincipal actor) {
        VoterProfile voter = findAndCheckScope(voterId, actor);
        User admin = userRepository.findById(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Administrator account not found"));

        if (voter.getVerificationStatus() == VerificationStatus.VERIFIED
                && voter.getUser().getAccountStatus() == AccountStatus.ACTIVE) {
            return mapToDetail(voter);
        }

        voter.setVerificationStatus(VerificationStatus.VERIFIED);
        voter.setVerifiedBy(admin);
        voter.setVerifiedAt(Instant.now());
        voter.setRejectionReason(null);
        voter.getUser().setAccountStatus(AccountStatus.ACTIVE);

        membershipRepository.findPrimaryWithDetailsByUserId(voter.getUser().getId())
                .ifPresent(m -> m.setMembershipStatus(MembershipStatus.ACTIVE));

        voterProfileRepository.save(voter);

        auditService.record(actor.getUserId(), resolveVoterOrgId(voter), actor.getUsername(), "VOTER_APPROVED",
                "VOTER_PROFILE", String.valueOf(voter.getId()), AuditOutcome.SUCCESS,
                "userId=" + voter.getUser().getId());

        return mapToDetail(voter);
    }

    @Transactional
    public VoterDetailResponse rejectVoter(Long voterId, String reason, BioVoteUserPrincipal actor) {
        VoterProfile voter = findAndCheckScope(voterId, actor);
        if (voter.getVerificationStatus() == VerificationStatus.VERIFIED) {
            throw new BusinessRuleException("Verified voters should be suspended rather than rejected", "ALREADY_VERIFIED");
        }

        String finalReason = (reason != null && !reason.isBlank())
                ? reason.trim()
                : "Identity details could not be verified by organization administrator";

        voter.setVerificationStatus(VerificationStatus.REJECTED);
        voter.setRejectionReason(finalReason);
        voter.getUser().setAccountStatus(AccountStatus.REJECTED);

        membershipRepository.findPrimaryWithDetailsByUserId(voter.getUser().getId())
                .ifPresent(m -> m.setMembershipStatus(MembershipStatus.SUSPENDED));

        voterProfileRepository.save(voter);

        auditService.record(actor.getUserId(), resolveVoterOrgId(voter), actor.getUsername(), "VOTER_REJECTED",
                "VOTER_PROFILE", String.valueOf(voter.getId()), AuditOutcome.SUCCESS,
                "reason=" + finalReason);

        return mapToDetail(voter);
    }

    @Transactional
    public VoterDetailResponse suspendVoter(Long voterId, String reason, BioVoteUserPrincipal actor) {
        VoterProfile voter = findAndCheckScope(voterId, actor);

        String finalReason = (reason != null && !reason.isBlank())
                ? reason.trim()
                : "Account suspended by administrator";

        voter.setVerificationStatus(VerificationStatus.SUSPENDED);
        voter.setRejectionReason(finalReason);
        voter.getUser().setAccountStatus(AccountStatus.SUSPENDED);

        membershipRepository.findPrimaryWithDetailsByUserId(voter.getUser().getId())
                .ifPresent(m -> m.setMembershipStatus(MembershipStatus.SUSPENDED));

        voterProfileRepository.save(voter);

        auditService.record(actor.getUserId(), resolveVoterOrgId(voter), actor.getUsername(), "VOTER_SUSPENDED",
                "VOTER_PROFILE", String.valueOf(voter.getId()), AuditOutcome.SUCCESS,
                "reason=" + finalReason);

        return mapToDetail(voter);
    }

    @Transactional
    public VoterDetailResponse reactivateVoter(Long voterId, BioVoteUserPrincipal actor) {
        VoterProfile voter = findAndCheckScope(voterId, actor);
        if (voter.getVerificationStatus() != VerificationStatus.SUSPENDED) {
            throw new BusinessRuleException("Only suspended voter accounts can be reactivated", "NOT_SUSPENDED");
        }

        voter.setVerificationStatus(VerificationStatus.VERIFIED);
        voter.setRejectionReason(null);
        voter.getUser().setAccountStatus(AccountStatus.ACTIVE);

        membershipRepository.findPrimaryWithDetailsByUserId(voter.getUser().getId())
                .ifPresent(m -> m.setMembershipStatus(MembershipStatus.ACTIVE));

        voterProfileRepository.save(voter);

        auditService.record(actor.getUserId(), resolveVoterOrgId(voter), actor.getUsername(), "VOTER_REACTIVATED",
                "VOTER_PROFILE", String.valueOf(voter.getId()), AuditOutcome.SUCCESS, null);

        return mapToDetail(voter);
    }

    @Transactional(readOnly = true)
    public List<String> getDepartments(Long organizationId) {
        if (organizationId == null) {
            return List.of();
        }
        return membershipRepository.findDistinctDepartmentsByOrganizationId(organizationId);
    }

    @Transactional(readOnly = true)
    public List<VoterSummaryResponse> listVerifiedVotersForOrg(Long organizationId) {
        return voterProfileRepository.findAllByOrganizationAndStatus(organizationId, VerificationStatus.VERIFIED)
                .stream()
                .map(this::mapToSummary)
                .toList();
    }

    private Long resolveVoterOrgId(VoterProfile voter) {
        return membershipRepository.findPrimaryWithDetailsByUserId(voter.getUser().getId())
                .map(m -> m.getOrganization().getId())
                .orElse(null);
    }

    private VoterProfile findAndCheckScope(Long voterId, BioVoteUserPrincipal actor) {
        VoterProfile voter = voterProfileRepository.findById(voterId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter not found: " + voterId));

        if (actor.getRole() != Role.SUPER_ADMIN) {
            OrganizationMembership membership = membershipRepository.findPrimaryWithDetailsByUserId(voter.getUser().getId())
                    .orElse(null);
            if (membership == null || !membership.getOrganization().getId().equals(actor.getOrganizationId())) {
                throw new UnauthorizedOperationException("Cannot access voter records outside your organization");
            }
        }
        return voter;
    }

    private VoterSummaryResponse mapToSummary(VoterProfile voter) {
        User user = voter.getUser();
        OrganizationMembership membership = membershipRepository.findPrimaryWithDetailsByUserId(user.getId()).orElse(null);
        BiometricCredential credential = biometricRepository.findByVoterId(voter.getId()).orElse(null);

        return new VoterSummaryResponse(
                voter.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                membership != null ? membership.getMemberIdentifier() : "-",
                membership != null ? membership.getOrganization().getName() : "-",
                membership != null ? membership.getOrganization().getId() : null,
                membership != null ? membership.getDepartment() : "-",
                membership != null ? membership.getDesignation() : "-",
                user.getAccountStatus(),
                voter.getVerificationStatus(),
                credential != null ? credential.getEnrollmentStatus() : EnrollmentStatus.NOT_ENROLLED,
                voter.getCreatedAt()
        );
    }

    private VoterDetailResponse mapToDetail(VoterProfile voter) {
        User user = voter.getUser();
        OrganizationMembership membership = membershipRepository.findPrimaryWithDetailsByUserId(user.getId()).orElse(null);
        BiometricCredential credential = biometricRepository.findByVoterId(voter.getId()).orElse(null);

        return new VoterDetailResponse(
                voter.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                membership != null ? membership.getMemberIdentifier() : "-",
                membership != null ? membership.getOrganization().getId() : null,
                membership != null ? membership.getOrganization().getName() : "-",
                membership != null ? membership.getDepartment() : "-",
                membership != null ? membership.getDesignation() : "-",
                user.getAccountStatus(),
                voter.getVerificationStatus(),
                voter.getRejectionReason(),
                voter.getVerifiedAt(),
                credential != null ? credential.getEnrollmentStatus() : EnrollmentStatus.NOT_ENROLLED,
                credential != null ? credential.getProviderType() : null,
                credential != null ? credential.getCredentialReference() : null,
                voter.getCreatedAt()
        );
    }
}
