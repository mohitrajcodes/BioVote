package com.biovote.biometric;

import com.biovote.biometric.dto.PasskeyAssertionPayload;
import com.biovote.biometric.dto.PasskeyRegistrationFinishRequest;
import com.webauthn4j.converter.AttestationObjectConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.data.attestation.AttestationObject;
import com.webauthn4j.data.attestation.authenticator.AAGUID;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData;
import com.webauthn4j.data.attestation.authenticator.EC2COSEKey;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.attestation.statement.NoneAttestationStatement;
import com.webauthn4j.data.extension.authenticator.RegistrationExtensionAuthenticatorOutput;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.List;

/**
 * Real cryptographic WebAuthn (ECDSA P-256 / ES256) test authenticator helper
 * generating standard clientDataJSON, CBOR attestationObject (fmt="none"),
 * authenticatorData flags, and SHA256withECDSA assertions verified by WebAuthn4J.
 */
public final class WebAuthnTestHelper {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ObjectConverter OBJECT_CONVERTER = new ObjectConverter();
    private static final AttestationObjectConverter ATTESTATION_CONVERTER = new AttestationObjectConverter(OBJECT_CONVERTER);

    private WebAuthnTestHelper() {
    }

    public static TestPasskeyAuthenticator newAuthenticator(String rpId, String origin, String userHandle) {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
            kpg.initialize(new ECGenParameterSpec("secp256r1"));
            KeyPair keyPair = kpg.generateKeyPair();
            byte[] credentialId = new byte[32];
            RANDOM.nextBytes(credentialId);
            return new TestPasskeyAuthenticator(rpId, origin, userHandle, credentialId, keyPair);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize EC P-256 test authenticator", ex);
        }
    }

    public static String encodeBase64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] sha256(byte[] input) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(input);
    }

    public static final class TestPasskeyAuthenticator {
        private final String rpId;
        private final String origin;
        private final String userHandle;
        private final byte[] credentialId;
        private final KeyPair keyPair;
        private long signCount = 0L;
        private List<String> transports = List.of("internal", "hybrid");

        private TestPasskeyAuthenticator(String rpId, String origin, String userHandle,
                                         byte[] credentialId, KeyPair keyPair) {
            this.rpId = rpId;
            this.origin = origin;
            this.userHandle = userHandle;
            this.credentialId = credentialId;
            this.keyPair = keyPair;
        }

        public String credentialIdBase64Url() {
            return encodeBase64Url(credentialId);
        }

        public PasskeyRegistrationFinishRequest createRegistrationResponse(String challenge, String label) {
            return createRegistrationResponse(challenge, label, true, this.origin);
        }

        public PasskeyRegistrationFinishRequest createRegistrationResponse(String challenge, String label,
                                                                           boolean userVerified, String customOrigin) {
            try {
                String clientDataJson = "{\"type\":\"webauthn.create\",\"challenge\":\"" + challenge
                        + "\",\"origin\":\"" + customOrigin + "\",\"crossOrigin\":false}";
                byte[] clientDataBytes = clientDataJson.getBytes(StandardCharsets.UTF_8);

                EC2COSEKey coseKey = EC2COSEKey.create((ECPublicKey) keyPair.getPublic(), COSEAlgorithmIdentifier.ES256);
                AttestedCredentialData attestedData = new AttestedCredentialData(AAGUID.ZERO, credentialId, coseKey);

                byte flags = (byte) (AuthenticatorData.BIT_UP
                        | (userVerified ? AuthenticatorData.BIT_UV : 0)
                        | AuthenticatorData.BIT_BE
                        | AuthenticatorData.BIT_BS
                        | AuthenticatorData.BIT_AT);
                byte[] rpIdHash = sha256(rpId.getBytes(StandardCharsets.UTF_8));
                AuthenticatorData<RegistrationExtensionAuthenticatorOutput> authData =
                        new AuthenticatorData<>(rpIdHash, flags, 0L, attestedData);
                AttestationObject attestationObject = new AttestationObject(authData, new NoneAttestationStatement());
                byte[] attestationBytes = ATTESTATION_CONVERTER.convertToBytes(attestationObject);

                String credIdB64 = credentialIdBase64Url();
                return new PasskeyRegistrationFinishRequest(
                        challenge,
                        label,
                        credIdB64,
                        credIdB64,
                        "public-key",
                        new PasskeyRegistrationFinishRequest.AttestationResponse(
                                encodeBase64Url(clientDataBytes),
                                encodeBase64Url(attestationBytes),
                                transports
                        )
                );
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to build registration response", ex);
            }
        }

        public PasskeyAssertionPayload signAssertion(String challenge) {
            signCount++;
            return signAssertion(challenge, true, true, false, this.origin, this.signCount);
        }

        public PasskeyAssertionPayload signAssertion(String challenge, boolean userPresent, boolean userVerified,
                                                     boolean tamperSignature, String customOrigin, long customSignCount) {
            try {
                String clientDataJson = "{\"type\":\"webauthn.get\",\"challenge\":\"" + challenge
                        + "\",\"origin\":\"" + customOrigin + "\",\"crossOrigin\":false}";
                byte[] clientDataBytes = clientDataJson.getBytes(StandardCharsets.UTF_8);
                byte[] clientDataHash = sha256(clientDataBytes);

                byte[] rpIdHash = sha256(rpId.getBytes(StandardCharsets.UTF_8));
                byte flags = (byte) ((userPresent ? AuthenticatorData.BIT_UP : 0)
                        | (userVerified ? AuthenticatorData.BIT_UV : 0)
                        | AuthenticatorData.BIT_BE
                        | AuthenticatorData.BIT_BS);

                ByteBuffer authDataBuf = ByteBuffer.allocate(37);
                authDataBuf.put(rpIdHash);
                authDataBuf.put(flags);
                authDataBuf.putInt((int) customSignCount);
                byte[] authDataBytes = authDataBuf.array();

                ByteBuffer signedData = ByteBuffer.allocate(authDataBytes.length + clientDataHash.length);
                signedData.put(authDataBytes);
                signedData.put(clientDataHash);

                Signature signer = Signature.getInstance("SHA256withECDSA");
                signer.initSign(keyPair.getPrivate());
                signer.update(signedData.array());
                byte[] signatureBytes = signer.sign();

                if (tamperSignature) {
                    signatureBytes[signatureBytes.length - 1] ^= 0x01;
                }

                String credIdB64 = credentialIdBase64Url();
                return new PasskeyAssertionPayload(
                        challenge,
                        credIdB64,
                        credIdB64,
                        encodeBase64Url(clientDataBytes),
                        encodeBase64Url(authDataBytes),
                        encodeBase64Url(signatureBytes),
                        userHandle
                );
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to sign WebAuthn assertion", ex);
            }
        }
    }
}
