package com.biovote.election.entity;

public enum ElectionCategory {
    CLASS_REPRESENTATIVE("Class Representative Election"),
    STUDENT_COUNCIL("Student Council Election"),
    DEPARTMENT("Department Election"),
    CLUB("Club & Society Election"),
    UNION_REPRESENTATIVE("Union Representative Election"),
    ORGANIZATIONAL("Organizational Election"),
    CUSTOM("Custom Election");

    private final String displayName;

    ElectionCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
