package com.biovote.biometric.entity;

import com.biovote.identity.entity.User;
import com.biovote.voter.entity.VoterProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Persists a voter's registered WebAuthn / FIDO2 passkey public-key credential.
 * Never stores private keys, fingerprint images, or raw biometric templates.
 */
@Entity
@Table(name = "webauthn_credentials")
public class WebAuthnCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voter_id", nullable = false)
    private VoterProfile voter;

    @Column(name = "credential_id", nullable = false, unique = true, length = 512)
    private String credentialId;

    @Column(name = "user_handle", nullable = false, length = 128)
    private String userHandle;

    @Column(name = "label", nullable = false, length = 120)
    private String label;

    @Column(name = "cose_public_key", nullable = false)
    private byte[] cosePublicKey;

    @Column(name = "attested_credential_data", nullable = false)
    private byte[] attestedCredentialData;

    @Column(name = "aaguid", length = 64)
    private String aaguid;

    @Column(name = "attestation_format", length = 60)
    private String attestationFormat;

    @Column(name = "transports", length = 200)
    private String transports;

    @Column(name = "backup_eligible", nullable = false)
    private boolean backupEligible;

    @Column(name = "backup_state", nullable = false)
    private boolean backupState;

    @Column(name = "user_verified_on_enroll", nullable = false)
    private boolean userVerifiedOnEnroll;

    @Column(name = "sign_count", nullable = false)
    private long signCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private WebAuthnCredentialStatus status = WebAuthnCredentialStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "revoked_by")
    private User revokedBy;

    @Column(name = "revocation_reason", length = 300)
    private String revocationReason;

    protected WebAuthnCredential() {
    }

    public WebAuthnCredential(VoterProfile voter,
                              String credentialId,
                              String userHandle,
                              String label,
                              byte[] cosePublicKey,
                              byte[] attestedCredentialData,
                              String aaguid,
                              String attestationFormat,
                              String transports,
                              boolean backupEligible,
                              boolean backupState,
                              boolean userVerifiedOnEnroll,
                              long signCount) {
        this.voter = voter;
        this.credentialId = credentialId;
        this.userHandle = userHandle;
        this.label = label;
        this.cosePublicKey = cosePublicKey;
        this.attestedCredentialData = attestedCredentialData;
        this.aaguid = aaguid;
        this.attestationFormat = attestationFormat;
        this.transports = transports;
        this.backupEligible = backupEligible;
        this.backupState = backupState;
        this.userVerifiedOnEnroll = userVerifiedOnEnroll;
        this.signCount = signCount;
        this.status = WebAuthnCredentialStatus.ACTIVE;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public VoterProfile getVoter() {
        return voter;
    }

    public String getCredentialId() {
        return credentialId;
    }

    public String getUserHandle() {
        return userHandle;
    }

    public String getLabel() {
        return label;
    }

    public byte[] getCosePublicKey() {
        return cosePublicKey;
    }

    public byte[] getAttestedCredentialData() {
        return attestedCredentialData;
    }

    public String getAaguid() {
        return aaguid;
    }

    public String getAttestationFormat() {
        return attestationFormat;
    }

    public String getTransports() {
        return transports;
    }

    public boolean isBackupEligible() {
        return backupEligible;
    }

    public boolean isBackupState() {
        return backupState;
    }

    public boolean isUserVerifiedOnEnroll() {
        return userVerifiedOnEnroll;
    }

    public long getSignCount() {
        return signCount;
    }

    public void setSignCount(long signCount) {
        this.signCount = signCount;
    }

    public WebAuthnCredentialStatus getStatus() {
        return status;
    }

    public void setStatus(WebAuthnCredentialStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public void setLastUsedAt(Instant lastUsedAt) {
        this.lastUsedAt = lastUsedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    public User getRevokedBy() {
        return revokedBy;
    }

    public void setRevokedBy(User revokedBy) {
        this.revokedBy = revokedBy;
    }

    public String getRevocationReason() {
        return revocationReason;
    }

    public void setRevocationReason(String revocationReason) {
        this.revocationReason = revocationReason;
    }
}
