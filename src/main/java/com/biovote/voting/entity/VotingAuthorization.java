package com.biovote.voting.entity;

import com.biovote.election.entity.Election;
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

/**
 * Single-use anonymous voting authorization token record.
 * Bound to the issuing polling station and booth session, while intentionally storing
 * NO voter_id or user_id to avoid token-to-ballot correlation.
 */
@Entity
@Table(name = "voting_authorizations")
public class VotingAuthorization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "election_id", nullable = false)
    private Election election;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "polling_station_id")
    private PollingStation pollingStation;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "session_binding_hash", length = 64)
    private String sessionBindingHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private AuthorizationStatus status = AuthorizationStatus.ISSUED;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    protected VotingAuthorization() {
    }

    public VotingAuthorization(Election election, String tokenHash, Instant issuedAt, Instant expiresAt) {
        this(election, null, tokenHash, null, issuedAt, expiresAt);
    }

    public VotingAuthorization(Election election,
                               PollingStation pollingStation,
                               String tokenHash,
                               String sessionBindingHash,
                               Instant issuedAt,
                               Instant expiresAt) {
        this.election = election;
        this.pollingStation = pollingStation;
        this.tokenHash = tokenHash;
        this.sessionBindingHash = sessionBindingHash;
        this.status = AuthorizationStatus.ISSUED;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public Election getElection() {
        return election;
    }

    public PollingStation getPollingStation() {
        return pollingStation;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public String getSessionBindingHash() {
        return sessionBindingHash;
    }

    public AuthorizationStatus getStatus() {
        return status;
    }

    public void setStatus(AuthorizationStatus status) {
        this.status = status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }

    public void setConsumedAt(Instant consumedAt) {
        this.consumedAt = consumedAt;
    }
}
