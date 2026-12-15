-- BioVote V4: Polling Stations, Polling Officer Assignments, and Session-Bound Booth Authorizations

CREATE TABLE polling_stations (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    election_id BIGINT NOT NULL REFERENCES elections(id) ON DELETE CASCADE,
    station_code VARCHAR(40) NOT NULL,
    station_name VARCHAR(150) NOT NULL,
    location VARCHAR(200),
    assigned_officer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_polling_station_code UNIQUE (election_id, station_code)
);

CREATE INDEX idx_polling_stations_officer ON polling_stations (assigned_officer_id, status);
CREATE INDEX idx_polling_stations_election ON polling_stations (election_id, status);

-- Bind voting authorizations to the issuing polling station and booth HTTP session.
-- Intentionally contains NO voter_id or user_id to preserve secret ballot separation.
ALTER TABLE voting_authorizations
    ADD COLUMN IF NOT EXISTS polling_station_id BIGINT REFERENCES polling_stations(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS session_binding_hash VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_voting_auth_station_status
    ON voting_authorizations (polling_station_id, status);
