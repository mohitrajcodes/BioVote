-- BioVote V3: Organization Self-Registration, Manual Verification, Admin Assignments, and Multi-Tenant Result Visibility

ALTER TABLE organizations
    ADD COLUMN IF NOT EXISTS registration_identifier VARCHAR(120),
    ADD COLUMN IF NOT EXISTS official_website VARCHAR(255),
    ADD COLUMN IF NOT EXISTS contact_phone VARCHAR(30),
    ADD COLUMN IF NOT EXISTS country VARCHAR(80),
    ADD COLUMN IF NOT EXISTS state VARCHAR(80),
    ADD COLUMN IF NOT EXISTS city VARCHAR(80),
    ADD COLUMN IF NOT EXISTS verification_status VARCHAR(30) NOT NULL DEFAULT 'VERIFIED',
    ADD COLUMN IF NOT EXISTS approved_from_application_id BIGINT;

CREATE INDEX IF NOT EXISTS idx_organizations_reg_id
    ON organizations (LOWER(registration_identifier))
    WHERE registration_identifier IS NOT NULL;

ALTER TABLE elections
    ADD COLUMN IF NOT EXISTS result_visibility VARCHAR(30) NOT NULL DEFAULT 'PRIVATE';

CREATE INDEX IF NOT EXISTS idx_elections_org_visibility_status
    ON elections (organization_id, status, result_visibility);

ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_audit_logs_org_time
    ON audit_logs (organization_id, timestamp DESC, id DESC);

CREATE TABLE organization_applications (
    id BIGSERIAL PRIMARY KEY,
    application_reference VARCHAR(40) NOT NULL UNIQUE,
    applicant_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    organization_name VARCHAR(200) NOT NULL,
    organization_type VARCHAR(40) NOT NULL,
    registration_identifier VARCHAR(120),
    official_website VARCHAR(255),
    official_email VARCHAR(160) NOT NULL,
    official_phone VARCHAR(30) NOT NULL,
    country VARCHAR(80) NOT NULL,
    state VARCHAR(80) NOT NULL,
    city VARCHAR(80) NOT NULL,
    address VARCHAR(300) NOT NULL,
    description TEXT,
    representative_name VARCHAR(150) NOT NULL,
    representative_designation VARCHAR(120) NOT NULL,
    representative_email VARCHAR(160) NOT NULL,
    representative_phone VARCHAR(30) NOT NULL,
    representative_id_details VARCHAR(250),
    relationship_to_org VARCHAR(150) NOT NULL,
    authorization_explanation TEXT NOT NULL,
    application_status VARCHAR(35) NOT NULL DEFAULT 'PENDING',
    reviewer_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    review_notes TEXT,
    requested_info_details TEXT,
    rejection_reason VARCHAR(500),
    duplicate_flag BOOLEAN NOT NULL DEFAULT FALSE,
    duplicate_notes TEXT,
    approved_organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL,
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reviewed_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_org_apps_status_submitted ON organization_applications (application_status, submitted_at DESC);
CREATE INDEX idx_org_apps_applicant ON organization_applications (applicant_user_id);
CREATE INDEX idx_org_apps_org_name_lower ON organization_applications (LOWER(organization_name));

CREATE TABLE organization_application_documents (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES organization_applications(id) ON DELETE CASCADE,
    document_type VARCHAR(60) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NOT NULL UNIQUE,
    content_type VARCHAR(120) NOT NULL,
    file_size BIGINT NOT NULL,
    sha256_checksum VARCHAR(64) NOT NULL,
    uploaded_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_org_app_docs_app_id ON organization_application_documents (application_id);

CREATE TABLE organization_application_reviews (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES organization_applications(id) ON DELETE CASCADE,
    reviewer_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    previous_status VARCHAR(35),
    new_status VARCHAR(35) NOT NULL,
    org_identity_verified BOOLEAN NOT NULL DEFAULT FALSE,
    official_contact_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    applicant_identity_reviewed BOOLEAN NOT NULL DEFAULT FALSE,
    applicant_authority_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    documents_reviewed BOOLEAN NOT NULL DEFAULT FALSE,
    verification_method VARCHAR(200),
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_org_app_reviews_app_id ON organization_application_reviews (application_id, created_at DESC);

CREATE TABLE organization_admin_assignments (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    assigned_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    is_primary BOOLEAN NOT NULL DEFAULT TRUE,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_org_admin_assignment UNIQUE (organization_id, user_id)
);

CREATE TABLE organization_settings (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL UNIQUE REFERENCES organizations(id) ON DELETE CASCADE,
    default_result_visibility VARCHAR(30) NOT NULL DEFAULT 'PRIVATE',
    allow_public_results BOOLEAN NOT NULL DEFAULT FALSE,
    updated_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Ensure existing organizations have default organization_settings
INSERT INTO organization_settings (organization_id, default_result_visibility, allow_public_results)
SELECT id, 'PRIVATE', FALSE FROM organizations
ON CONFLICT (organization_id) DO NOTHING;
