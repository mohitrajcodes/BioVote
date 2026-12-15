package com.biovote.organization.dto;

public record ApplicationDashboardStats(
        long totalApplications,
        long pendingApplications,
        long underReviewApplications,
        long needsMoreInfoApplications,
        long approvedApplications,
        long rejectedApplications
) {
}
