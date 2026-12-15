package com.biovote.eligibility.entity;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "election_eligibility")
public class ElectionEligibility {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "election_id", nullable = false)
    private Election election;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voter_id", nullable = false)
    private VoterProfile voter;

    @Enumerated(EnumType.STRING)
    @Column(name = "eligibility_status", nullable = false, length = 30)
    private EligibilityStatus eligibilityStatus = EligibilityStatus.ELIGIBLE;

    @Enumerated(EnumType.STRING)
    @Column(name = "entitlement_status", nullable = false, length = 30)
    private EntitlementStatus entitlementStatus = EntitlementStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assigned_by", nullable = false)
    private User assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "polling_station_id")
    private PollingStation pollingStation;

    @Column(name = "station_assigned_at")
    private Instant stationAssignedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "station_assigned_by")
    private User stationAssignedBy;

    protected ElectionEligibility() {
    }

    public ElectionEligibility(Election election, VoterProfile voter, EligibilityStatus eligibilityStatus,
                               EntitlementStatus entitlementStatus, User assignedBy) {
        this.election = election;
        this.voter = voter;
        this.eligibilityStatus = eligibilityStatus;
        this.entitlementStatus = entitlementStatus;
        this.assignedBy = assignedBy;
    }

    @PrePersist
    void onCreate() {
        this.assignedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Election getElection() {
        return election;
    }

    public VoterProfile getVoter() {
        return voter;
    }

    public EligibilityStatus getEligibilityStatus() {
        return eligibilityStatus;
    }

    public void setEligibilityStatus(EligibilityStatus eligibilityStatus) {
        this.eligibilityStatus = eligibilityStatus;
    }

    public EntitlementStatus getEntitlementStatus() {
        return entitlementStatus;
    }

    public void setEntitlementStatus(EntitlementStatus entitlementStatus) {
        this.entitlementStatus = entitlementStatus;
    }

    public User getAssignedBy() {
        return assignedBy;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public PollingStation getPollingStation() {
        return pollingStation;
    }

    public void setPollingStation(PollingStation pollingStation) {
        this.pollingStation = pollingStation;
    }

    public Instant getStationAssignedAt() {
        return stationAssignedAt;
    }

    public void setStationAssignedAt(Instant stationAssignedAt) {
        this.stationAssignedAt = stationAssignedAt;
    }

    public User getStationAssignedBy() {
        return stationAssignedBy;
    }

    public void setStationAssignedBy(User stationAssignedBy) {
        this.stationAssignedBy = stationAssignedBy;
    }
}
