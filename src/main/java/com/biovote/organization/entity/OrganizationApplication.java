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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "organization_applications")
public class OrganizationApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_reference", nullable = false, unique = true, length = 40)
    private String applicationReference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "applicant_user_id")
    private User applicantUser;

    @Column(name = "organization_name", nullable = false, length = 200)
    private String organizationName;

    @Enumerated(EnumType.STRING)
    @Column(name = "organization_type", nullable = false, length = 40)
    private OrganizationType organizationType;

    @Column(name = "registration_identifier", length = 120)
    private String registrationIdentifier;

    @Column(name = "official_website", length = 255)
    private String officialWebsite;

    @Column(name = "official_email", nullable = false, length = 160)
    private String officialEmail;

    @Column(name = "official_phone", nullable = false, length = 30)
    private String officialPhone;

    @Column(name = "country", nullable = false, length = 80)
    private String country;

    @Column(name = "state", nullable = false, length = 80)
    private String state;

    @Column(name = "city", nullable = false, length = 80)
    private String city;

    @Column(name = "address", nullable = false, length = 300)
    private String address;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "representative_name", nullable = false, length = 150)
    private String representativeName;

    @Column(name = "representative_designation", nullable = false, length = 120)
    private String representativeDesignation;

    @Column(name = "representative_email", nullable = false, length = 160)
    private String representativeEmail;

    @Column(name = "representative_phone", nullable = false, length = 30)
    private String representativePhone;

    @Column(name = "representative_id_details", length = 250)
    private String representativeIdDetails;

    @Column(name = "relationship_to_org", nullable = false, length = 150)
    private String relationshipToOrg;

    @Column(name = "authorization_explanation", nullable = false, columnDefinition = "TEXT")
    private String authorizationExplanation;

    @Enumerated(EnumType.STRING)
    @Column(name = "application_status", nullable = false, length = 35)
    private ApplicationStatus applicationStatus = ApplicationStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private User reviewer;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "requested_info_details", columnDefinition = "TEXT")
    private String requestedInfoDetails;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "duplicate_flag", nullable = false)
    private boolean duplicateFlag;

    @Column(name = "duplicate_notes", columnDefinition = "TEXT")
    private String duplicateNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_organization_id")
    private Organization approvedOrganization;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected OrganizationApplication() {
    }

    public OrganizationApplication(String applicationReference,
                                   User applicantUser,
                                   String organizationName,
                                   OrganizationType organizationType,
                                   String registrationIdentifier,
                                   String officialWebsite,
                                   String officialEmail,
                                   String officialPhone,
                                   String country,
                                   String state,
                                   String city,
                                   String address,
                                   String description,
                                   String representativeName,
                                   String representativeDesignation,
                                   String representativeEmail,
                                   String representativePhone,
                                   String representativeIdDetails,
                                   String relationshipToOrg,
                                   String authorizationExplanation) {
        this.applicationReference = applicationReference;
        this.applicantUser = applicantUser;
        this.organizationName = organizationName;
        this.organizationType = organizationType;
        this.registrationIdentifier = registrationIdentifier;
        this.officialWebsite = officialWebsite;
        this.officialEmail = officialEmail;
        this.officialPhone = officialPhone;
        this.country = country;
        this.state = state;
        this.city = city;
        this.address = address;
        this.description = description;
        this.representativeName = representativeName;
        this.representativeDesignation = representativeDesignation;
        this.representativeEmail = representativeEmail;
        this.representativePhone = representativePhone;
        this.representativeIdDetails = representativeIdDetails;
        this.relationshipToOrg = relationshipToOrg;
        this.authorizationExplanation = authorizationExplanation;
        this.applicationStatus = ApplicationStatus.PENDING;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.submittedAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getApplicationReference() { return applicationReference; }
    public User getApplicantUser() { return applicantUser; }
    public void setApplicantUser(User applicantUser) { this.applicantUser = applicantUser; }
    public String getOrganizationName() { return organizationName; }
    public OrganizationType getOrganizationType() { return organizationType; }
    public String getRegistrationIdentifier() { return registrationIdentifier; }
    public String getOfficialWebsite() { return officialWebsite; }
    public String getOfficialEmail() { return officialEmail; }
    public String getOfficialPhone() { return officialPhone; }
    public String getCountry() { return country; }
    public String getState() { return state; }
    public String getCity() { return city; }
    public String getAddress() { return address; }
    public String getDescription() { return description; }
    public String getRepresentativeName() { return representativeName; }
    public String getRepresentativeDesignation() { return representativeDesignation; }
    public String getRepresentativeEmail() { return representativeEmail; }
    public String getRepresentativePhone() { return representativePhone; }
    public String getRepresentativeIdDetails() { return representativeIdDetails; }
    public String getRelationshipToOrg() { return relationshipToOrg; }
    public String getAuthorizationExplanation() { return authorizationExplanation; }
    public void setAuthorizationExplanation(String authorizationExplanation) { this.authorizationExplanation = authorizationExplanation; }
    public ApplicationStatus getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(ApplicationStatus applicationStatus) { this.applicationStatus = applicationStatus; }
    public User getReviewer() { return reviewer; }
    public void setReviewer(User reviewer) { this.reviewer = reviewer; }
    public String getReviewNotes() { return reviewNotes; }
    public void setReviewNotes(String reviewNotes) { this.reviewNotes = reviewNotes; }
    public String getRequestedInfoDetails() { return requestedInfoDetails; }
    public void setRequestedInfoDetails(String requestedInfoDetails) { this.requestedInfoDetails = requestedInfoDetails; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
    public boolean isDuplicateFlag() { return duplicateFlag; }
    public void setDuplicateFlag(boolean duplicateFlag) { this.duplicateFlag = duplicateFlag; }
    public String getDuplicateNotes() { return duplicateNotes; }
    public void setDuplicateNotes(String duplicateNotes) { this.duplicateNotes = duplicateNotes; }
    public Organization getApprovedOrganization() { return approvedOrganization; }
    public void setApprovedOrganization(Organization approvedOrganization) { this.approvedOrganization = approvedOrganization; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
