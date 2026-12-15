package com.biovote.voting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record BoothCheckRequest(
        @NotNull(message = "Election ID is required")
        Long electionId,

        @NotNull(message = "Polling station ID is required")
        Long pollingStationId,

        @NotBlank(message = "Student or Employee ID is required")
        String memberIdentifier
) {
}
