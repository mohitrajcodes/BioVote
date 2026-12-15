package com.biovote.dashboard.controller;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class AdminWebControllerDateTimeUnitTest {

    @Test
    void parseLocalDateTimeUsesIanaTimeZoneWhenProvided() {
        Instant parsed = AdminWebController.parseLocalDateTime("2026-12-16T02:36", "Asia/Kolkata", 330);
        assertThat(parsed).isEqualTo(Instant.parse("2026-12-15T21:06:00Z"));
    }

    @Test
    void parseLocalDateTimeFallsBackToUtcOffsetMinutesWhenZoneBlank() {
        Instant parsed = AdminWebController.parseLocalDateTime("2026-12-16T02:36", "", 330);
        assertThat(parsed).isEqualTo(Instant.parse("2026-12-15T21:06:00Z"));
    }

    @Test
    void parseLocalDateTimeAcceptsExplicitIsoOffsetTimestamp() {
        Instant parsed = AdminWebController.parseLocalDateTime("2026-12-16T02:36:00+05:30", null, null);
        assertThat(parsed).isEqualTo(Instant.parse("2026-12-15T21:06:00Z"));
    }
}
