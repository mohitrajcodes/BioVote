package com.biovote.organization.entity;

public enum OrganizationType {
    EDUCATIONAL_INSTITUTION("Educational Institution", "Institutional authorization letter and registration/accreditation proof"),
    UNIVERSITY("University", "University charter/recognition document and registrar authorization letter"),
    SCHOOL("School", "School affiliation certificate and Principal/Director authorization letter"),
    COLLEGE("College", "College affiliation proof and Principal/Director authorization letter"),
    FACTORY("Factory", "Factory license/registration and Factory Manager or HR authorization letter"),
    COMPANY("Company", "Certificate of incorporation and HR Head or Director authorization letter"),
    EMPLOYEE_ASSOCIATION("Employee Association", "Association registration certificate and Executive Committee authorization"),
    STUDENT_ASSOCIATION("Student Association", "Dean/Institution recognition letter and association office-bearer authorization"),
    ASSOCIATION("Association", "Association registration and governing board authorization letter"),
    CLUB("Club", "Sponsoring institution recognition letter and club president authorization"),
    OTHER("Other", "Official founding/registration proof and authorized signatory letter");

    private final String displayName;
    private final String documentRequirementHint;

    OrganizationType(String displayName, String documentRequirementHint) {
        this.displayName = displayName;
        this.documentRequirementHint = documentRequirementHint;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDocumentRequirementHint() {
        return documentRequirementHint;
    }
}
