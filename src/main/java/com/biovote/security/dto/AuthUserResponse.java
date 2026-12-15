package com.biovote.security.dto;

import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.Role;
import com.biovote.voter.entity.VerificationStatus;

public record AuthUserResponse(
        Long userId,
        String fullName,
        String email,
        Role role,
        AccountStatus accountStatus,
        VerificationStatus verificationStatus,
        Long organizationId,
        String organizationName,
        String memberIdentifier
) {
}
