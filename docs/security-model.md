# BioVote Security & Privacy Model

## 1. Authentication & Access Control
- **Password Hashing:** BCrypt (work factor 12) via Spring Security `BCryptPasswordEncoder`.
- **RBAC Enforcement:** Method-level (`@PreAuthorize`) and HTTP route-level authorization separating `SUPER_ADMIN`, `ELECTION_ADMIN`, `POLLING_OFFICER`, and `VOTER`. Organization-scoped admins cannot manage voters or elections in other organizations.
- **Session & CSRF Protection:** Server-side HTTP sessions (`HttpOnly`, `SameSite=Lax`, configurable `Secure` cookie flag) paired with `CookieCsrfTokenRepository` for both Thymeleaf forms and REST API requests.
- **Rate Limiting:** `RateLimitFilter` enforces sliding-window IP limits on `/login`, `/api/v1/auth/**`, `/api/v1/biometrics/verify`, and `/api/v1/voting/authorize`.

## 2. One-Person-One-Vote & Concurrency Controls
1. `election_eligibility` enforces `UNIQUE(election_id, voter_id)`.
2. `VotingService.authorizeVoting` acquires a `PESSIMISTIC_WRITE` row lock (`SELECT ... FOR UPDATE`) on `ElectionEligibility` before verifying `entitlement_status == AVAILABLE` and transitioning it to `CONSUMED`.
3. `VotingAuthorization` stores only the SHA-256 hex digest (`token_hash`) of a 256-bit `SecureRandom` token, with a short configurable TTL (default 300s).
4. `VotingService.submitBallot` executes an atomic SQL update (`UPDATE voting_authorizations SET status = 'CONSUMED' WHERE id = :id AND status = 'ISSUED' AND expires_at > :now`) so concurrent ballot submissions with the same token cannot succeed more than once.

## 3. Ballot Secrecy & Prototype Limitations
- **What BioVote Enforces:**
  - `ballots` contains **no** `voter_id`, `user_id`, or `authorization_id`.
  - `voting_authorizations` contains **no** `voter_id` or `user_id`.
  - `POST /api/v1/voting/ballots` does not accept a voter identifier.
  - Confirmation receipts (`BV-...`) and voter participation dashboards never expose candidate choices.
  - Administrators have no endpoint or UI to inspect individual ballot selections.
- **Honest Prototype Limitations (Not Certified for Public Elections):**
  - Separating relational tables does not eliminate timing correlation if an adversary inspects HTTP access logs, database transaction timestamps, or single-voter booth activity windows.
  - Simulated biometrics prove architectural flow only; they do not establish physical liveness or hardware-backed identity assurance.
  - Production deployment for high-assurance elections requires independent security review, formal threat modeling, tamper-evident append-only audit anchoring, and specialist cryptographic review (e.g., blind signatures or zero-knowledge credentials) rather than custom ad-hoc cryptography.
