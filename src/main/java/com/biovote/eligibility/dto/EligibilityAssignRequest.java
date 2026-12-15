package com.biovote.eligibility.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record EligibilityAssignRequest(
        @NotEmpty(message = "Select at least one voter")
        List<Long> voterIds
) {
}
