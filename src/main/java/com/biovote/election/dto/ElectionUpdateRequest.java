package com.biovote.election.dto;

import com.biovote.election.entity.ElectionCategory;
import com.biovote.election.entity.ResultVisibility;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record ElectionUpdateRequest(
        @Size(max = 200)
        String title,

        @Size(max = 3000)
        String description,

        ElectionCategory category,

        Instant startTime,

        Instant endTime,

        ResultVisibility resultVisibility
) {
    public ElectionUpdateRequest(String title, String description, ElectionCategory category,
                                 Instant startTime, Instant endTime) {
        this(title, description, category, startTime, endTime, null);
    }
}
