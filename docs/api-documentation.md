# BioVote REST API Documentation (`/api/v1`)

All JSON responses follow `ApiResponse<T>` (`success`, `message`, `data`, `timestamp`) or `ApiErrorResponse` (`success=false`, `status`, `errorCode`, `message`, `path`, `fieldErrors`, `timestamp`). State-changing endpoints require CSRF (`X-XSRF-TOKEN` header matching `XSRF-TOKEN` cookie).

## Authentication
- `POST /api/v1/auth/register` — Register a new `PENDING` voter account.
- `POST /api/v1/auth/login` — Authenticate and establish HTTP session.
- `POST /api/v1/auth/logout` — Invalidate session.
- `GET /api/v1/auth/me` — Current authenticated user profile.

## Organizations (`SUPER_ADMIN` for writes)
- `GET /api/v1/organizations` — List organizations.
- `GET /api/v1/organizations/{id}` — Organization details.
- `POST /api/v1/organizations` — Create organization.
- `PATCH /api/v1/organizations/{id}` — Update or suspend/activate organization.
- `POST /api/v1/organizations/{id}/staff` — Provision `ELECTION_ADMIN` or `POLLING_OFFICER`.

## Voters & Biometrics
- `GET /api/v1/voters/me` — Current voter's profile (`VOTER`).
- `GET /api/v1/admin/voters` — Paginated search/filter/sort (`ELECTION_ADMIN`, `SUPER_ADMIN`).
- `GET /api/v1/admin/voters/{id}` — Detailed voter view.
- `PATCH /api/v1/admin/voters/{id}/approve|reject|suspend|reactivate` — Voter status transitions.
- `POST /api/v1/biometrics/enroll` — Enroll simulated biometric credential (`VOTER`).
- `POST /api/v1/biometrics/verify` — Verify biometric credential (supports `simulateFailure` demo).
- `GET /api/v1/biometrics/status` — Enrollment & active provider status.
- `POST /api/v1/admin/biometrics/{voterId}/reset` — Authorized biometric reset.
- `POST /api/v1/admin/biometrics/provider?providerType=...` — Switch active provider (`SUPER_ADMIN`).

## Elections, Candidates & Eligibility
- `POST /api/v1/elections` — Create election (`DRAFT`).
- `GET /api/v1/elections` / `GET /api/v1/elections/{id}` — List/detail.
- `PATCH /api/v1/elections/{id}` — Edit pre-opening (`DRAFT`/`SCHEDULED`).
- `POST /api/v1/elections/{id}/candidates` / `PATCH` / `DELETE` — Manage candidates before opening.
- `POST /api/v1/elections/{id}/eligibility` / `GET` / `DELETE /{voterId}` — Assign/revoke eligibility before opening.
- `POST /api/v1/elections/{id}/schedule|open|close|publish-results|cancel` — Validated lifecycle transitions.

## Voting & Results
- `POST /api/v1/voting/booth-check` — Pre-biometric eligibility & entitlement verification.
- `POST /api/v1/voting/authorize` — Verify voter, eligibility, and biometrics; issue one-time token.
- `POST /api/v1/voting/ballots` — Submit anonymous ballot (`electionId`, `authorizationToken`, `candidateId` — **no `voterId`**).
- `GET /api/v1/voting/receipt/{receiptId}` — Verify receipt status without revealing vote choice.
- `GET /api/v1/elections/{id}/results` — Tally & percentages (public only when `RESULTS_PUBLISHED`).
- `GET /api/v1/elections/{id}/results/export` — CSV export (`ELECTION_ADMIN`, `SUPER_ADMIN`).
- `GET /api/v1/admin/audit-logs` — Paginated, filterable audit logs.
