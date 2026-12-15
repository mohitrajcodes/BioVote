# BioVote Database Design

Primary Database: **PostgreSQL** managed via **Flyway** (`src/main/resources/db/migration/V1__initial_schema.sql`, `V2__default_settings.sql`). Hibernate runs with `ddl-auto: validate`.

## Core Tables & Constraints

| Table | Purpose | Key Constraints |
| --- | --- | --- |
| `organizations` | Multi-org tenant records | Unique case-insensitive `name` (`uq_organizations_name_lower`) |
| `users` | Authentication identities & roles | Unique `email`; `role`, `account_status` |
| `organization_memberships` | Links users to orgs & member IDs | `UNIQUE(organization_id, member_identifier)`, `UNIQUE(user_id, organization_id)` |
| `voter_profiles` | Verification workflow metadata | `UNIQUE(user_id)` |
| `biometric_credentials` | Provider ref & simulation code hash | `UNIQUE(voter_id)`, `UNIQUE(credential_reference)` |
| `elections` | Election configuration & lifecycle | `CHECK (end_time > start_time)` |
| `candidates` | Candidates per election | `UNIQUE(election_id, name)`, partial unique `(election_id, member_identifier)` |
| `election_eligibility` | Per-election voter assignment & entitlement | `UNIQUE(election_id, voter_id)` |
| `voting_authorizations` | Hashed single-use voting tokens | `UNIQUE(token_hash)`; **no `voter_id`** |
| `ballots` | Anonymous ballot selections | `UNIQUE(receipt_id)`; **no `voter_id`, `user_id`, or `authorization_id`** |
| `audit_logs` | Operational & security audit records | Indexed by `timestamp DESC` and `(action, entity_type)` |
| `system_settings` | Platform configuration (`biometric.active_provider`, etc.) | Primary key `setting_key` |
