package com.biovote.biometric.dto;

import java.util.List;

public record PasskeyAuthenticationOptionsResponse(
        String challenge,
        String rpId,
        long timeout,
        String userVerification,
        List<AllowCredentialDescriptor> allowCredentials
) {
    public record AllowCredentialDescriptor(String type, String id) {
    }
}
