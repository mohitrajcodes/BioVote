package com.biovote.voter.dto;

import jakarta.validation.constraints.Size;

public record VoterActionReasonRequest(
        @Size(max = 300, message = "Reason must not exceed 300 characters")
        String reason
) {
}
