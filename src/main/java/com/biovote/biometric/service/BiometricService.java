package com.biovote.biometric.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.biometric.dto.BiometricStatusResponse;
import com.biovote.biometric.entity.BiometricCredential;
import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.entity.EnrollmentStatus;
import com.biovote.biometric.entity.WebAuthnCredential;
import com.biovote.biometric.entity.WebAuthnCredentialStatus;
import com.biovote.biometric.provider.BiometricProvider;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.repository.WebAuthnCredentialRepository;
import com.biovote.common.exception.BiometricException;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.config.BioVoteProperties;
import com.biovote.config.SystemSetting;
import com.biovote.config.SystemSettingRepository;
import com.biovote.identity.entity.Role;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voter.repository.VoterProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BiometricService {

    public static final String ACTIVE_PROVIDER_KEY = "biometric.active_provider";
    public static final String WEBAUTHN_NOTICE_BANNER =
            "DEVICE BIOMETRIC AUTHENTICATION (WEBAUTHN / PASSKEYS) — Your device securely verifies your identity (Touch ID / Passkey). BioVote never receives or stores your fingerprint.";

    private final Map<BiometricProviderType, BiometricProvider> providers;
    private final BiometricCredentialRepository credentialRepository;
    private final WebAuthnCredentialRepository webAuthnCredentialRepository;
    private final VoterProfileRepository voterProfileRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final SystemSettingRepository settingRepository;
    private final BioVoteProperties properties;
    private final AuditService auditService;

    public BiometricService(List<BiometricProvider> providerList,
                            BiometricCredentialRepository credentialRepository,
                            WebAuthnCredentialRepository webAuthnCredentialRepository,
                            VoterProfileRepository voterProfileRepository,
                            OrganizationMembershipRepository membershipRepository,
                            UserRepository userRepository,
                            SystemSettingRepository settingRepository,
                            BioVoteProperties properties,
                            AuditService auditService) {
        this.providers = providerList.stream()
                .collect(Collectors.toMap(BiometricProvider::getProviderType, Function.identity()));
        this.credentialRepository = credentialRepository;
        this.webAuthnCredentialRepository = webAuthnCredentialRepository;
        this.voterProfileRepository = voterProfileRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.settingRepository = settingRepository;
        this.properties = properties;
        this.auditService = auditService;
    }

    public BiometricProvider getActiveProvider() {
        BiometricProviderType configuredType = settingRepository.findById(ACTIVE_PROVIDER_KEY)
                .map(setting -> {
                    try {
                        return BiometricProviderType.valueOf(setting.getSettingValue().trim());
                    } catch (IllegalArgumentException ex) {
                        return properties.getBiometric().getProvider();
                    }
                })
                .orElse(properties.getBiometric().getProvider());

        BiometricProvider provider = providers.get(configuredType);
        if (provider == null) {
            throw new BiometricException(
                    "Configured biometric provider is not registered: " + configuredType,
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "BIOMETRIC_PROVIDER_MISSING"
            );
        }
        return provider;
    }

    @Transactional(readOnly = true)
    public BiometricStatusResponse getStatusForUser(Long userId) {
        VoterProfile voter = voterProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found"));
        BiometricCredential credential = credentialRepository.findByVoterId(voter.getId()).orElse(null);
        long activePasskeyCount = webAuthnCredentialRepository.countByVoterIdAndStatus(
                voter.getId(), WebAuthnCredentialStatus.ACTIVE);
        return buildStatusResponse(credential, activePasskeyCount, getActiveProvider());
    }

    @Transactional
    public void resetEnrollment(Long voterId, String reason, BioVoteUserPrincipal actor) {
        VoterProfile voter = voterProfileRepository.findById(voterId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found: " + voterId));
        OrganizationMembership membership = membershipRepository.findPrimaryWithDetailsByUserId(voter.getUser().getId())
                .orElse(null);
        Long voterOrgId = membership != null ? membership.getOrganization().getId() : null;
        if (actor.getRole() != Role.SUPER_ADMIN
                && (actor.getOrganizationId() == null || !actor.getOrganizationId().equals(voterOrgId))) {
            throw new UnauthorizedOperationException("Cannot reset biometric credentials outside your organization");
        }

        List<WebAuthnCredential> activePasskeys = webAuthnCredentialRepository
                .findByVoterIdAndStatusOrderByCreatedAtDesc(voter.getId(), WebAuthnCredentialStatus.ACTIVE);
        BiometricCredential credential = credentialRepository.findByVoterId(voter.getId()).orElse(null);

        if (activePasskeys.isEmpty()
                && (credential == null || credential.getEnrollmentStatus() != EnrollmentStatus.ENROLLED)) {
            throw new BusinessRuleException(
                    "Voter does not have an active passkey or biometric credential to reset",
                    "NO_BIOMETRIC_CREDENTIAL"
            );
        }

        var adminUser = userRepository.findById(actor.getUserId()).orElse(null);
        Instant now = Instant.now();
        for (WebAuthnCredential wc : activePasskeys) {
            wc.setStatus(WebAuthnCredentialStatus.REVOKED);
            wc.setRevokedAt(now);
            wc.setRevokedBy(adminUser);
            wc.setRevocationReason("Admin reset: " + reason);
        }
        if (!activePasskeys.isEmpty()) {
            webAuthnCredentialRepository.saveAll(activePasskeys);
        }

        if (credential != null) {
            credential.setEnrollmentStatus(EnrollmentStatus.RESET_REQUIRED);
            credential.setSimulationPinHash(null);
            credentialRepository.save(credential);
        }

        auditService.record(
                actor.getUserId(),
                voterOrgId,
                actor.getUsername(),
                "BIOMETRIC_RESET",
                "VOTER_PROFILE",
                String.valueOf(voterId),
                AuditOutcome.SUCCESS,
                "revokedPasskeys=" + activePasskeys.size() + ",reason=" + reason
        );
    }

    @Transactional
    public void setActiveProvider(BiometricProviderType providerType, Long actorId, String actorEmail) {
        SystemSetting setting = settingRepository.findById(ACTIVE_PROVIDER_KEY)
                .orElseGet(() -> new SystemSetting(
                        ACTIVE_PROVIDER_KEY,
                        providerType.name(),
                        "Active biometric provider configured by Super Admin",
                        actorId
                ));
        setting.setSettingValue(providerType.name());
        setting.setUpdatedBy(actorId);
        settingRepository.save(setting);

        auditService.record(
                actorId,
                actorEmail,
                "BIOMETRIC_PROVIDER_CHANGED",
                "SYSTEM_SETTING",
                ACTIVE_PROVIDER_KEY,
                AuditOutcome.SUCCESS,
                "provider=" + providerType
        );
    }

    private BiometricStatusResponse buildStatusResponse(BiometricCredential credential,
                                                        long activePasskeyCount,
                                                        BiometricProvider activeProvider) {
        EnrollmentStatus effectiveStatus;
        if (activePasskeyCount > 0) {
            effectiveStatus = EnrollmentStatus.ENROLLED;
        } else if (credential != null) {
            effectiveStatus = credential.getEnrollmentStatus();
        } else {
            effectiveStatus = EnrollmentStatus.NOT_ENROLLED;
        }

        return new BiometricStatusResponse(
                effectiveStatus,
                activePasskeyCount > 0 ? BiometricProviderType.WEBAUTHN_PASSKEY : (credential != null ? credential.getProviderType() : null),
                credential != null ? credential.getCredentialReference() : null,
                credential != null ? credential.getEnrolledAt() : null,
                activeProvider.getProviderType(),
                activeProvider.getProviderName(),
                activeProvider.isSimulated(),
                activeProvider.isAvailable(),
                WEBAUTHN_NOTICE_BANNER
        );
    }
}
