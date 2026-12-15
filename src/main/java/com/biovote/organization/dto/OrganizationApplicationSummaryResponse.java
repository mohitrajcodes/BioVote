package com.biovote.organization.dto;

import com.biovote.organization.entity.ApplicationStatus;
import com.biovote.organization.entity.OrganizationApplication;
import com.biovote.organization.entity.OrganizationType;

import java.time.Instant;

public record OrganizationApplicationSummaryResponse(
        Long id,
        String applicationReference,
        String organizationName,
        OrganizationType organizationType,
        String organizationTypeDisplay,
        String representativeName,
        String representativeDesignation,
        String representativeEmail,
        ApplicationStatus status,
        boolean duplicateFlag,
        Instant submittedAt
) {
    public static OrganizationApplicationSummaryResponse from(OrganizationApplication a) {
        return new OrganizationApplicationSummaryResponse(
                a.getId(),
                a.getApplicationReference(),
                a.getOrganizationName(),
                a.getOrganizationType(),
                a.getOrganizationType().getDisplayName(),
                a.getRepresentativeName(),
                a.getRepresentativeDesignation(),
                a.getRepresentativeEmail(),
                a.getApplicationStatus(),
                a.isDuplicateFlag(),
                a.getSubmittedAt()
        );
    }
}
