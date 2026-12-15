package com.biovote.organization.entity;

import com.biovote.identity.entity.User;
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
@Table(name = "organization_application_reviews")
public class OrganizationApplicationReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private OrganizationApplication application;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 35)
    private ApplicationStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 35)
    private ApplicationStatus newStatus;

    @Column(name = "org_identity_verified", nullable = false)
    private boolean orgIdentityVerified;

    @Column(name = "official_contact_confirmed", nullable = false)
    private boolean officialContactConfirmed;

    @Column(name = "applicant_identity_reviewed", nullable = false)
    private boolean applicantIdentityReviewed;

    @Column(name = "applicant_authority_confirmed", nullable = false)
    private boolean applicantAuthorityConfirmed;

    @Column(name = "documents_reviewed", nullable = false)
    private boolean documentsReviewed;

    @Column(name = "verification_method", length = 200)
    private String verificationMethod;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OrganizationApplicationReview() {
    }

    public OrganizationApplicationReview(OrganizationApplication application,
                                         User reviewer,
                                         ApplicationStatus previousStatus,
                                         ApplicationStatus newStatus,
                                         boolean orgIdentityVerified,
                                         boolean officialContactConfirmed,
                                         boolean applicantIdentityReviewed,
                                         boolean applicantAuthorityConfirmed,
                                         boolean documentsReviewed,
                                         String verificationMethod,
                                         String notes) {
        this.application = application;
        this.reviewer = reviewer;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.orgIdentityVerified = orgIdentityVerified;
        this.officialContactConfirmed = officialContactConfirmed;
        this.applicantIdentityReviewed = applicantIdentityReviewed;
        this.applicantAuthorityConfirmed = applicantAuthorityConfirmed;
        this.documentsReviewed = documentsReviewed;
        this.verificationMethod = verificationMethod;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public OrganizationApplication getApplication() { return application; }
    public User getReviewer() { return reviewer; }
    public ApplicationStatus getPreviousStatus() { return previousStatus; }
    public ApplicationStatus getNewStatus() { return newStatus; }
    public boolean isOrgIdentityVerified() { return orgIdentityVerified; }
    public boolean isOfficialContactConfirmed() { return officialContactConfirmed; }
    public boolean isApplicantIdentityReviewed() { return applicantIdentityReviewed; }
    public boolean isApplicantAuthorityConfirmed() { return applicantAuthorityConfirmed; }
    public boolean isDocumentsReviewed() { return documentsReviewed; }
    public String getVerificationMethod() { return verificationMethod; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
}
