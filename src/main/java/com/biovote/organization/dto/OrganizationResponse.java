package com.biovote.organization.dto;

import com.biovote.organization.entity.Organization;
import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.entity.OrganizationType;
import com.biovote.organization.entity.OrganizationVerificationStatus;

import java.time.Instant;

public record OrganizationResponse(
        Long id,
        String name,
        OrganizationType organizationType,
        String registrationIdentifier,
        String officialWebsite,
        String contactPhone,
        String country,
        String state,
        String city,
        String description,
        String address,
        String contactEmail,
        OrganizationStatus status,
        OrganizationVerificationStatus verificationStatus,
        Instant createdAt
) {
    public static OrganizationResponse from(Organization org) {
        return new OrganizationResponse(
                org.getId(),
                org.getName(),
                org.getOrganizationType(),
                org.getRegistrationIdentifier(),
                org.getOfficialWebsite(),
                org.getContactPhone(),
                org.getCountry(),
                org.getState(),
                org.getCity(),
                org.getDescription(),
                org.getAddress(),
                org.getContactEmail(),
                org.getStatus(),
                org.getVerificationStatus(),
                org.getCreatedAt()
        );
    }
}
