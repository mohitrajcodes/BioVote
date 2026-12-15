package com.biovote.organization.dto;

public record ManualVerificationRequest(
        boolean orgIdentityVerified,
        boolean officialContactConfirmed,
        boolean applicantIdentityReviewed,
        boolean applicantAuthorityConfirmed,
        boolean documentsReviewed,
        String verificationMethod,
        String notes,
        String requestedInfoDetails,
        String rejectionReason
) {
}
