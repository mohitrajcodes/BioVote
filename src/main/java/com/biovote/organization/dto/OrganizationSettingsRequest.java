package com.biovote.organization.dto;

import com.biovote.election.entity.ResultVisibility;
import jakarta.validation.constraints.NotNull;

public record OrganizationSettingsRequest(
        @NotNull(message = "Default result visibility is required")
        ResultVisibility defaultResultVisibility,
        boolean allowPublicResults
) {
}
