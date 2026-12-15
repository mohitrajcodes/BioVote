package com.biovote.biometric.dto;

import com.biovote.biometric.entity.WebAuthnCredential;
import com.biovote.biometric.entity.WebAuthnCredentialStatus;

import java.time.Instant;

public record PasskeyCredentialSummaryResponse(
        Long id,
        String label,
        String credentialIdPreview,
        String transports,
        boolean backupEligible,
        boolean backupState,
        WebAuthnCredentialStatus status,
        Instant createdAt,
        Instant lastUsedAt,
        Instant revokedAt,
        String revocationReason
) {
    public static PasskeyCredentialSummaryResponse from(WebAuthnCredential wc) {
        String rawId = wc.getCredentialId();
        String preview = rawId.length() > 14
                ? rawId.substring(0, 6) + "..." + rawId.substring(rawId.length() - 6)
                : rawId;
        return new PasskeyCredentialSummaryResponse(
                wc.getId(),
                wc.getLabel(),
                preview,
                wc.getTransports(),
                wc.isBackupEligible(),
                wc.isBackupState(),
                wc.getStatus(),
                wc.getCreatedAt(),
                wc.getLastUsedAt(),
                wc.getRevokedAt(),
                wc.getRevocationReason()
        );
    }
}
