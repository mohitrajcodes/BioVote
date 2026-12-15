package com.biovote.candidate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CandidateCreateRequest(
        @NotBlank(message = "Candidate name is required")
        @Size(max = 150)
        String name,

        @Size(max = 60)
        String memberIdentifier,

        @Size(max = 120)
        String department,

        @Size(max = 2000)
        String manifesto,

        @Size(max = 255)
        String profileImagePath
) {
}
