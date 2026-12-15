package com.biovote.biometric.entity;

import com.biovote.election.entity.Election;
import com.biovote.identity.entity.User;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voting.entity.PollingStation;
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
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "webauthn_challenges")
public class WebAuthnChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "challenge", nullable = false, unique = true, length = 128)
    private String challenge;

    @Enumerated(EnumType.STRING)
    @Column(name = "ceremony_type", nullable = false, length = 30)
    private WebAuthnCeremonyType ceremonyType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voter_id", nullable = false)
    private VoterProfile voter;

    @Column(name = "user_handle", length = 128)
    private String userHandle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "election_id")
    private Election election;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "polling_station_id")
    private PollingStation pollingStation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "initiated_by_user_id", nullable = false)
    private User initiatedByUser;

    @Column(name = "session_binding_hash", nullable = false, length = 64)
    private String sessionBindingHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private WebAuthnChallengeStatus status = WebAuthnChallengeStatus.PENDING;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    protected WebAuthnChallenge() {
    }

    public WebAuthnChallenge(String challenge,
                             WebAuthnCeremonyType ceremonyType,
                             VoterProfile voter,
                             String userHandle,
                             Election election,
                             PollingStation pollingStation,
                             User initiatedByUser,
                             String sessionBindingHash,
                             Instant createdAt,
                             Instant expiresAt) {
        this.challenge = challenge;
        this.ceremonyType = ceremonyType;
        this.voter = voter;
        this.userHandle = userHandle;
        this.election = election;
        this.pollingStation = pollingStation;
        this.initiatedByUser = initiatedByUser;
        this.sessionBindingHash = sessionBindingHash;
        this.status = WebAuthnChallengeStatus.PENDING;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public String getChallenge() {
        return challenge;
    }

    public WebAuthnCeremonyType getCeremonyType() {
        return ceremonyType;
    }

    public VoterProfile getVoter() {
        return voter;
    }

    public String getUserHandle() {
        return userHandle;
    }

    public Election getElection() {
        return election;
    }

    public PollingStation getPollingStation() {
        return pollingStation;
    }

    public User getInitiatedByUser() {
        return initiatedByUser;
    }

    public String getSessionBindingHash() {
        return sessionBindingHash;
    }

    public WebAuthnChallengeStatus getStatus() {
        return status;
    }

    public void setStatus(WebAuthnChallengeStatus status) {
        this.status = status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }

    public void setConsumedAt(Instant consumedAt) {
        this.consumedAt = consumedAt;
    }
}
