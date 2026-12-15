package com.biovote.organization.entity;

public enum ApplicationStatus {
    PENDING,
    UNDER_REVIEW,
    NEEDS_MORE_INFORMATION,
    APPROVED,
    REJECTED,
    WITHDRAWN;

    public boolean isFinalized() {
        return this == APPROVED || this == REJECTED || this == WITHDRAWN;
    }
}
