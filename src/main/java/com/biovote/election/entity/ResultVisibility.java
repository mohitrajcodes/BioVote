package com.biovote.election.entity;

public enum ResultVisibility {
    PRIVATE("Private — Authorized election admins and eligible voters only"),
    ORGANIZATION_MEMBERS("Organization Members — Authenticated members of this organization"),
    PUBLIC("Public — Accessible to anyone with the published result link");

    private final String description;

    ResultVisibility(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
