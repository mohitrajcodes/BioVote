package com.biovote.organization.dto;

import com.biovote.organization.entity.ApplicationStatus;
import com.biovote.organization.entity.DocumentType;
import com.biovote.organization.entity.OrganizationApplication;
import com.biovote.organization.entity.OrganizationApplicationDocument;
import com.biovote.organization.entity.OrganizationApplicationReview;
import com.biovote.organization.entity.OrganizationType;

import java.time.Instant;
import java.util.List;

public record OrganizationApplicationDetailResponse(
        Long id,
        String applicationReference,
        String organizationName,
        OrganizationType organizationType,
        String organizationTypeDisplay,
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
        String authorizationExplanation,
        ApplicationStatus status,
        String reviewNotes,
        String requestedInfoDetails,
        String rejectionReason,
        boolean duplicateFlag,
        String duplicateNotes,
        Long approvedOrganizationId,
        Instant submittedAt,
        Instant reviewedAt,
        Instant updatedAt,
        List<DocumentMetaDto> documents,
        List<ReviewHistoryDto> reviews
) {
    public record DocumentMetaDto(
            Long id,
            DocumentType documentType,
            String documentTypeDisplay,
            String originalFilename,
            String contentType,
            long fileSize,
            Instant uploadedAt
    ) {
        public static DocumentMetaDto from(OrganizationApplicationDocument d) {
            return new DocumentMetaDto(
                    d.getId(),
                    d.getDocumentType(),
                    d.getDocumentType().getDisplayName(),
                    d.getOriginalFilename(),
                    d.getContentType(),
                    d.getFileSize(),
                    d.getUploadedAt()
            );
        }
    }

    public record ReviewHistoryDto(
            Long id,
            String reviewerEmail,
            ApplicationStatus previousStatus,
            ApplicationStatus newStatus,
            boolean orgIdentityVerified,
            boolean officialContactConfirmed,
            boolean applicantIdentityReviewed,
            boolean applicantAuthorityConfirmed,
            boolean documentsReviewed,
            String verificationMethod,
            String notes,
            Instant createdAt
    ) {
        public static ReviewHistoryDto from(OrganizationApplicationReview r) {
            return new ReviewHistoryDto(
                    r.getId(),
                    r.getReviewer() != null ? r.getReviewer().getEmail() : "system",
                    r.getPreviousStatus(),
                    r.getNewStatus(),
                    r.isOrgIdentityVerified(),
                    r.isOfficialContactConfirmed(),
                    r.isApplicantIdentityReviewed(),
                    r.isApplicantAuthorityConfirmed(),
                    r.isDocumentsReviewed(),
                    r.getVerificationMethod(),
                    r.getNotes(),
                    r.getCreatedAt()
            );
        }
    }

    public static OrganizationApplicationDetailResponse from(
            OrganizationApplication a,
            List<OrganizationApplicationDocument> docs,
            List<OrganizationApplicationReview> reviews
    ) {
        return new OrganizationApplicationDetailResponse(
                a.getId(),
                a.getApplicationReference(),
                a.getOrganizationName(),
                a.getOrganizationType(),
                a.getOrganizationType().getDisplayName(),
                a.getRegistrationIdentifier(),
                a.getOfficialWebsite(),
                a.getOfficialEmail(),
                a.getOfficialPhone(),
                a.getCountry(),
                a.getState(),
                a.getCity(),
                a.getAddress(),
                a.getDescription(),
                a.getRepresentativeName(),
                a.getRepresentativeDesignation(),
                a.getRepresentativeEmail(),
                a.getRepresentativePhone(),
                a.getRepresentativeIdDetails(),
                a.getRelationshipToOrg(),
                a.getAuthorizationExplanation(),
                a.getApplicationStatus(),
                a.getReviewNotes(),
                a.getRequestedInfoDetails(),
                a.getRejectionReason(),
                a.isDuplicateFlag(),
                a.getDuplicateNotes(),
                a.getApprovedOrganization() != null ? a.getApprovedOrganization().getId() : null,
                a.getSubmittedAt(),
                a.getReviewedAt(),
                a.getUpdatedAt(),
                docs.stream().map(DocumentMetaDto::from).toList(),
                reviews.stream().map(ReviewHistoryDto::from).toList()
        );
    }
}
