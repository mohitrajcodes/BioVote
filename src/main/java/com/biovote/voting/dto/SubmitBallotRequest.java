package com.biovote.voting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SubmitBallotRequest(
        @NotNull(message = "Election ID is required")
        Long electionId,

        @NotNull(message = "Polling station ID is required")
        Long pollingStationId,

        @NotBlank(message = "Voting authorization token is required")
        String authorizationToken,

        @NotNull(message = "Please select a candidate")
        Long candidateId
) {
}
