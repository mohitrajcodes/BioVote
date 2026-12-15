package com.biovote.biometric.service;

import com.biovote.audit.entity.AuditOutcome;
import com.biovote.audit.service.AuditService;
import com.biovote.biometric.dto.PasskeyAssertionPayload;
import com.biovote.biometric.dto.PasskeyAuthenticationOptionsResponse;
import com.biovote.biometric.dto.PasskeyCredentialSummaryResponse;
import com.biovote.biometric.dto.PasskeyRegistrationFinishRequest;
import com.biovote.biometric.dto.PasskeyRegistrationOptionsRequest;
import com.biovote.biometric.dto.PasskeyRegistrationOptionsResponse;
import com.biovote.biometric.dto.PasskeyRevokeRequest;
import com.biovote.biometric.entity.BiometricCredential;
import com.biovote.biometric.entity.BiometricProviderType;
import com.biovote.biometric.entity.EnrollmentStatus;
import com.biovote.biometric.entity.WebAuthnCeremonyType;
import com.biovote.biometric.entity.WebAuthnChallenge;
import com.biovote.biometric.entity.WebAuthnChallengeStatus;
import com.biovote.biometric.entity.WebAuthnCredential;
import com.biovote.biometric.entity.WebAuthnCredentialStatus;
import com.biovote.biometric.provider.BiometricProvider;
import com.biovote.biometric.repository.BiometricCredentialRepository;
import com.biovote.biometric.repository.WebAuthnChallengeRepository;
import com.biovote.biometric.repository.WebAuthnCredentialRepository;
import com.biovote.common.exception.BiometricException;
import com.biovote.common.exception.BusinessRuleException;
import com.biovote.common.exception.DuplicateResourceException;
import com.biovote.common.exception.ResourceNotFoundException;
import com.biovote.common.exception.UnauthorizedOperationException;
import com.biovote.common.util.TokenHashUtil;
import com.biovote.config.BioVoteProperties;
import com.biovote.election.entity.Election;
import com.biovote.identity.entity.AccountStatus;
import com.biovote.identity.entity.User;
import com.biovote.identity.repository.UserRepository;
import com.biovote.organization.entity.OrganizationMembership;
import com.biovote.organization.repository.OrganizationMembershipRepository;
import com.biovote.security.service.BioVoteUserPrincipal;
import com.biovote.voter.entity.VerificationStatus;
import com.biovote.voter.entity.VoterProfile;
import com.biovote.voter.repository.VoterProfileRepository;
import com.biovote.voting.entity.PollingStation;
import com.webauthn4j.WebAuthnManager;
import com.webauthn4j.converter.AttestedCredentialDataConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.credential.CredentialRecord;
import com.webauthn4j.credential.CredentialRecordImpl;
import com.webauthn4j.data.AuthenticationData;
import com.webauthn4j.data.AuthenticationParameters;
import com.webauthn4j.data.AuthenticationRequest;
import com.webauthn4j.data.AuthenticatorTransport;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.RegistrationData;
import com.webauthn4j.data.RegistrationParameters;
import com.webauthn4j.data.RegistrationRequest;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.server.ServerProperty;
import com.webauthn4j.util.exception.WebAuthnException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class WebAuthnService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final List<PublicKeyCredentialParameters> SUPPORTED_PUB_KEY_PARAMS = List.of(
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES256),
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES384),
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES512),
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.RS256),
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.EdDSA)
    );

    private final WebAuthnCredentialRepository credentialRepository;
    private final WebAuthnChallengeRepository challengeRepository;
    private final BiometricCredentialRepository summaryCredentialRepository;
    private final VoterProfileRepository voterProfileRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final BiometricService biometricService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final BioVoteProperties properties;
    private final Clock clock;
    private final TransactionTemplate requiresNewTx;

    private final ObjectConverter objectConverter = new ObjectConverter();
    private final WebAuthnManager webAuthnManager = WebAuthnManager.createNonStrictWebAuthnManager(objectConverter);
    private final AttestedCredentialDataConverter attestedCredentialDataConverter =
            new AttestedCredentialDataConverter(objectConverter);

    public WebAuthnService(WebAuthnCredentialRepository credentialRepository,
                           WebAuthnChallengeRepository challengeRepository,
                           BiometricCredentialRepository summaryCredentialRepository,
                           VoterProfileRepository voterProfileRepository,
                           OrganizationMembershipRepository membershipRepository,
                           UserRepository userRepository,
                           BiometricService biometricService,
                           AuditService auditService,
                           PasswordEncoder passwordEncoder,
                           BioVoteProperties properties,
                           Clock clock,
                           PlatformTransactionManager transactionManager) {
        this.credentialRepository = credentialRepository;
        this.challengeRepository = challengeRepository;
        this.summaryCredentialRepository = summaryCredentialRepository;
        this.voterProfileRepository = voterProfileRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.biometricService = biometricService;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional
    public PasskeyRegistrationOptionsResponse startRegistration(Long userId,
                                                              PasskeyRegistrationOptionsRequest request,
                                                              String sessionId) {
        ensureWebAuthnProviderReady();
        VoterProfile voter = voterProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found"));

        if (voter.getUser().getAccountStatus() != AccountStatus.ACTIVE
                || voter.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new BusinessRuleException(
                    "Your voter account must be approved by an administrator before registering a passkey.",
                    "VOTER_NOT_VERIFIED"
            );
        }

        String userHandle = ensureUserHandle(voter);
        String challenge = generateRandomBase64Url(32);
        Instant now = clock.instant();
        long ttlSeconds = Math.max(30L, properties.getWebauthn().getChallengeTtlSeconds());
        Instant expiresAt = now.plusSeconds(ttlSeconds);

        challengeRepository.cancelPendingForVoterAndCeremony(voter.getId(), WebAuthnCeremonyType.REGISTRATION);
        challengeRepository.save(new WebAuthnChallenge(
                challenge,
                WebAuthnCeremonyType.REGISTRATION,
                voter,
                userHandle,
                null,
                null,
                voter.getUser(),
                computeSessionBindingHash(sessionId, userId),
                now,
                expiresAt
        ));

        String attachment = normalizeAuthenticatorAttachment(
                request != null ? request.authenticatorAttachment() : null);

        List<PasskeyRegistrationOptionsResponse.CredentialDescriptor> excludeCredentials = credentialRepository
                .findByVoterIdAndStatusOrderByCreatedAtDesc(voter.getId(), WebAuthnCredentialStatus.ACTIVE)
                .stream()
                .map(c -> new PasskeyRegistrationOptionsResponse.CredentialDescriptor(
                        "public-key",
                        c.getCredentialId(),
                        splitTransports(c.getTransports())
                ))
                .toList();

        return new PasskeyRegistrationOptionsResponse(
                challenge,
                new PasskeyRegistrationOptionsResponse.RelyingPartyInfo(
                        properties.getWebauthn().getRpId().trim(),
                        properties.getWebauthn().getRpName().trim()
                ),
                new PasskeyRegistrationOptionsResponse.UserInfo(
                        userHandle,
                        voter.getUser().getEmail(),
                        voter.getUser().getFullName()
                ),
                SUPPORTED_PUB_KEY_PARAMS.stream()
                        .map(p -> new PasskeyRegistrationOptionsResponse.PubKeyCredParam("public-key", p.getAlg().getValue()))
                        .toList(),
                ttlSeconds * 1000L,
                "none",
                new PasskeyRegistrationOptionsResponse.AuthenticatorSelection(
                        attachment,
                        "preferred",
                        false,
                        "required"
                ),
                excludeCredentials
        );
    }

    @Transactional
    public PasskeyCredentialSummaryResponse finishRegistration(Long userId,
                                                             PasskeyRegistrationFinishRequest request,
                                                             String sessionId,
                                                             String actorEmail) {
        ensureWebAuthnProviderReady();
        VoterProfile voter = voterProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found"));

        if (voter.getUser().getAccountStatus() != AccountStatus.ACTIVE
                || voter.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new BusinessRuleException(
                    "Only verified active voters may register passkeys.",
                    "VOTER_NOT_VERIFIED"
            );
        }

        if (!"public-key".equals(request.type())) {
            throw new BiometricException("Invalid WebAuthn credential type", HttpStatus.BAD_REQUEST, "INVALID_CREDENTIAL_TYPE");
        }

        WebAuthnChallenge challengeEntity = consumeAndVerifyChallenge(
                request.challenge(),
                WebAuthnCeremonyType.REGISTRATION,
                voter.getId(),
                userId,
                null,
                null,
                sessionId
        );

        byte[] challengeBytes = decodeBase64Url(challengeEntity.getChallenge(), "challenge");
        byte[] clientDataBytes = decodeBase64Url(request.response().clientDataJSON(), "clientDataJSON");
        byte[] attestationObjectBytes = decodeBase64Url(request.response().attestationObject(), "attestationObject");
        byte[] rawIdBytes = decodeBase64Url(request.rawId(), "rawId");
        Set<String> transports = request.response().transports() == null
                ? Collections.emptySet()
                : request.response().transports().stream()
                        .filter(t -> t != null && !t.isBlank())
                        .map(String::trim)
                        .collect(Collectors.toSet());

        ServerProperty serverProperty = buildServerProperty(challengeBytes);
        RegistrationRequest registrationRequest = new RegistrationRequest(
                attestationObjectBytes,
                clientDataBytes,
                null,
                transports
        );
        RegistrationParameters registrationParameters = new RegistrationParameters(
                serverProperty,
                SUPPORTED_PUB_KEY_PARAMS,
                properties.getWebauthn().isRequireUserVerification(),
                true
        );

        Long voterOrgId = resolveVoterOrgId(voter);
        RegistrationData registrationData;
        try {
            registrationData = webAuthnManager.validate(registrationRequest, registrationParameters);
        } catch (WebAuthnException ex) {
            auditService.recordDetached(
                    userId,
                    voterOrgId,
                    actorEmail,
                    "PASSKEY_REGISTRATION_FAILED",
                    "VOTER_PROFILE",
                    String.valueOf(voter.getId()),
                    AuditOutcome.FAILURE,
                    "reason=" + sanitizeErrorReason(ex.getMessage())
            );
            throw new BiometricException(
                    "Passkey registration verification failed: " + ex.getMessage(),
                    HttpStatus.BAD_REQUEST,
                    "WEBAUTHN_REGISTRATION_FAILED"
            );
        }

        AuthenticatorData<?> authData = registrationData.getAttestationObject().getAuthenticatorData();
        AttestedCredentialData attestedData = authData.getAttestedCredentialData();
        if (attestedData == null) {
            throw new BiometricException("Authenticator did not return attested credential data",
                    HttpStatus.BAD_REQUEST, "WEBAUTHN_MISSING_ATTESTED_DATA");
        }

        if (properties.getWebauthn().isRequireUserVerification() && !authData.isFlagUV()) {
            throw new BiometricException(
                    "Device user verification (Touch ID / biometric / PIN) is required to register a passkey.",
                    HttpStatus.BAD_REQUEST,
                    "USER_VERIFICATION_REQUIRED"
            );
        }

        if (!MessageDigest.isEqual(attestedData.getCredentialId(), rawIdBytes)) {
            throw new BiometricException("Credential ID mismatch in registration response",
                    HttpStatus.BAD_REQUEST, "CREDENTIAL_ID_MISMATCH");
        }

        String credentialIdB64 = encodeBase64Url(attestedData.getCredentialId());
        if (!credentialIdB64.equals(request.id())) {
            throw new BiometricException("Credential ID format mismatch",
                    HttpStatus.BAD_REQUEST, "CREDENTIAL_ID_MISMATCH");
        }

        if (credentialRepository.existsByCredentialId(credentialIdB64)) {
            throw new DuplicateResourceException(
                    "This passkey credential is already registered.",
                    "DUPLICATE_PASSKEY_CREDENTIAL"
            );
        }

        byte[] attestedBytes = attestedCredentialDataConverter.convert(attestedData);
        byte[] cosePublicKeyBytes = objectConverter.getCborConverter().writeValueAsBytes(attestedData.getCOSEKey());
        String transportsCsv = String.join(",", transports.stream().sorted().toList());
        String label = (request.label() != null && !request.label().isBlank())
                ? request.label().trim()
                : "Device Passkey";

        WebAuthnCredential saved = credentialRepository.save(new WebAuthnCredential(
                voter,
                credentialIdB64,
                challengeEntity.getUserHandle(),
                label,
                cosePublicKeyBytes,
                attestedBytes,
                attestedData.getAaguid() != null ? attestedData.getAaguid().toString() : null,
                registrationData.getAttestationObject().getFormat(),
                transportsCsv,
                authData.isFlagBE(),
                authData.isFlagBS(),
                authData.isFlagUV(),
                authData.getSignCount()
        ));

        syncBiometricSummaryEnrolled(voter, saved);

        auditService.record(
                userId,
                voterOrgId,
                actorEmail,
                "PASSKEY_REGISTERED",
                "WEBAUTHN_CREDENTIAL",
                String.valueOf(saved.getId()),
                AuditOutcome.SUCCESS,
                "label=" + label + ",transports=" + transportsCsv
        );

        return PasskeyCredentialSummaryResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PasskeyCredentialSummaryResponse> listPasskeysForUser(Long userId) {
        VoterProfile voter = voterProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found"));
        return credentialRepository.findByVoterIdOrderByCreatedAtDesc(voter.getId()).stream()
                .map(PasskeyCredentialSummaryResponse::from)
                .toList();
    }

    @Transactional
    public PasskeyAuthenticationOptionsResponse startCredentialManagementChallenge(Long userId, String sessionId) {
        ensureWebAuthnProviderReady();
        VoterProfile voter = voterProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found"));
        List<WebAuthnCredential> activeCreds = credentialRepository
                .findByVoterIdAndStatusOrderByCreatedAtDesc(voter.getId(), WebAuthnCredentialStatus.ACTIVE);
        if (activeCreds.isEmpty()) {
            throw new BusinessRuleException("No active passkeys registered for this account", "NO_ACTIVE_PASSKEY");
        }

        String challenge = generateRandomBase64Url(32);
        Instant now = clock.instant();
        long ttlSeconds = Math.max(30L, properties.getWebauthn().getChallengeTtlSeconds());

        challengeRepository.cancelPendingForVoterAndCeremony(voter.getId(), WebAuthnCeremonyType.CREDENTIAL_MANAGE);
        challengeRepository.save(new WebAuthnChallenge(
                challenge,
                WebAuthnCeremonyType.CREDENTIAL_MANAGE,
                voter,
                voter.getWebauthnUserHandle(),
                null,
                null,
                voter.getUser(),
                computeSessionBindingHash(sessionId, userId),
                now,
                now.plusSeconds(ttlSeconds)
        ));

        return new PasskeyAuthenticationOptionsResponse(
                challenge,
                properties.getWebauthn().getRpId().trim(),
                ttlSeconds * 1000L,
                "required",
                activeCreds.stream()
                        .map(c -> new PasskeyAuthenticationOptionsResponse.AllowCredentialDescriptor(
                                "public-key", c.getCredentialId()))
                        .toList()
        );
    }

    @Transactional
    public PasskeyCredentialSummaryResponse revokePasskey(Long userId,
                                                          Long credentialRowId,
                                                          PasskeyRevokeRequest request,
                                                          String sessionId,
                                                          String actorEmail) {
        VoterProfile voter = voterProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Voter profile not found"));
        WebAuthnCredential target = credentialRepository.findById(credentialRowId)
                .orElseThrow(() -> new ResourceNotFoundException("Passkey credential not found"));

        if (!target.getVoter().getId().equals(voter.getId())) {
            throw new UnauthorizedOperationException("You do not have permission to revoke another voter's passkey");
        }
        if (target.getStatus() == WebAuthnCredentialStatus.REVOKED) {
            throw new BusinessRuleException("Passkey is already revoked", "CREDENTIAL_ALREADY_REVOKED");
        }

        // Require reauthentication via active passkey assertion OR current account password
        boolean reauthenticated = false;
        if (request != null && request.assertion() != null) {
            verifyAssertionInternal(
                    voter,
                    request.assertion(),
                    WebAuthnCeremonyType.CREDENTIAL_MANAGE,
                    userId,
                    null,
                    null,
                    sessionId,
                    actorEmail
            );
            reauthenticated = true;
        } else if (request != null && request.currentPassword() != null && !request.currentPassword().isBlank()) {
            if (!passwordEncoder.matches(request.currentPassword(), voter.getUser().getPasswordHash())) {
                throw new UnauthorizedOperationException("Current password is incorrect; passkey revocation denied.");
            }
            reauthenticated = true;
        }

        if (!reauthenticated) {
            throw new BusinessRuleException(
                    "Reauthentication with a passkey or your current password is required to revoke a credential.",
                    HttpStatus.UNAUTHORIZED,
                    "REAUTHENTICATION_REQUIRED"
            );
        }

        Instant now = clock.instant();
        String reason = (request != null && request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : "Revoked by voter";

        target.setStatus(WebAuthnCredentialStatus.REVOKED);
        target.setRevokedAt(now);
        target.setRevokedBy(voter.getUser());
        target.setRevocationReason(reason);
        WebAuthnCredential saved = credentialRepository.save(target);

        long remainingActive = credentialRepository.countByVoterIdAndStatus(voter.getId(), WebAuthnCredentialStatus.ACTIVE);
        if (remainingActive == 0) {
            summaryCredentialRepository.findByVoterId(voter.getId()).ifPresent(summary -> {
                summary.setEnrollmentStatus(EnrollmentStatus.RESET_REQUIRED);
                summary.setSimulationPinHash(null);
                summaryCredentialRepository.save(summary);
            });
        }

        auditService.record(
                userId,
                resolveVoterOrgId(voter),
                actorEmail,
                "PASSKEY_REVOKED",
                "WEBAUTHN_CREDENTIAL",
                String.valueOf(saved.getId()),
                AuditOutcome.SUCCESS,
                "remainingActive=" + remainingActive
        );

        return PasskeyCredentialSummaryResponse.from(saved);
    }

    @Transactional
    public PasskeyAuthenticationOptionsResponse startVotingVerificationChallenge(VoterProfile voter,
                                                                               Election election,
                                                                               PollingStation station,
                                                                               BioVoteUserPrincipal officer,
                                                                               String sessionId) {
        ensureWebAuthnProviderReady();
        List<WebAuthnCredential> activeCreds = credentialRepository
                .findByVoterIdAndStatusOrderByCreatedAtDesc(voter.getId(), WebAuthnCredentialStatus.ACTIVE);
        if (activeCreds.isEmpty()) {
            auditService.recordDetached(
                    officer.getUserId(),
                    election.getOrganization().getId(),
                    officer.getUsername(),
                    "BIOMETRIC_VERIFICATION",
                    "VOTER_PROFILE",
                    String.valueOf(voter.getId()),
                    AuditOutcome.FAILURE,
                    "reason=NO_ACTIVE_PASSKEY"
            );
            throw new BiometricException(
                    "Voter has no active WebAuthn Passkey registered. Register a Touch ID or device passkey in the Voter Portal.",
                    HttpStatus.BAD_REQUEST,
                    "BIOMETRIC_NOT_ENROLLED"
            );
        }

        Instant now = clock.instant();
        long ttlSeconds = Math.max(30L, properties.getWebauthn().getChallengeTtlSeconds());
        String challenge = generateRandomBase64Url(32);

        challengeRepository.expireStaleForStation(station.getId(), now);
        challengeRepository.cancelPendingForVoterAndCeremony(voter.getId(), WebAuthnCeremonyType.VOTING_VERIFICATION);
        challengeRepository.save(new WebAuthnChallenge(
                challenge,
                WebAuthnCeremonyType.VOTING_VERIFICATION,
                voter,
                voter.getWebauthnUserHandle(),
                election,
                station,
                userRepository.findById(officer.getUserId()).orElseThrow(),
                computeSessionBindingHash(sessionId, officer.getUserId()),
                now,
                now.plusSeconds(ttlSeconds)
        ));

        return new PasskeyAuthenticationOptionsResponse(
                challenge,
                properties.getWebauthn().getRpId().trim(),
                ttlSeconds * 1000L,
                "required",
                // Intentionally omit transport restrictions so browsers can offer BOTH Touch ID AND cross-device QR flow
                activeCreds.stream()
                        .map(c -> new PasskeyAuthenticationOptionsResponse.AllowCredentialDescriptor(
                                "public-key", c.getCredentialId()))
                        .toList()
        );
    }

    @Transactional
    public WebAuthnCredential verifyVotingAssertion(VoterProfile voter,
                                                    Election election,
                                                    PollingStation station,
                                                    PasskeyAssertionPayload assertion,
                                                    BioVoteUserPrincipal officer,
                                                    String sessionId) {
        ensureWebAuthnProviderReady();
        return verifyAssertionInternal(
                voter,
                assertion,
                WebAuthnCeremonyType.VOTING_VERIFICATION,
                officer.getUserId(),
                election.getId(),
                station.getId(),
                sessionId,
                officer.getUsername()
        );
    }

    private WebAuthnCredential verifyAssertionInternal(VoterProfile voter,
                                                       PasskeyAssertionPayload assertion,
                                                       WebAuthnCeremonyType expectedCeremony,
                                                       Long initiatorUserId,
                                                       Long expectedElectionId,
                                                       Long expectedStationId,
                                                       String sessionId,
                                                       String actorEmail) {
        Long orgId = resolveVoterOrgId(voter);
        WebAuthnChallenge challengeEntity = consumeAndVerifyChallenge(
                assertion.challenge(),
                expectedCeremony,
                voter.getId(),
                initiatorUserId,
                expectedElectionId,
                expectedStationId,
                sessionId
        );

        WebAuthnCredential credential = credentialRepository.findWithVoterByCredentialId(assertion.credentialId().trim())
                .orElseThrow(() -> {
                    recordVerificationFailure(initiatorUserId, orgId, voter.getId(), actorEmail, "UNREGISTERED_CREDENTIAL");
                    return new BiometricException(
                            "Presented passkey is not registered in BioVote.",
                            HttpStatus.UNAUTHORIZED,
                            "UNREGISTERED_CREDENTIAL"
                    );
                });

        if (credential.getStatus() != WebAuthnCredentialStatus.ACTIVE) {
            recordVerificationFailure(initiatorUserId, orgId, voter.getId(), actorEmail, "CREDENTIAL_REVOKED");
            throw new BiometricException(
                    "Presented passkey has been revoked and cannot be used to authenticate.",
                    HttpStatus.UNAUTHORIZED,
                    "CREDENTIAL_REVOKED"
            );
        }

        if (!credential.getVoter().getId().equals(voter.getId())) {
            recordVerificationFailure(initiatorUserId, orgId, voter.getId(), actorEmail, "CROSS_VOTER_CREDENTIAL");
            throw new BiometricException(
                    "Presented passkey does not belong to the identified voter.",
                    HttpStatus.FORBIDDEN,
                    "CROSS_VOTER_CREDENTIAL_REJECTED"
            );
        }

        byte[] rawIdBytes = decodeBase64Url(assertion.rawId(), "rawId");
        byte[] credIdBytes = decodeBase64Url(credential.getCredentialId(), "credentialId");
        if (!MessageDigest.isEqual(credIdBytes, rawIdBytes)) {
            throw new BiometricException("Credential ID mismatch in authentication assertion",
                    HttpStatus.BAD_REQUEST, "CREDENTIAL_ID_MISMATCH");
        }

        byte[] challengeBytes = decodeBase64Url(challengeEntity.getChallenge(), "challenge");
        byte[] authenticatorDataBytes = decodeBase64Url(assertion.authenticatorData(), "authenticatorData");
        byte[] clientDataBytes = decodeBase64Url(assertion.clientDataJSON(), "clientDataJSON");
        byte[] signatureBytes = decodeBase64Url(assertion.signature(), "signature");
        byte[] userHandleBytes = (assertion.userHandle() != null && !assertion.userHandle().isBlank())
                ? decodeBase64Url(assertion.userHandle(), "userHandle")
                : null;

        if (userHandleBytes != null && voter.getWebauthnUserHandle() != null) {
            byte[] expectedHandle = decodeBase64Url(voter.getWebauthnUserHandle(), "expectedUserHandle");
            if (!MessageDigest.isEqual(expectedHandle, userHandleBytes)) {
                recordVerificationFailure(initiatorUserId, orgId, voter.getId(), actorEmail, "USER_HANDLE_MISMATCH");
                throw new BiometricException(
                        "Authenticator user handle does not match the identified voter.",
                        HttpStatus.FORBIDDEN,
                        "USER_HANDLE_MISMATCH"
                );
            }
        }

        AttestedCredentialData attestedData = attestedCredentialDataConverter.convert(credential.getAttestedCredentialData());
        Set<AuthenticatorTransport> transportSet = splitTransports(credential.getTransports()).stream()
                .map(AuthenticatorTransport::create)
                .collect(Collectors.toSet());

        CredentialRecord credentialRecord = new CredentialRecordImpl(
                null,
                credential.isUserVerifiedOnEnroll(),
                credential.isBackupEligible(),
                credential.isBackupState(),
                credential.getSignCount(),
                attestedData,
                null,
                null,
                null,
                transportSet
        );

        ServerProperty serverProperty = buildServerProperty(challengeBytes);
        AuthenticationRequest authRequest = new AuthenticationRequest(
                credIdBytes,
                userHandleBytes,
                authenticatorDataBytes,
                clientDataBytes,
                null,
                signatureBytes
        );
        AuthenticationParameters authParameters = new AuthenticationParameters(
                serverProperty,
                credentialRecord,
                List.of(credIdBytes),
                properties.getWebauthn().isRequireUserVerification(),
                true
        );

        AuthenticationData authData;
        try {
            authData = webAuthnManager.validate(authRequest, authParameters);
        } catch (WebAuthnException ex) {
            recordVerificationFailure(initiatorUserId, orgId, voter.getId(), actorEmail,
                    "CRYPTO_VERIFY_FAILED:" + sanitizeErrorReason(ex.getMessage()));
            throw new BiometricException(
                    "Passkey biometric verification failed: " + ex.getMessage(),
                    HttpStatus.UNAUTHORIZED,
                    "BIOMETRIC_VERIFICATION_FAILED"
            );
        }

        AuthenticatorData<?> parsedAuthData = authData.getAuthenticatorData();
        if (!parsedAuthData.isFlagUP()) {
            recordVerificationFailure(initiatorUserId, orgId, voter.getId(), actorEmail, "USER_PRESENCE_MISSING");
            throw new BiometricException("User presence verification was not confirmed.",
                    HttpStatus.UNAUTHORIZED, "USER_PRESENCE_REQUIRED");
        }
        if (properties.getWebauthn().isRequireUserVerification() && !parsedAuthData.isFlagUV()) {
            recordVerificationFailure(initiatorUserId, orgId, voter.getId(), actorEmail, "USER_VERIFICATION_MISSING");
            throw new BiometricException("Device biometric / user verification (UV) flag is required.",
                    HttpStatus.UNAUTHORIZED, "USER_VERIFICATION_REQUIRED");
        }

        long returnedSignCount = parsedAuthData.getSignCount();
        long storedSignCount = credential.getSignCount();
        if ((storedSignCount > 0 || returnedSignCount > 0) && returnedSignCount <= storedSignCount) {
            recordVerificationFailure(initiatorUserId, orgId, voter.getId(), actorEmail, "SIGN_COUNT_ANOMALY");
            throw new BiometricException(
                    "Authenticator signature counter anomaly detected; authentication rejected.",
                    HttpStatus.UNAUTHORIZED,
                    "SIGN_COUNTER_ANOMALY"
            );
        }

        Instant now = clock.instant();
        credential.setSignCount(returnedSignCount);
        credential.setLastUsedAt(now);
        WebAuthnCredential updated = credentialRepository.save(credential);

        auditService.record(
                initiatorUserId,
                orgId,
                actorEmail,
                "BIOMETRIC_VERIFICATION",
                "VOTER_PROFILE",
                String.valueOf(voter.getId()),
                AuditOutcome.SUCCESS,
                "provider=WEBAUTHN_PASSKEY,ceremony=" + expectedCeremony + ",credRowId=" + updated.getId()
        );

        return updated;
    }

    private WebAuthnChallenge consumeAndVerifyChallenge(String challenge,
                                                        WebAuthnCeremonyType expectedType,
                                                        Long expectedVoterId,
                                                        Long expectedInitiatorId,
                                                        Long expectedElectionId,
                                                        Long expectedStationId,
                                                        String sessionId) {
        WebAuthnChallenge challengeEntity = challengeRepository.findWithDetailsByChallenge(challenge.trim())
                .orElseThrow(() -> new BiometricException(
                        "Invalid or unknown WebAuthn challenge.",
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_WEBAUTHN_CHALLENGE"
                ));

        if (challengeEntity.getCeremonyType() != expectedType
                || !challengeEntity.getVoter().getId().equals(expectedVoterId)
                || !challengeEntity.getInitiatedByUser().getId().equals(expectedInitiatorId)) {
            throw new BiometricException(
                    "WebAuthn challenge does not match the current ceremony or voter.",
                    HttpStatus.FORBIDDEN,
                    "WEBAUTHN_CHALLENGE_MISMATCH"
            );
        }

        if (expectedElectionId != null
                && (challengeEntity.getElection() == null || !challengeEntity.getElection().getId().equals(expectedElectionId))) {
            throw new BiometricException("WebAuthn challenge does not match the selected election.",
                    HttpStatus.FORBIDDEN, "WEBAUTHN_CHALLENGE_MISMATCH");
        }

        if (expectedStationId != null
                && (challengeEntity.getPollingStation() == null || !challengeEntity.getPollingStation().getId().equals(expectedStationId))) {
            throw new BiometricException("WebAuthn challenge does not match the assigned polling station.",
                    HttpStatus.FORBIDDEN, "WEBAUTHN_CHALLENGE_MISMATCH");
        }

        String expectedSessionHash = computeSessionBindingHash(sessionId, expectedInitiatorId);
        if (!MessageDigest.isEqual(
                challengeEntity.getSessionBindingHash().getBytes(StandardCharsets.UTF_8),
                expectedSessionHash.getBytes(StandardCharsets.UTF_8))) {
            throw new BiometricException(
                    "WebAuthn challenge belongs to a different browser session.",
                    HttpStatus.FORBIDDEN,
                    "WEBAUTHN_SESSION_MISMATCH"
            );
        }

        Instant now = clock.instant();
        // Burn challenge in its own independent transaction so failed/tampered assertions cannot replay the same challenge
        Integer consumed = requiresNewTx.execute(status -> challengeRepository.consumeAtomically(challengeEntity.getId(), now));
        if (consumed == null || consumed == 0) {
            if (challengeEntity.getStatus() == WebAuthnChallengeStatus.CONSUMED) {
                throw new BiometricException(
                        "WebAuthn challenge has already been consumed and cannot be replayed.",
                        HttpStatus.CONFLICT,
                        "WEBAUTHN_CHALLENGE_REUSED"
                );
            }
            if (!now.isBefore(challengeEntity.getExpiresAt())) {
                requiresNewTx.executeWithoutResult(status -> {
                    challengeEntity.setStatus(WebAuthnChallengeStatus.EXPIRED);
                    challengeRepository.save(challengeEntity);
                });
                throw new BiometricException(
                        "WebAuthn challenge has expired. Please initiate verification again.",
                        HttpStatus.GONE,
                        "WEBAUTHN_CHALLENGE_EXPIRED"
                );
            }
            throw new BiometricException(
                    "WebAuthn challenge is no longer active (" + challengeEntity.getStatus() + ").",
                    HttpStatus.BAD_REQUEST,
                    "WEBAUTHN_CHALLENGE_INVALID"
            );
        }

        return challengeEntity;
    }

    private void ensureWebAuthnProviderReady() {
        BiometricProvider activeProvider = biometricService.getActiveProvider();
        if (activeProvider.getProviderType() != BiometricProviderType.WEBAUTHN_PASSKEY || !activeProvider.isAvailable()) {
            throw new BiometricException(
                    activeProvider.getProviderName() + " is not available. WebAuthn Passkey provider is not active.",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "BIOMETRIC_HARDWARE_UNAVAILABLE"
            );
        }
    }

    private ServerProperty buildServerProperty(byte[] challengeBytes) {
        Set<Origin> origins = properties.getWebauthn().getAllowedOrigins().stream()
                .filter(s -> s != null && !s.isBlank())
                .map(s -> Origin.create(s.trim()))
                .collect(Collectors.toSet());
        if (origins.isEmpty()) {
            throw new IllegalStateException("No allowed WebAuthn origins are configured");
        }
        return ServerProperty.builder()
                .origins(origins)
                .rpId(properties.getWebauthn().getRpId().trim())
                .challenge(new DefaultChallenge(challengeBytes))
                .build();
    }

    private String ensureUserHandle(VoterProfile voter) {
        if (voter.getWebauthnUserHandle() != null && !voter.getWebauthnUserHandle().isBlank()) {
            return voter.getWebauthnUserHandle();
        }
        String handle = generateRandomBase64Url(32);
        voter.setWebauthnUserHandle(handle);
        voterProfileRepository.save(voter);
        return handle;
    }

    private void syncBiometricSummaryEnrolled(VoterProfile voter, WebAuthnCredential latest) {
        String preview = "PK-" + (latest.getCredentialId().length() > 10
                ? latest.getCredentialId().substring(0, 10)
                : latest.getCredentialId());
        BiometricCredential summary = summaryCredentialRepository.findByVoterId(voter.getId()).orElse(null);
        if (summary != null) {
            summary.setProviderType(BiometricProviderType.WEBAUTHN_PASSKEY);
            summary.setCredentialReference(preview);
            summary.setSimulationPinHash(null);
            summary.setEnrollmentStatus(EnrollmentStatus.ENROLLED);
            summary.setEnrolledAt(clock.instant());
            summaryCredentialRepository.save(summary);
        } else {
            summaryCredentialRepository.save(new BiometricCredential(
                    voter,
                    BiometricProviderType.WEBAUTHN_PASSKEY,
                    preview,
                    null,
                    EnrollmentStatus.ENROLLED
            ));
        }
    }

    private String normalizeAuthenticatorAttachment(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String val = raw.trim().toLowerCase();
        if ("platform".equals(val) || "cross-platform".equals(val)) {
            return val;
        }
        return null;
    }

    private List<String> splitTransports(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String computeSessionBindingHash(String sessionId, Long initiatorUserId) {
        String effectiveSession = (sessionId != null && !sessionId.isBlank()) ? sessionId.trim() : "NO_HTTP_SESSION";
        return TokenHashUtil.sha256Hex(effectiveSession + ":" + initiatorUserId);
    }

    private Long resolveVoterOrgId(VoterProfile voter) {
        return membershipRepository.findPrimaryWithDetailsByUserId(voter.getUser().getId())
                .map(m -> m.getOrganization().getId())
                .orElse(null);
    }

    private void recordVerificationFailure(Long actorId, Long orgId, Long voterId, String actorEmail, String reason) {
        auditService.recordDetached(
                actorId,
                orgId,
                actorEmail,
                "BIOMETRIC_VERIFICATION",
                "VOTER_PROFILE",
                String.valueOf(voterId),
                AuditOutcome.FAILURE,
                "provider=WEBAUTHN_PASSKEY,reason=" + reason
        );
    }

    private String sanitizeErrorReason(String msg) {
        if (msg == null) {
            return "VERIFICATION_ERROR";
        }
        String clean = msg.replaceAll("[\\r\\n]+", " ");
        return clean.length() > 140 ? clean.substring(0, 140) : clean;
    }

    private String generateRandomBase64Url(int byteLen) {
        byte[] buf = new byte[byteLen];
        SECURE_RANDOM.nextBytes(buf);
        return encodeBase64Url(buf);
    }

    private String encodeBase64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private byte[] decodeBase64Url(String value, String fieldName) {
        try {
            return Base64.getUrlDecoder().decode(value.trim());
        } catch (IllegalArgumentException ex) {
            throw new BiometricException("Invalid Base64URL encoding for " + fieldName,
                    HttpStatus.BAD_REQUEST, "INVALID_WEBAUTHN_PAYLOAD");
        }
    }
}
