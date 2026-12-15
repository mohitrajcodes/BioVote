package com.biovote.biometric.dto;

import java.util.List;

public record PasskeyRegistrationOptionsResponse(
        String challenge,
        RelyingPartyInfo rp,
        UserInfo user,
        List<PubKeyCredParam> pubKeyCredParams,
        long timeout,
        String attestation,
        AuthenticatorSelection authenticatorSelection,
        List<CredentialDescriptor> excludeCredentials
) {
    public record RelyingPartyInfo(String id, String name) {
    }

    public record UserInfo(String id, String name, String displayName) {
    }

    public record PubKeyCredParam(String type, long alg) {
    }

    public record AuthenticatorSelection(
            String authenticatorAttachment,
            String residentKey,
            boolean requireResidentKey,
            String userVerification
    ) {
    }

    public record CredentialDescriptor(String type, String id, List<String> transports) {
    }
}
