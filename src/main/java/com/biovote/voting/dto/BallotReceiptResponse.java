package com.biovote.voting.dto;

import com.biovote.voting.entity.BallotStatus;

import java.time.Instant;

/**
 * Confirmation receipt returned after anonymous ballot acceptance.
 * Intentionally excludes candidate selection and voter identity.
 */
public record BallotReceiptResponse(
        String receiptId,
        Long electionId,
        String electionTitle,
        Instant submittedAt,
        BallotStatus ballotStatus,
        String message
) {
}
