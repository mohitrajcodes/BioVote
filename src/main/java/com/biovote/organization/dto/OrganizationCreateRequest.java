package com.biovote.organization.dto;

import com.biovote.organization.entity.OrganizationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OrganizationCreateRequest(
        @NotBlank(message = "Organization name is required")
        @Size(max = 200, message = "Organization name must not exceed 200 characters")
        String name,

        @NotNull(message = "Organization type is required")
        OrganizationType organizationType,

        @Size(max = 2000, message = "Description is too long")
        String description,

        @Size(max = 300, message = "Address must not exceed 300 characters")
        String address,

        @NotBlank(message = "Contact email is required")
        @Email(message = "Valid contact email is required")
        @Size(max = 160)
        String contactEmail
) {
}
