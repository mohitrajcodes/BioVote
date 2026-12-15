package com.biovote.organization.dto;

import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;

import java.time.Instant;

public record OrganizationStaffResponse(
        Long userId,
        String fullName,
        String email,
        String memberIdentifier,
        String department,
        String designation,
        Role role,
        AccountStatus accountStatus,
        Instant joinedAt
) {
}
