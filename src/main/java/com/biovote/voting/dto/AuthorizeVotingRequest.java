package com.biovote.voting.dto;

import com.biovote.biometric.dto.PasskeyAssertionPayload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AuthorizeVotingRequest(
        @NotNull(message = "Election ID is required")
        Long electionId,

        @NotNull(message = "Polling station ID is required")
        Long pollingStationId,

        @NotBlank(message = "Student or Employee ID is required")
        String memberIdentifier,

        @NotNull(message = "Passkey cryptographic assertion is required")
        @Valid
        PasskeyAssertionPayload assertion
) {
}
