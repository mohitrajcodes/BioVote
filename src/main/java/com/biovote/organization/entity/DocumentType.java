package com.biovote.organization.entity;

public enum DocumentType {
    AUTHORIZATION_LETTER("Institutional Authorization Letter"),
    REGISTRATION_CERTIFICATE("Official Registration / Incorporation Certificate"),
    SIGNATORY_LETTER("Letter Signed by Principal / Director / HR Head / Factory Manager"),
    INSTITUTIONAL_ID("Official Institutional Identity Document"),
    OTHER("Other Supporting Evidence");

    private final String displayName;

    DocumentType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
