package com.biovote.organization.dto;

import com.biovote.organization.entity.OrganizationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OrganizationApplicationRequest(
        @NotBlank(message = "Official organization name is required")
        @Size(max = 200)
        String organizationName,

        @NotNull(message = "Organization type is required")
        OrganizationType organizationType,

        @Size(max = 120)
        String registrationIdentifier,

        @Size(max = 255)
        String officialWebsite,

        @NotBlank(message = "Official organization email is required")
        @Email(message = "Valid official organization email is required")
        @Size(max = 160)
        String officialEmail,

        @NotBlank(message = "Official organization contact number is required")
        @Size(max = 30)
        String officialPhone,

        @NotBlank(message = "Country is required")
        @Size(max = 80)
        String country,

        @NotBlank(message = "State is required")
        @Size(max = 80)
        String state,

        @NotBlank(message = "City is required")
        @Size(max = 80)
        String city,

        @NotBlank(message = "Complete address is required")
        @Size(max = 300)
        String address,

        @Size(max = 2000)
        String description,

        @NotBlank(message = "Representative full name is required")
        @Size(max = 150)
        String representativeName,

        @NotBlank(message = "Representative designation is required")
        @Size(max = 120)
        String representativeDesignation,

        @NotBlank(message = "Representative email (for initial Organization Admin account) is required")
        @Email(message = "Valid representative email is required")
        @Size(max = 160)
        String representativeEmail,

        @NotBlank(message = "Representative contact number is required")
        @Size(max = 30)
        String representativePhone,

        @Size(max = 250)
        String representativeIdDetails,

        @NotBlank(message = "Relationship to the organization is required")
        @Size(max = 150)
        String relationshipToOrg,

        @NotBlank(message = "Explanation of authorization is required")
        @Size(max = 2000)
        String authorizationExplanation,

        @Size(min = 8, max = 100, message = "Account password must be 8 to 100 characters")
        String accountPassword,

        String confirmAccountPassword
) {
}
