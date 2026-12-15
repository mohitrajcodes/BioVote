package com.biovote.voting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record RevokeAuthorizationRequest(
        @NotNull(message = "Polling station ID is required")
        Long pollingStationId,

        @NotBlank(message = "Authorization token is required")
        String authorizationToken
) {
}
