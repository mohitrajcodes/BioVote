package com.biovote.eligibility.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record StationVoterAssignRequest(
        @NotNull(message = "Target polling station is required")
        Long pollingStationId,

        @NotEmpty(message = "Select at least one eligible voter")
        List<Long> voterIds,

        boolean confirmReassignment
) {
}
