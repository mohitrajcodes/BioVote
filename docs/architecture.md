# BioVote Architecture Overview

## 1. Architectural Style
BioVote implements a **modular monolithic architecture** using Spring Boot 3.5.16 and Java 25. Each domain capability resides in its own package (`identity`, `organization`, `voter`, `biometric`, `election`, `candidate`, `eligibility`, `voting`, `results`, `audit`, `dashboard`), keeping controllers thin and placing transactional business rules inside `@Service` components.

## 2. Layered Request Flow
1. **Transport Layer (`@RestController` & `@Controller`):** Validates DTOs (`jakarta.validation`), enforces `@PreAuthorize` RBAC policies, and delegates to services. JPA entities are never exposed directly from REST endpoints.
2. **Security Layer (`SecurityConfig`, `RateLimitFilter`):** Enforces session-based authentication, BCrypt password hashing, CSRF protection (`CookieCsrfTokenRepository`), and per-IP sliding-window rate limits on `/login`, `/api/v1/auth/**`, `/api/v1/biometrics/verify`, and `/api/v1/voting/authorize`.
3. **Service Layer (`@Service` + `@Transactional`):** Executes business rules, lifecycle state transitions, pessimistic database locks (`PESSIMISTIC_WRITE`), and independent audit logging (`REQUIRES_NEW` for security failures).
4. **Persistence Layer (`Spring Data JPA` + `Flyway` + `PostgreSQL`):** Enforces relational integrity via foreign keys, check constraints, and composite unique constraints.

## 3. Privacy Boundary Between Identity and Ballot
```
[VoterProfile] ---> [ElectionEligibility (PESSIMISTIC_WRITE)]
                         | (marks entitlement_status = CONSUMED)
                         v
               [VotingAuthorization] (stores election_id, SHA-256 token_hash; NO voter_id)
                         | (atomic UPDATE ... WHERE status = 'ISSUED' AND expires_at > NOW)
                         v
                     [Ballot] (stores election_id, candidate_id, receipt_id; NO voter_id / auth_id)
```

## 4. Future Hardware Integration Boundary
`VotingService` depends solely on `BiometricService` and the `BiometricProvider` interface. Hardware-specific SDK/agent logic lives exclusively inside `UsbFingerprintProvider` without modifying voting or election logic.
