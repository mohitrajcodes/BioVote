package com.biovote.election.entity;

public enum ElectionStatus {
    DRAFT,
    SCHEDULED,
    OPEN,
    CLOSED,
    RESULTS_PUBLISHED,
    CANCELLED;

    public boolean isEditable() {
        return this == DRAFT || this == SCHEDULED;
    }
}
