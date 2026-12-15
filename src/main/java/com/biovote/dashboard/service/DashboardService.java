package com.biovote.dashboard.service;

import com.biovote.audit.service.AuditService;
import com.biovote.biometric.entity.EnrollmentStatus;
import com.biovote.biometric.provider.BiometricProvider;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.service.BiometricService;
import com.biovote.dashboard.dto.AdminDashboardView;
import com.biovote.election.dto.ElectionResponse;
import com.biovote.election.entity.ElectionStatus;
import com.biovote.election.repository.ElectionRepository;
import com.biovote.election.service.ElectionService;
import com.biovote.identity.entity.Role;
import com.biovote.organization.dto.OrganizationResponse;
import com.biovote.organization.repository.OrganizationRepository;
import com.biovote.organization.service.OrganizationService;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.repository.VoterProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DashboardService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationService organizationService;
    private final VoterProfileRepository voterProfileRepository;
    private final BiometricCredentialRepository biometricRepository;
    private final ElectionRepository electionRepository;
    private final ElectionService electionService;
    private final BiometricService biometricService;
    private final AuditService auditService;

    public DashboardService(OrganizationRepository organizationRepository,
                            OrganizationService organizationService,
                            VoterProfileRepository voterProfileRepository,
                            BiometricCredentialRepository biometricRepository,
                            ElectionRepository electionRepository,
                            ElectionService electionService,
                            BiometricService biometricService,
                            AuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.organizationService = organizationService;
        this.voterProfileRepository = voterProfileRepository;
        this.biometricRepository = biometricRepository;
        this.electionRepository = electionRepository;
        this.electionService = electionService;
        this.biometricService = biometricService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public AdminDashboardView getDashboardView(BioVoteUserPrincipal actor) {
        boolean isSuperAdmin = actor.getRole() == Role.SUPER_ADMIN;
        Long orgId = isSuperAdmin ? null : actor.getOrganizationId();

        OrganizationResponse orgSummary = (!isSuperAdmin && orgId != null)
                ? organizationService.getById(orgId)
                : null;

        long totalOrgs = isSuperAdmin ? organizationRepository.count() : 1L;
        long totalVoters = isSuperAdmin
                ? voterProfileRepository.count()
                : voterProfileRepository.countByOrganization(orgId);
        long verifiedVoters = isSuperAdmin
                ? voterProfileRepository.countByVerificationStatus(VerificationStatus.VERIFIED)
                : voterProfileRepository.countByOrganizationAndStatus(orgId, VerificationStatus.VERIFIED);
        long pendingVoters = isSuperAdmin
                ? voterProfileRepository.countByVerificationStatus(VerificationStatus.PENDING)
                : voterProfileRepository.countByOrganizationAndStatus(orgId, VerificationStatus.PENDING);

        long enrolledBiometrics = isSuperAdmin
                ? biometricRepository.countByEnrollmentStatus(EnrollmentStatus.ENROLLED)
                : biometricRepository.countByOrganizationAndStatus(orgId, EnrollmentStatus.ENROLLED);

        long totalElections = isSuperAdmin
                ? electionRepository.count()
                : electionRepository.countByOrganizationId(orgId);
        long activeElections = isSuperAdmin
                ? electionRepository.countByStatus(ElectionStatus.OPEN)
                : electionRepository.countByOrganizationIdAndStatus(orgId, ElectionStatus.OPEN);
        long scheduledElections = isSuperAdmin
                ? electionRepository.countByStatus(ElectionStatus.SCHEDULED) + electionRepository.countByStatus(ElectionStatus.DRAFT)
                : electionRepository.countByOrganizationIdAndStatus(orgId, ElectionStatus.SCHEDULED)
                  + electionRepository.countByOrganizationIdAndStatus(orgId, ElectionStatus.DRAFT);
        long closedElections = isSuperAdmin
                ? electionRepository.countByStatus(ElectionStatus.CLOSED)
                : electionRepository.countByOrganizationIdAndStatus(orgId, ElectionStatus.CLOSED);
        long publishedElections = isSuperAdmin
                ? electionRepository.countByStatus(ElectionStatus.RESULTS_PUBLISHED)
                : electionRepository.countByOrganizationIdAndStatus(orgId, ElectionStatus.RESULTS_PUBLISHED);

        BiometricProvider provider = biometricService.getActiveProvider();
        List<ElectionResponse> elections = electionService.listElections(orgId, null, null);

        return new AdminDashboardView(
                orgSummary,
                totalOrgs,
                totalVoters,
                verifiedVoters,
                pendingVoters,
                enrolledBiometrics,
                totalElections,
                activeElections,
                scheduledElections,
                closedElections,
                publishedElections,
                provider.getProviderType(),
                provider.isSimulated(),
                elections,
                auditService.getRecentLogs(orgId)
        );
    }
}
