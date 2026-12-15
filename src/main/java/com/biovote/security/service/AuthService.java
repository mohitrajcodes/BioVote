package com.biovote.security.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.DuplicateResourceException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.entity.MembershipStatus;
import com.biovote.organization.entity.Organization;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.organization.service.OrganizationService;
import com.biovote.security.dto.AuthUserResponse;
import com.biovote.security.dto.ChangePasswordRequest;
import com.biovote.security.dto.LoginRequest;
import com.biovote.security.dto.RegisterRequest;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voter.repository.VoterProfileRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OrganizationService organizationService;
    private final OrganizationMembershipRepository membershipRepository;
    private final VoterProfileRepository voterProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final AuditService auditService;

    public AuthService(UserRepository userRepository,
                       OrganizationService organizationService,
                       OrganizationMembershipRepository membershipRepository,
                       VoterProfileRepository voterProfileRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       SecurityContextRepository securityContextRepository,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.organizationService = organizationService;
        this.membershipRepository = membershipRepository;
        this.voterProfileRepository = voterProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.auditService = auditService;
    }

    @Transactional
    public AuthUserResponse registerVoter(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new BusinessRuleException("Password and confirm password do not match", "PASSWORD_MISMATCH");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        String normalizedMemberId = request.memberIdentifier().trim();

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An account with this email address already exists", "DUPLICATE_EMAIL");
        }

        Organization organization = organizationService.findEntityById(request.organizationId());
        if (organization.getStatus() != OrganizationStatus.ACTIVE) {
            throw new BusinessRuleException("Selected organization is currently not accepting registrations", "ORGANIZATION_SUSPENDED");
        }

        if (membershipRepository.existsByOrganizationIdAndMemberIdentifierIgnoreCase(organization.getId(), normalizedMemberId)) {
            throw new DuplicateResourceException("This Student/Employee ID is already registered in the selected organization", "DUPLICATE_MEMBER_ID");
        }

        User user = new User(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.phoneNumber() != null && !request.phoneNumber().isBlank() ? request.phoneNumber().trim() : null,
                Role.VOTER,
                AccountStatus.PENDING
        );
        User savedUser = userRepository.save(user);

        OrganizationMembership membership = new OrganizationMembership(
                savedUser,
                organization,
                normalizedMemberId,
                request.department().trim(),
                request.designation().trim(),
                MembershipStatus.PENDING
        );
        membershipRepository.save(membership);

        VoterProfile profile = new VoterProfile(
                savedUser,
                VerificationStatus.PENDING,
                "Registered via self-service portal; awaiting administrative verification"
        );
        voterProfileRepository.save(profile);

        auditService.record(
                savedUser.getId(),
                organization.getId(),
                savedUser.getEmail(),
                "VOTER_REGISTERED",
                "VOTER_PROFILE",
                String.valueOf(profile.getId()),
                AuditOutcome.SUCCESS,
                "orgId=" + organization.getId() + ",memberId=" + normalizedMemberId
        );

        return new AuthUserResponse(
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getRole(),
                savedUser.getAccountStatus(),
                profile.getVerificationStatus(),
                organization.getId(),
                organization.getName(),
                normalizedMemberId
        );
    }

    public AuthUserResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password())
        );

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        BioVoteUserPrincipal principal = (BioVoteUserPrincipal) authentication.getPrincipal();
        return toAuthUserResponse(principal);
    }

    @Transactional
    public void changePassword(
            BioVoteUserPrincipal principal,
            ChangePasswordRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        if (principal == null) {
            throw new UnauthorizedOperationException("Authentication is required to change your password");
        }

        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user account was not found"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            auditService.recordDetached(
                    user.getId(),
                    principal.getOrganizationId(),
                    user.getEmail(),
                    "PASSWORD_CHANGE_FAILED",
                    "USER",
                    String.valueOf(user.getId()),
                    AuditOutcome.FAILURE,
                    "reason=invalid_current_password"
            );
            throw new BusinessRuleException("Current password is incorrect", "INVALID_CURRENT_PASSWORD");
        }

        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessRuleException("New password and confirm password do not match", "PASSWORD_MISMATCH");
        }

        if (request.currentPassword().equals(request.newPassword())) {
            throw new BusinessRuleException("New password must be different from your current password", "PASSWORD_UNCHANGED");
        }

        String updatedHash = passwordEncoder.encode(request.newPassword());
        user.setPasswordHash(updatedHash);
        userRepository.save(user);

        if (httpRequest != null && httpResponse != null) {
            BioVoteUserPrincipal refreshedPrincipal = new BioVoteUserPrincipal(
                    principal.getUserId(),
                    principal.getFullName(),
                    principal.getUsername(),
                    updatedHash,
                    principal.getRole(),
                    principal.getAccountStatus(),
                    principal.getOrganizationId(),
                    principal.getOrganizationName(),
                    principal.getMemberIdentifier()
            );
            UsernamePasswordAuthenticationToken refreshedAuth = new UsernamePasswordAuthenticationToken(
                    refreshedPrincipal,
                    null,
                    refreshedPrincipal.getAuthorities()
            );
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(refreshedAuth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, httpRequest, httpResponse);
        }

        auditService.record(
                user.getId(),
                principal.getOrganizationId(),
                user.getEmail(),
                "PASSWORD_CHANGED",
                "USER",
                String.valueOf(user.getId()),
                AuditOutcome.SUCCESS,
                "role=" + user.getRole().name()
        );
    }

    @Transactional(readOnly = true)
    public AuthUserResponse toAuthUserResponse(BioVoteUserPrincipal principal) {
        VerificationStatus verificationStatus = voterProfileRepository.findByUserId(principal.getUserId())
                .map(VoterProfile::getVerificationStatus)
                .orElse(null);

        return new AuthUserResponse(
                principal.getUserId(),
                principal.getFullName(),
                principal.getUsername(),
                principal.getRole(),
                principal.getAccountStatus(),
                verificationStatus,
                principal.getOrganizationId(),
                principal.getOrganizationName(),
                principal.getMemberIdentifier()
        );
    }
}
