package com.biovote.organization.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record OrganizationProfileUpdateRequest(
        @Size(max = 2000) String description,
        @Size(max = 255) String officialWebsite,
        @Size(max = 30) String contactPhone,
        @Size(max = 300) String address,
        @Size(max = 80) String city,
        @Size(max = 80) String state,
        @Size(max = 80) String country,
        @Email @Size(max = 160) String contactEmail
) {
}
