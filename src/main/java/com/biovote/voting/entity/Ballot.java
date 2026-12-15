package com.biovote.voting.entity;

import com.biovote.candidate.entity.Candidate;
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
 * Anonymous ballot record.
 * Intentionally contains NO voter_id, user_id, or authorization_id foreign keys.
 */
@Entity
@Table(name = "ballots")
public class Ballot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "election_id", nullable = false)
    private Election election;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private Candidate candidate;

    @Column(name = "receipt_id", nullable = false, unique = true, length = 40)
    private String receiptId;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "ballot_status", nullable = false, length = 30)
    private BallotStatus ballotStatus = BallotStatus.VALID;

    protected Ballot() {
    }

    public Ballot(Election election, Candidate candidate, String receiptId, Instant submittedAt, BallotStatus ballotStatus) {
        this.election = election;
        this.candidate = candidate;
        this.receiptId = receiptId;
        this.submittedAt = submittedAt;
        this.ballotStatus = ballotStatus;
    }

    public Long getId() {
        return id;
    }

    public Election getElection() {
        return election;
    }

    public Candidate getCandidate() {
        return candidate;
    }

    public String getReceiptId() {
        return receiptId;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public BallotStatus getBallotStatus() {
        return ballotStatus;
    }
}
