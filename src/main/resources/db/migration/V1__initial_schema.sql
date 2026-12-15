-- BioVote V1 Initial Relational Schema (PostgreSQL)

CREATE TABLE organizations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    organization_type VARCHAR(40) NOT NULL,
    description TEXT,
    address VARCHAR(300),
    contact_email VARCHAR(160) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_organizations_name_lower ON organizations (LOWER(name));

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    phone_number VARCHAR(30),
    role VARCHAR(30) NOT NULL,
    account_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_role_status ON users (role, account_status);

CREATE TABLE organization_memberships (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    member_identifier VARCHAR(60) NOT NULL,
    department VARCHAR(120) NOT NULL,
    designation VARCHAR(120) NOT NULL,
    membership_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_org_member_identifier UNIQUE (organization_id, member_identifier),
    CONSTRAINT uq_org_user_membership UNIQUE (user_id, organization_id)
);

CREATE INDEX idx_org_memberships_org_dept ON organization_memberships (organization_id, department);
CREATE INDEX idx_org_memberships_member_id ON organization_memberships (member_identifier);

CREATE TABLE voter_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    verified_by BIGINT REFERENCES users(id),
    verified_at TIMESTAMPTZ,
    rejection_reason VARCHAR(300),
    registration_metadata TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_voter_profiles_status ON voter_profiles (verification_status);

CREATE TABLE biometric_credentials (
    id BIGSERIAL PRIMARY KEY,
    voter_id BIGINT NOT NULL UNIQUE REFERENCES voter_profiles(id) ON DELETE CASCADE,
    provider_type VARCHAR(30) NOT NULL,
    credential_reference VARCHAR(128) NOT NULL UNIQUE,
    simulation_pin_hash VARCHAR(255),
    enrollment_status VARCHAR(30) NOT NULL DEFAULT 'ENROLLED',
    enrolled_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE elections (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    title VARCHAR(200) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    created_by BIGINT NOT NULL REFERENCES users(id),
    opened_at TIMESTAMPTZ,
    closed_at TIMESTAMPTZ,
    results_published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_election_time_window CHECK (end_time > start_time)
);

CREATE INDEX idx_elections_org_status ON elections (organization_id, status);

CREATE TABLE candidates (
    id BIGSERIAL PRIMARY KEY,
    election_id BIGINT NOT NULL REFERENCES elections(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    member_identifier VARCHAR(60),
    department VARCHAR(120),
    manifesto TEXT,
    profile_image_path VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_candidate_name_per_election UNIQUE (election_id, name)
);

CREATE UNIQUE INDEX uq_candidate_member_per_election
    ON candidates (election_id, member_identifier)
    WHERE member_identifier IS NOT NULL;

CREATE TABLE election_eligibility (
    id BIGSERIAL PRIMARY KEY,
    election_id BIGINT NOT NULL REFERENCES elections(id) ON DELETE CASCADE,
    voter_id BIGINT NOT NULL REFERENCES voter_profiles(id) ON DELETE CASCADE,
    eligibility_status VARCHAR(30) NOT NULL DEFAULT 'ELIGIBLE',
    entitlement_status VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
    assigned_by BIGINT NOT NULL REFERENCES users(id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_election_voter_eligibility UNIQUE (election_id, voter_id)
);

CREATE INDEX idx_eligibility_election_entitlement
    ON election_eligibility (election_id, eligibility_status, entitlement_status);

-- Intentionally contains NO voter_id or user_id to prevent token-to-voter correlation.
CREATE TABLE voting_authorizations (
    id BIGSERIAL PRIMARY KEY,
    election_id BIGINT NOT NULL REFERENCES elections(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'ISSUED',
    expires_at TIMESTAMPTZ NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    consumed_at TIMESTAMPTZ
);

CREATE INDEX idx_voting_auth_election_status ON voting_authorizations (election_id, status);

-- Intentionally contains NO voter_id, user_id, or authorization_id for anonymous ballot separation.
CREATE TABLE ballots (
    id BIGSERIAL PRIMARY KEY,
    election_id BIGINT NOT NULL REFERENCES elections(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES candidates(id),
    receipt_id VARCHAR(40) NOT NULL UNIQUE,
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ballot_status VARCHAR(30) NOT NULL DEFAULT 'VALID'
);

CREATE INDEX idx_ballots_election_candidate ON ballots (election_id, candidate_id, ballot_status);

CREATE TABLE audit_logs (
    id BIGSERIAL PRIMARY KEY,
    actor_id BIGINT REFERENCES users(id),
    actor_email VARCHAR(160),
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_reference VARCHAR(120),
    outcome VARCHAR(30) NOT NULL,
    timestamp TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    metadata TEXT
);

CREATE INDEX idx_audit_logs_timestamp ON audit_logs (timestamp DESC);
CREATE INDEX idx_audit_logs_action_entity ON audit_logs (action, entity_type);

CREATE TABLE system_settings (
    setting_key VARCHAR(80) PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL,
    description VARCHAR(300),
    updated_by BIGINT REFERENCES users(id),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
