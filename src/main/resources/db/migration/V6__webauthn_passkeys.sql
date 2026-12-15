-- BioVote V6: WebAuthn / FIDO2 Passkey Credentials & Single-Use Challenges (Replaces Simulated Biometrics)

ALTER TABLE voter_profiles
    ADD COLUMN IF NOT EXISTS webauthn_user_handle VARCHAR(128);

CREATE UNIQUE INDEX IF NOT EXISTS uq_voter_profiles_webauthn_handle
    ON voter_profiles (webauthn_user_handle)
    WHERE webauthn_user_handle IS NOT NULL;

CREATE TABLE webauthn_credentials (
    id BIGSERIAL PRIMARY KEY,
    voter_id BIGINT NOT NULL REFERENCES voter_profiles(id) ON DELETE CASCADE,
    credential_id VARCHAR(512) NOT NULL UNIQUE,
    user_handle VARCHAR(128) NOT NULL,
    label VARCHAR(120) NOT NULL DEFAULT 'Passkey',
    cose_public_key BYTEA NOT NULL,
    attested_credential_data BYTEA NOT NULL,
    aaguid VARCHAR(64),
    attestation_format VARCHAR(60),
    transports VARCHAR(200),
    backup_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    backup_state BOOLEAN NOT NULL DEFAULT FALSE,
    user_verified_on_enroll BOOLEAN NOT NULL DEFAULT TRUE,
    sign_count BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    revoked_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    revocation_reason VARCHAR(300)
);

CREATE INDEX idx_webauthn_creds_voter_status ON webauthn_credentials (voter_id, status);

CREATE TABLE webauthn_challenges (
    id BIGSERIAL PRIMARY KEY,
    challenge VARCHAR(128) NOT NULL UNIQUE,
    ceremony_type VARCHAR(30) NOT NULL,
    voter_id BIGINT NOT NULL REFERENCES voter_profiles(id) ON DELETE CASCADE,
    user_handle VARCHAR(128),
    election_id BIGINT REFERENCES elections(id) ON DELETE CASCADE,
    polling_station_id BIGINT REFERENCES polling_stations(id) ON DELETE CASCADE,
    initiated_by_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    session_binding_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    consumed_at TIMESTAMPTZ
);

CREATE INDEX idx_webauthn_challenges_lookup ON webauthn_challenges (voter_id, ceremony_type, status);

-- Remove legacy simulated credentials and migrate platform provider setting to WEBAUTHN_PASSKEY
DELETE FROM biometric_credentials WHERE provider_type = 'SIMULATED';

UPDATE system_settings
SET setting_value = 'WEBAUTHN_PASSKEY',
    description = 'Active biometric provider configured by Super Admin (WEBAUTHN_PASSKEY or USB_FINGERPRINT)'
WHERE setting_key = 'biometric.active_provider'
  AND setting_value = 'SIMULATED';

UPDATE system_settings
SET setting_value = 'Device-authenticated election platform using WebAuthn Passkeys (Touch ID / Platform & Cross-Device Biometrics). Not certified for public or government elections.'
WHERE setting_key = 'platform.prototype_notice';
