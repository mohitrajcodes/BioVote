package com.biovote.organization.dto;

import com.biovote.organization.entity.OrganizationStatus;
import com.biovote.organization.entity.OrganizationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record OrganizationUpdateRequest(
        @Size(max = 200, message = "Organization name must not exceed 200 characters")
        String name,

        OrganizationType organizationType,

        @Size(max = 2000, message = "Description is too long")
        String description,

        @Size(max = 300, message = "Address must not exceed 300 characters")
        String address,

        @Email(message = "Valid contact email is required")
        @Size(max = 160)
        String contactEmail,

        OrganizationStatus status
) {
}
