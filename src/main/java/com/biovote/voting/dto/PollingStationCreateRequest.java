package com.biovote.voting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PollingStationCreateRequest(
        @NotBlank(message = "Station code is required")
        @Size(max = 40, message = "Station code must not exceed 40 characters")
        String stationCode,

        @NotBlank(message = "Station name is required")
        @Size(max = 150, message = "Station name must not exceed 150 characters")
        String stationName,

        @Size(max = 200, message = "Location must not exceed 200 characters")
        String location,

        Long assignedOfficerId
) {
}
