package com.biovote.biometric.entity;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "biometric_credentials")
public class BiometricCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voter_id", nullable = false, unique = true)
    private VoterProfile voter;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false, length = 30)
    private BiometricProviderType providerType;

    @Column(name = "credential_reference", nullable = false, unique = true, length = 128)
    private String credentialReference;

    @Column(name = "simulation_pin_hash", length = 255)
    private String simulationPinHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "enrollment_status", nullable = false, length = 30)
    private EnrollmentStatus enrollmentStatus = EnrollmentStatus.ENROLLED;

    @Column(name = "enrolled_at", nullable = false)
    private Instant enrolledAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BiometricCredential() {
    }

    public BiometricCredential(VoterProfile voter, BiometricProviderType providerType,
                               String credentialReference, String simulationPinHash,
                               EnrollmentStatus enrollmentStatus) {
        this.voter = voter;
        this.providerType = providerType;
        this.credentialReference = credentialReference;
        this.simulationPinHash = simulationPinHash;
        this.enrollmentStatus = enrollmentStatus;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.enrolledAt == null) {
            this.enrolledAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public VoterProfile getVoter() {
        return voter;
    }

    public BiometricProviderType getProviderType() {
        return providerType;
    }

    public void setProviderType(BiometricProviderType providerType) {
        this.providerType = providerType;
    }

    public String getCredentialReference() {
        return credentialReference;
    }

    public void setCredentialReference(String credentialReference) {
        this.credentialReference = credentialReference;
    }

    public String getSimulationPinHash() {
        return simulationPinHash;
    }

    public void setSimulationPinHash(String simulationPinHash) {
        this.simulationPinHash = simulationPinHash;
    }

    public EnrollmentStatus getEnrollmentStatus() {
        return enrollmentStatus;
    }

    public void setEnrollmentStatus(EnrollmentStatus enrollmentStatus) {
        this.enrollmentStatus = enrollmentStatus;
    }

    public Instant getEnrolledAt() {
        return enrolledAt;
    }

    public void setEnrolledAt(Instant enrolledAt) {
        this.enrolledAt = enrolledAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
