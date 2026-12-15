package com.biovote.dashboard.dto;

import com.biovote.audit.dto.AuditLogResponse;
import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.election.dto.ElectionResponse;
import com.biovote.organization.dto.OrganizationResponse;

import java.util.List;

public record AdminDashboardView(
        OrganizationResponse organization,
        long totalOrganizations,
        long totalVoters,
        long verifiedVoters,
        long pendingVoters,
        long enrolledBiometrics,
        long totalElections,
        long activeElections,
        long scheduledElections,
        long closedElections,
        long publishedElections,
        BiometricProviderType activeProvider,
        boolean simulatedMode,
        List<ElectionResponse> elections,
        List<AuditLogResponse> recentAuditLogs
) {
}
