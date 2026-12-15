package com.biovote.organization.dto;

import com.biovote.identity.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrgStaffRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150)
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Valid email is required")
        @Size(max = 160)
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be 8 to 100 characters")
        String password,

        @NotBlank(message = "Staff identifier is required")
        @Size(max = 60)
        String memberIdentifier,

        @NotBlank(message = "Department is required")
        @Size(max = 120)
        String department,

        @NotBlank(message = "Designation is required")
        @Size(max = 120)
        String designation,

        @NotNull(message = "Role is required")
        Role role
) {
}
