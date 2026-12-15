package com.biovote.voting.dto;

import jakarta.validation.constraints.NotNull;

public record StationOfficerAssignRequest(
        @NotNull(message = "Polling Officer is required")
        Long assignedOfficerId
) {
}
