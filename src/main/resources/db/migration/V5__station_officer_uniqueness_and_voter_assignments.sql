-- BioVote V5: Unique Polling Officer Per Station/Election & Manual Voter Distribution Across Stations

ALTER TABLE polling_stations
    ALTER COLUMN assigned_officer_id DROP NOT NULL;

ALTER TABLE polling_stations
    ADD CONSTRAINT uq_polling_stations_election_id_id UNIQUE (election_id, id);

-- Enforce at database level that a Polling Officer can be assigned to at most one station within an election
CREATE UNIQUE INDEX uq_polling_station_officer_per_election
    ON polling_stations (election_id, assigned_officer_id)
    WHERE assigned_officer_id IS NOT NULL;

-- Track manual voter-to-polling-station assignment directly on the unique (election_id, voter_id) eligibility record
ALTER TABLE election_eligibility
    ADD COLUMN IF NOT EXISTS polling_station_id BIGINT,
    ADD COLUMN IF NOT EXISTS station_assigned_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS station_assigned_by BIGINT REFERENCES users(id) ON DELETE SET NULL;

-- Composite FK guarantees a voter's assigned station belongs to the exact same election
ALTER TABLE election_eligibility
    ADD CONSTRAINT fk_eligibility_station_same_election
        FOREIGN KEY (election_id, polling_station_id)
        REFERENCES polling_stations(election_id, id);

CREATE INDEX IF NOT EXISTS idx_eligibility_polling_station
    ON election_eligibility (polling_station_id, entitlement_status);
