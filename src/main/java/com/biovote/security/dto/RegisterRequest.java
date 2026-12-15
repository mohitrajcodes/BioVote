package com.biovote.security.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150, message = "Full name must not exceed 150 characters")
        String fullName,

        @NotBlank(message = "Email address is required")
        @Email(message = "Please enter a valid email address")
        @Size(max = 160)
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
        String password,

        @NotBlank(message = "Please confirm your password")
        String confirmPassword,

        @NotBlank(message = "Student or Employee ID is required")
        @Size(max = 60, message = "Student/Employee ID must not exceed 60 characters")
        String memberIdentifier,

        @NotNull(message = "Organization is required")
        Long organizationId,

        @NotBlank(message = "Department is required")
        @Size(max = 120, message = "Department must not exceed 120 characters")
        String department,

        @NotBlank(message = "Class or designation is required")
        @Size(max = 120, message = "Class or designation must not exceed 120 characters")
        String designation,

        @Size(max = 30, message = "Phone number must not exceed 30 characters")
        String phoneNumber
) {
}
