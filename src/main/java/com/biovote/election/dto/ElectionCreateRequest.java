package com.biovote.election.dto;

import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ResultVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record ElectionCreateRequest(
        Long organizationId,

        @NotBlank(message = "Election title is required")
        @Size(max = 200)
        String title,

        @Size(max = 3000)
        String description,

        @NotNull(message = "Election category is required")
        ElectionCategory category,

        @NotNull(message = "Start time is required")
        Instant startTime,

        @NotNull(message = "End time is required")
        Instant endTime,

        ResultVisibility resultVisibility
) {
    public ElectionCreateRequest(Long organizationId, String title, String description,
                                 ElectionCategory category, Instant startTime, Instant endTime) {
        this(organizationId, title, description, category, startTime, endTime, null);
    }
}
