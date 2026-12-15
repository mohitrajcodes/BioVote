<div align="center">

<img src="src/main/resources/static/images/biovote-logo.png" alt="BioVote Logo" width="140" />

# BioVote

### Role-Based Multi-Tenant Election Management Platform with WebAuthn Passkey Verification

*One identity. One voting entitlement. One secret ballot.*

[![Java](https://img.shields.io/badge/Java-25-323D32?style=flat-square&logo=openjdk&logoColor=white)](pom.xml)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-2F5E3A?style=flat-square&logo=springboot&logoColor=white)](pom.xml)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16%2B-323D32?style=flat-square&logo=postgresql&logoColor=white)](docker-compose.yml)
[![Flyway](https://img.shields.io/badge/Flyway-10.20.1-A1553D?style=flat-square)](src/main/resources/db/migration)
[![WebAuthn4J](https://img.shields.io/badge/WebAuthn4J-0.32.1-2F5E3A?style=flat-square)](pom.xml)
[![Status](https://img.shields.io/badge/Status-Academic%20%26%20Product%20Prototype-A68240?style=flat-square)](#6-scope)

</div>

---

## 1. Introduction

**BioVote** is a role-based election management platform designed to organize institutional elections through centralized administration, voter eligibility management, polling-station allocation, and controlled booth-supervised voting workflows, with cryptographic WebAuthn/FIDO2 passkey authentication support.

Built as a **modular monolith** using **Java 25**, **Spring Boot 3.5.16**, **Spring Security 6**, **Spring Data JPA**, **Flyway**, **PostgreSQL**, **Thymeleaf**, and **WebAuthn4J**, BioVote provides an end-to-end internal election lifecycle: from institutional onboarding and manual Super Admin verification to voter registration, device passkey enrollment (including Apple Touch ID and cross-device phone passkeys), station-locked voting authorization, anonymous ballot submission, and visibility-controlled reporting.

- **Domain:** Civic Technology / Institutional & Organizational Election Management
- **Primary Architecture:** Server-rendered Spring MVC + REST API (`/api/v1`) modular monolith backed by PostgreSQL
- **Project Status:** Functional prototype featuring **17 automated unit and PostgreSQL integration tests** across **8 test suites** (`./mvnw test` via Testcontainers or external PostgreSQL); not certified for public or government elections
- **Local Runtime URL:** `http://localhost:8080` (no public live deployment URL is configured in the repository)

> **Important Scope Notice:** BioVote is an academic and product-prototype platform. It is **not** certified for government elections, public elections, or legally binding statutory ballots. Real-world production adoption would require independent security assessment, legal compliance review, operational controls, and jurisdiction-specific certification.

---

## 2. Abstract

Conventional campus, institutional, and organizational elections commonly depend on paper registers, fragmented spreadsheets, unverified email polls, or standalone voting scripts that struggle to coordinate onboarding, eligibility checks, duplicate-vote prevention, and vote privacy within a single auditable system.

BioVote addresses this operational gap through an integrated multi-tenant election platform. Organizations self-register with supporting documentation and remain inactive until manually verified by a platform Super Admin. Once activated, Organization Admins manage isolated member registries, verify voter identities, configure elections and candidates, establish polling stations with dedicated Polling Officers, and allocate eligible voters to specific booths.

Voters authenticate using **FIDO2/WebAuthn passkeys**—allowing platform biometric verification such as Touch ID or cross-device mobile authentication—where biometric verification occurs strictly inside the user's device hardware and only public-key cryptographic assertions are sent to BioVote. At the polling station, an authorized Polling Officer verifies eligibility and initiates passkey authentication to mint a short-lived, session-bound, single-use authorization token. The voter privately selects a candidate on the station interface, storing an anonymous ballot record decoupled from voter foreign keys while updating the voter's participation entitlement under pessimistic database locking.

---

## 3. Table of Contents

- [1. Introduction](#1-introduction)
- [2. Abstract](#2-abstract)
- [3. Table of Contents](#3-table-of-contents)
- [4. Problem Statement](#4-problem-statement)
- [5. Objectives](#5-objectives)
- [6. Scope](#6-scope)
- [7. Technology Stack](#7-technology-stack)
- [8. Feature Overview](#8-feature-overview)
- [9. Role-Based Access Control](#9-role-based-access-control)
- [10. System Architecture](#10-system-architecture)
- [11. Codebase Architecture](#11-codebase-architecture)
- [12. Module Architecture](#12-module-architecture)
- [13. Functional Architecture](#13-functional-architecture)
- [14. Data Flow Diagrams](#14-data-flow-diagrams)
- [15. Entity Relationship Diagram](#15-entity-relationship-diagram)
- [16. Use Case Diagram](#16-use-case-diagram)
- [17. Activity Diagrams](#17-activity-diagrams)
- [18. Sequence Diagrams](#18-sequence-diagrams)
- [19. Authentication and WebAuthn Architecture](#19-authentication-and-webauthn-architecture)
- [20. API Documentation](#20-api-documentation)
- [21. Database Design and Relationships](#21-database-design-and-relationships)
- [22. Security Architecture](#22-security-architecture)
- [23. Voting Architecture and Ballot Confidentiality](#23-voting-architecture-and-ballot-confidentiality)
- [24. Installation and Local Setup](#24-installation-and-local-setup)
- [25. Deployment Architecture](#25-deployment-architecture)
- [26. Testing](#26-testing)
- [27. Screenshots](#27-screenshots)
- [28. Limitations and Future Scope](#28-limitations-and-future-scope)
- [29. Conclusion](#29-conclusion)
- [30. Contribution and Project Information](#30-contribution-and-project-information)

---

## 4. Problem Statement

Manual and ad-hoc digital elections inside colleges, factories, and member organizations frequently face recurring operational and integrity challenges:

1. **Fragmented Voter Verification:** Manual paper rolls or unverified Google/email forms make it difficult to confirm whether a participant belongs to the organization or holds valid eligibility for a specific election.
2. **Duplicate Voting and Race Conditions:** Without transactional row-level locking and single-use entitlements, rapid resubmissions or uncoordinated polling booths risk issuing multiple votes to one person.
3. **Lack of Multi-Tenant Isolation:** Single-organization scripts cannot safely onboard multiple colleges, departments, or unions with isolated voter rosters, audit logs, and publication policies.
4. **Weak Identity Verification vs. Privacy Trade-off:** Shared passwords or simple ID entry enable impersonation, whereas storing raw biometric images creates severe privacy and compliance liabilities.
5. **Unverified Onboarding:** Self-service portals that instantly activate organizations allow unauthorized actors to impersonate institutions unless manual verification gates activation.
6. **Direct Identity-to-Vote Coupling:** Naive voting schemas store `voter_id` directly on the ballot table, exposing individual voting choices to database administrators and operators.

---

## 5. Objectives

1. **Manual Organization Onboarding:** Enable institutions to submit onboarding applications with validated supporting documents while gating organization activation behind a mandatory 5-point Super Admin checklist.
2. **Strict Multi-Tenant Data Isolation:** Scope voters, staff, elections, polling stations, audit logs, and result visibility strictly to verified `organization_id` boundaries.
3. **Hardware-Backed Passkey Authentication:** Replace simulated biometric checks with real FIDO2/WebAuthn public-key cryptography (`WebAuthn4J`), verifying `User Presence` (`UP`), `User Verification` (`UV`), origin, RP ID, signature counters, and single-use challenges.
4. **Controlled Booth-Only Voting:** Restrict ballot submission to authorized Polling Officers operating assigned active stations (`POLLING_OFFICER`), removing self-service ballot casting from voter accounts.
5. **Enforced Station Accountability:** Guarantee at the database and service layers that each polling officer manages at most one station per election (with no overlapping election schedules) and voters can only vote at their manually assigned booth.
6. **Transactional One-Person-One-Vote:** Combine PostgreSQL `PESSIMISTIC_WRITE` row locks, SHA-256 hashed short-lived authorization tokens, HTTP session binding, and atomic token consumption to eliminate duplicate voting.
7. **Unlinked Ballot Storage:** Store submitted ballots in a `ballots` table free of `voter_id`, `user_id`, or `authorization_id` foreign keys while generating non-identifying receipt codes (`BV-XXXX-XXXX-XXXX`).
8. **Transparent Reporting and Auditing:** Automate tally calculation (including tie detection and zero-vote safety), CSV export, and non-secret audit logging.

---

## 6. Scope

### Current Verified Capabilities
BioVote supports controlled internal elections across:
- Colleges and universities (e.g., Class Representative, Student Council, and Department elections)
- Schools and academic committees
- Clubs and student/employee associations
- Factories, companies, and union representative committees

Every supported organization type (`EDUCATIONAL_INSTITUTION`, `UNIVERSITY`, `SCHOOL`, `FACTORY`, `COMPANY`, `EMPLOYEE_ASSOCIATION`, `STUDENT_ASSOCIATION`, `OTHER`) carries tailored supporting-document guidance during onboarding.

### Out of Scope / Future Capabilities
- **Not Certified for Public/Statutory Elections:** Not intended for municipal, state, or national elections.
- **Physical USB Fingerprint Scanners:** `UsbFingerprintProvider` is currently an explicit adapter skeleton (`isAvailable() = false`) with no local biometric daemon or scanner SDK implemented. When `USB_FINGERPRINT` is enabled, biometric ceremonies fail cleanly (`503`) with zero silent fallback.

---

## 7. Technology Stack

All technologies below were verified directly from [`pom.xml`](pom.xml), [`Dockerfile`](Dockerfile), [`docker-compose.yml`](docker-compose.yml), [`application.yml`](src/main/resources/application.yml), and `src/main/resources/`.

| Layer | Technology | Version | Purpose in BioVote |
|---|---|---|---|
| **Programming Language** | Java (OpenJDK / Eclipse Temurin) | Java 25 (`pom.xml`, `Dockerfile`) | Core backend domain logic, DTOs, services, and cryptographic verification orchestration |
| **Backend Framework** | Spring Boot (Spring MVC, Validation) | `3.5.16` | Modular monolithic web/REST runtime, dependency injection, Bean Validation (`jakarta.validation`), MVC rendering |
| **Security** | Spring Security 6 | Managed by Boot `3.5.16` | Form + REST session auth (`JSESSIONID`), `BCryptPasswordEncoder(12)`, CSRF (`CookieCsrfTokenRepository`), `@PreAuthorize` RBAC |
| **WebAuthn / FIDO2** | `com.webauthn4j:webauthn4j-core` | `0.32.1.RELEASE` | Server-side CBOR attestation/assertion parsing, origin/RP/challenge/UV/UP/`signCount` cryptographic validation |
| **ORM & Persistence** | Spring Data JPA + Hibernate | Managed by Boot `3.5.16` | Entity mapping, `PESSIMISTIC_WRITE` row locking, JPQL atomic updates (`ddl-auto: validate`) |
| **Database** | PostgreSQL | `16-alpine` (Compose/Testcontainers) | Primary persistent relational database enforcing FK, composite FK, partial unique, and `CHECK` constraints |
| **Schema Migrations** | Flyway (`flyway-core`, `flyway-database-postgresql`) | `10.20.1` | Versioned DDL migrations (`V1` through `V6`) executed automatically at startup |
| **Frontend** | Thymeleaf + `thymeleaf-extras-springsecurity6`, HTML5, CSS3, Vanilla JS | Managed by Boot `3.5.16` | Role-scoped server templates, Heritage & Olive design system, WebAuthn `navigator.credentials` integration |
| **Charts** | Chart.js (CDN with offline Canvas fallback) | `4.4.7` (`admin/dashboard.html`, `results/detail.html`) | Turnout bar charts and candidate vote-share doughnut visualizations (`biovote-charts.js`) |
| **Testing** | JUnit 5, Mockito, Spring Boot Test, Spring Security Test, Testcontainers | Testcontainers `1.19.8` | Unit tests and full PostgreSQL-backed integration/concurrency/WebAuthn suites |
| **Build & Containerization** | Maven Wrapper (`./mvnw`), Docker, Docker Compose | Multi-stage Temurin 25 JDK/JRE | Reproducible builds, dependency caching, and single-command local PostgreSQL + app orchestration |

---

## 8. Feature Overview

### Core Features (Implemented & Verified)
- **Organization Self-Registration (`/register-organization`):** Public multi-section onboarding form capturing organization profile, representative identity, authorization rationale, and uploaded supporting evidence (`PDF`/`PNG`/`JPEG`, max 5 MB each, validated by extension and magic bytes).
- **Applicant Tracking Portal (`/org-applications/my`):** Pre-approval applicants (`Role.APPLICANT`) track statuses (`PENDING`, `UNDER_REVIEW`, `NEEDS_MORE_INFORMATION`, `APPROVED`, `REJECTED`, `WITHDRAWN`), upload requested clarifications, or withdraw applications.
- **Manual Super Admin Review & Approval (`/super-admin`):** Dashboard KPIs, searchable/sortable/paginated review queue, duplicate organization flagging, authenticated document downloads (`X-Content-Type-Options: nosniff`), and transactional approval gated by all 5 mandatory verification checkboxes plus documented verification method.
- **Role-Based Access Control:** Enforced across URL matchers (`SecurityConfig`) and method-level `@PreAuthorize` guards for `SUPER_ADMIN`, `ELECTION_ADMIN`, `POLLING_OFFICER`, `VOTER`, and `APPLICANT`.
- **Voter Registry Lifecycle (`/admin/voters`):** Voter self-registration under active organizations (`PENDING` → `VERIFIED`, `REJECTED`, `SUSPENDED`, reactivated) with admin search, department filtering, pagination, and audited biometric credential resets.
- **FIDO2 / WebAuthn Passkeys (`/voter`, `/api/v1/webauthn`):** Multi-passkey enrollment (`Touch ID`, `Windows Hello`, or cross-device mobile QR passkeys), browser capability detection, single-use `REQUIRES_NEW` challenge consumption, signature counter anomaly detection, and passkey revocation requiring password or passkey reauthentication.
- **Election & Candidate Configuration (`/admin/elections`):** Election creation (`DRAFT` → `SCHEDULED` → `OPEN` → `CLOSED` → `RESULTS_PUBLISHED` / `CANCELLED`), pre-opening editing, candidate management, and pre-open immutability enforcement.
- **Polling Stations, Unique Officer & Manual Voter Allocation:** Station creation per election, database-enforced one-station-per-officer-per-election rule, overlapping-window officer conflict checks, bulk voter assignment with explicit reassignment confirmation, and station roll lockouts once a voter has voted.
- **Controlled Booth-Only Voting (`/booth`, `/api/v1/voting`):** 5-step Polling Officer supervised workflow: identify voter & validate station/eligibility → initiate voter passkey verification → issue session-bound SHA-256 authorization token → private voter candidate selection & confirmation → atomic token consumption & anonymous ballot storage with `BV-XXXX-XXXX-XXXX` receipt verification.
- **Results & Audit Logging (`/results`, `/admin/audit-logs`):** Automated vote tallying, zero-vote safety, tie handling, result visibility policies (`PRIVATE` default, `ORGANIZATION_MEMBERS`, `PUBLIC`), CSV export with spreadsheet formula sanitization (`CsvExportUtil`), and paginated non-secret audit trails.

### Dynamic Features (Implemented & Verified)
- Context-aware navigation bar driven by Spring Security roles (`sec:authorize`) and automatic active-route highlighting (`biovote.js`).
- Live role dashboards (`DashboardService`) displaying live database counts, Chart.js election turnout graphs, and recent organization audit entries.
- Accessible custom confirmation modal (`#bvConfirmModal`) for sensitive transitions (`Approve`, `Reject`, `Open Election`, `Close Election`, `Publish Results`, `Reset Biometric`).
- Sliding-window IP rate limiting (`RateLimitFilter`) on authentication and biometric verification `POST` endpoints.

### Planned / Skeleton Features (Explicitly Distinguished)
- **Physical USB Fingerprint Scanners:** `UsbFingerprintProvider` is currently a non-operational adapter skeleton returning `503 USB_BIOMETRIC_UNAVAILABLE`; full hardware integration requires a local scanner bridge/SDK in future phases.

---

## 9. Role-Based Access Control

BioVote enforces RBAC across five `Role` enum values (`SUPER_ADMIN`, `ELECTION_ADMIN`, `POLLING_OFFICER`, `VOTER`, `APPLICANT`) using both `SecurityConfig` HTTP rules and `@PreAuthorize` service/controller annotations.

### Role Responsibilities

#### 1. `SUPER_ADMIN` (Platform Administrator)
- Reviews, requests clarification on, approves, or rejects organization onboarding applications (`/super-admin`).
- Creates or suspends/activates organizations directly and provisions `ELECTION_ADMIN` or `POLLING_OFFICER` staff.
- Configures global `biometric.active_provider` (`WEBAUTHN_PASSKEY` or `USB_FINGERPRINT`) and inspects platform-wide counts and audit logs.
- **Boundary:** Cannot cast ballots or inspect individual voter ballot selections.

#### 2. `ELECTION_ADMIN` (Organization Administrator / Election Commission)
- Strictly scoped to their own `organization_id` (`TenantIsolation` checks in `OrganizationService`, `VoterService`, `ElectionService`, `PollingStationService`, `AuditService`).
- Edits permitted organization profile fields, configures default result visibility (`PRIVATE` by default), and creates `POLLING_OFFICER` accounts (`/admin/organization`).
- Approves, rejects, suspends, or reactivates voters and authorizes biometric credential resets (`/admin/voters`).
- Creates elections, manages candidates, assigns eligible voters, creates polling stations, assigns unique officers per station, manually distributes voters across booths, opens/closes elections, publishes results, and exports CSV tallies.

#### 3. `POLLING_OFFICER`
- Strictly scoped to active polling stations assigned to them (`station.getAssignedOfficer().getId().equals(actor.getUserId())`).
- Uses `/booth` to look up an assigned voter by `memberIdentifier`, verify eligibility and already-voted state, trigger WebAuthn passkey verification, and hand off the private ballot step to the voter.
- Can verify ballot receipt status (`GET /api/v1/voting/receipt/{receiptId}`) or revoke an unused authorization at their station; cannot select candidates on the voter's behalf or access admin management endpoints.

#### 4. `VOTER`
- Registers under an approved `ACTIVE` organization (`PENDING` until approved by Organization Admin).
- Manages their read-only portal (`/voter`), enrolls/revokes FIDO2/WebAuthn passkeys (`/api/v1/webauthn/**`), views assigned elections/booths and participation status, and views results permitted by tenant & visibility policies.
- **Boundary:** Cannot initiate voting sessions or submit ballots from `/voter` (enforced by both UI absence and `SecurityConfig` restricting `/api/v1/voting/ballots` to `POLLING_OFFICER`).

#### 5. `APPLICANT` (Pre-Approval Institutional Representative)
- Automatically provisioned upon submitting `/register-organization`.
- Restricted solely to viewing and responding to their own organization applications (`/org-applications/my`); promoted to `ELECTION_ADMIN` only when the Super Admin completes manual verification and approves the application.

### Verified Role-Permission Matrix

| Function | `SUPER_ADMIN` | `ELECTION_ADMIN` | `POLLING_OFFICER` | `VOTER` | `APPLICANT` |
|---|---|---|---|---|---|
| Submit organization application | Public (`permitAll`) | Authenticated | Authenticated | Authenticated | Public / Own apps |
| Review & approve organization applications | Yes (Platform) | No | No | No | Own tracking only |
| Switch global biometric provider | Yes | No | No | No | No |
| Manage org profile, visibility & staff | Platform scope | Own organization | No | No | No |
| Approve/reject/suspend voters & reset biometrics | Platform scope | Own organization | No | No | No |
| Create/manage elections, candidates & eligibility | Platform scope | Own organization | No | No | No |
| Create polling stations, assign officers & voters | Platform scope | Own organization | No | No | No |
| Verify voter eligibility & trigger booth passkey | No | No | Assigned active station | No | No |
| Enroll & revoke own WebAuthn passkeys | No | No | No | Yes (Verified voters) | No |
| Cast secret ballot (at authorized booth) | No | No | Supervises session only | Yes (Via `/booth` UI) | No |
| Export election results CSV | Yes | Own organization | No | No | No |
| View audit logs | Platform scope | Own organization | No | No | No |

---

## 10. System Architecture

BioVote is structured as a **single-process modular monolith** exposing both Thymeleaf MVC views and `/api/v1` JSON endpoints behind a unified Spring Security filter chain.

```mermaid
flowchart TB
    subgraph ClientTier["Client & Device Boundary"]
        Users["Users (Super Admin, Org Admin, Officer, Voter, Applicant)"]
        Browser["Browser UI (Thymeleaf + Vanilla JS + Chart.js)"]
        Authnr["Device Authenticator (Touch ID / Platform / Phone Passkey)"]
    end

    subgraph AppTier["BioVote Spring Boot Application (Modular Monolith)"]
        RL["RateLimitFilter (Sliding 60s IP Window)"]
        SEC["Spring Security 6 (Session + BCrypt + CSRF + RBAC)"]
        WEB["Web Controllers (MVC Templates)"]
        API["REST Controllers (/api/v1)"]
        SVC["Transactional Service Layer (@Service)"]
        BIO["BiometricProvider (WebAuthnPasskeyProvider / UsbFingerprintProvider)"]
        REP["Spring Data JPA Repositories"]
    end

    subgraph DataTier["Persistence & Storage"]
        DB[("PostgreSQL 16+ (Flyway V1-V6)")]
        FS["Local File Storage (BIOVOTE_UPLOAD_DIR)"]
    end

    Users --> Browser
    Browser <-->|"WebAuthn navigator.credentials"| Authnr
    Browser -->|"HTTP/HTTPS + CSRF + JSESSIONID"| RL
    RL --> SEC
    SEC --> WEB
    SEC --> API
    WEB --> SVC
    API --> SVC
    SVC --> BIO
    SVC --> REP
    SVC -->|"DocumentStorageService"| FS
    REP --> DB
```

### Layer Responsibilities
- **Security & Filter Tier (`RateLimitFilter`, `SecurityConfig`):** Filters `POST` bursts on authentication and biometric endpoints (`30 req/min` default), enforces `CookieCsrfTokenRepository` CSRF checks, validates HTTP sessions (`JSESSIONID`), and routes unauthorized `/api/**` callers to structured JSON errors.
- **Controller Tier (`@Controller` & `@RestController`):** Validates DTO inputs via Bean Validation, delegates cleanly to services, and maps exceptions centrally via `ApiExceptionHandler` (JSON) and `WebExceptionHandler` (Thymeleaf error views).
- **Service Tier (`@Service` + `@Transactional`):** Owns state machines, tenant checks, `PESSIMISTIC_WRITE` row locks, cryptographic WebAuthn ceremony validation (`WebAuthnService`), and audit recording (`AuditService`, including `REQUIRES_NEW` audit durability on failed attempts).
- **Persistence & Storage Tier:** Flyway-managed PostgreSQL (`ddl-auto: validate`) paired with non-public filesystem document storage (`./data/org-documents`) verified by SHA-256 checksums and magic-byte content checks.

---

## 11. Codebase Architecture

```text
BioVote/
├── .env.example                                  # Environment variable template for local/Docker setup
├── Dockerfile                                    # Multi-stage Eclipse Temurin 25 JDK -> JRE container build
├── docker-compose.yml                            # PostgreSQL 16 Alpine + BioVote app stack
├── pom.xml                                       # Maven dependencies (Boot 3.5.16, WebAuthn4J 0.32.1, Flyway, PostgreSQL)
├── mvnw / mvnw.cmd                               # Maven Wrapper
├── docs/                                         # Early V1 supplemental design notes
├── src/
│   ├── main/
│   │   ├── java/com/biovote/
│   │   │   ├── BioVoteApplication.java           # Spring Boot entry point
│   │   │   ├── audit/                            # AuditLog entity, repository, service & REST controller
│   │   │   ├── biometric/                        # WebAuthnService, WebAuthnController, providers, entities & DTOs
│   │   │   ├── candidate/                        # Candidate entity, service, repository & DTOs
│   │   │   ├── common/                           # Exceptions, ApiResponse/PageResponse, CsvExportUtil, TokenHashUtil
│   │   │   ├── config/                           # BioVoteProperties, DataSeeder, SystemSetting, WebConfig
│   │   │   ├── dashboard/                        # MVC WebControllers (Public, Voter, Booth, Admin, SuperAdmin, OrgApp)
│   │   │   ├── election/                         # Election lifecycle state machine, controller, service & entity
│   │   │   ├── eligibility/                      # ElectionEligibility locking, voter-to-station allocation
│   │   │   ├── identity/                         # User entity, Role & AccountStatus enums, UserRepository
│   │   │   ├── organization/                     # Tenants, org settings, applications, review checklist & file storage
│   │   │   ├── results/                          # Tally computation, visibility policy checks & CSV export
│   │   │   ├── security/                         # SecurityConfig, RateLimitFilter, AuthService, AuthController
│   │   │   ├── voter/                            # VoterProfile verification lifecycle, admin voter queries
│   │   │   └── voting/                           # PollingStationService, VotingService, Ballot & VotingAuthorization
│   │   └── resources/
│   │       ├── application.yml                   # Base configuration (JPA validate, Flyway, WebAuthn, rate limits)
│   │       ├── application-local.yml             # Local profile (Thymeleaf cache disabled, DEBUG logging)
│   │       ├── db/migration/                     # Flyway V1__ through V6__ SQL migrations
│   │       ├── static/
│   │       │   ├── css/biovote.css               # Heritage & Olive design system & responsive layouts
│   │       │   ├── images/                       # Brand logo, navbar mark, favicon & app icon PNGs
│   │       │   └── js/                           # biovote.js, biovote-charts.js, webauthn.js, voter-passkeys.js, booth.js
│   │       └── templates/                        # Thymeleaf HTML5 views across public, auth, voter, booth, admin, super-admin
│   └── test/
│       ├── java/com/biovote/                     # 8 test suites (5 PostgreSQL integration + 3 unit) & 2 test helpers
│       └── resources/application-test.yml        # Test profile (Flyway validate, relaxed test rate limits)
└── README.md
```

### Notable Architectural Files
- [`SecurityConfig.java`](src/main/java/com/biovote/security/config/SecurityConfig.java): Role routing, CSRF cookie repository, session management, JSON vs MVC auth entry points.
- [`WebAuthnService.java`](src/main/java/com/biovote/biometric/service/WebAuthnService.java): FIDO2 registration, credential management, and booth verification ceremonies using `WebAuthnManager`.
- [`VotingService.java`](src/main/java/com/biovote/voting/service/VotingService.java): Station verification, pessimistic locking, authorization token minting/consumption, and anonymous ballot persistence.
- [`PollingStationService.java`](src/main/java/com/biovote/voting/service/PollingStationService.java): Unique officer assignment per election and overlapping-time-window conflict checks.
- [`OrganizationApplicationService.java`](src/main/java/com/biovote/organization/service/OrganizationApplicationService.java): Multi-stage institutional onboarding, duplicate detection, 5-item checklist validation, and atomic tenant/admin provisioning.

---

## 12. Module Architecture

All 12 packages inside `com.biovote` form logical domain modules within a **single modular monolith** (not separate Maven/JPMS modules).

```mermaid
flowchart LR
    SEC["security & identity"] --> ORG["organization"]
    ORG --> VOTER["voter"]
    ORG --> ELEC["election"]
    ELEC --> CAND["candidate"]
    ELEC --> ELIG["eligibility"]
    VOTER --> ELIG
    VOTER --> BIO["biometric"]
    ELEC --> VOTE["voting"]
    ELIG --> VOTE
    BIO --> VOTE
    VOTE --> RES["results"]
    CAND --> RES
    ELIG --> RES
    SEC --> AUD["audit"]
    ORG --> AUD
    VOTER --> AUD
    ELEC --> AUD
    VOTE --> AUD
    DASH["dashboard"] --> ORG
    DASH --> VOTER
    DASH --> ELEC
    DASH --> VOTE
    DASH --> RES
    DASH --> AUD
```

| Logical Module | Responsibility | Primary Services | Key Entities / Tables | Core Dependencies |
|---|---|---|---|---|
| **Identity & Security** | Authentication, password hashing, RBAC, sliding-window rate limits | `AuthService`, `CustomUserDetailsService` | `User` (`users`) | Spring Security, `AuditService` |
| **Organization** | Tenant creation, self-registration, manual review, org settings & staff | `OrganizationService`, `OrganizationApplicationService`, `DocumentStorageService` | `Organization`, `OrganizationSettings`, `OrganizationMembership`, `OrganizationAdminAssignment`, `OrganizationApplication`, `OrganizationApplicationDocument`, `OrganizationApplicationReview` | `UserRepository`, `AuditService` |
| **Voter** | Voter profile verification (`PENDING`→`VERIFIED`/`SUSPENDED`/`REJECTED`) | `VoterService` | `VoterProfile` (`voter_profiles`) | `OrganizationMembership`, `BiometricService` |
| **Biometric & WebAuthn** | Passkey enrollment, cryptographic assertion validation, hardware adapter switch | `WebAuthnService`, `BiometricService`, `WebAuthnPasskeyProvider`, `UsbFingerprintProvider` | `WebAuthnCredential`, `WebAuthnChallenge`, `BiometricCredential` | `WebAuthn4J`, `VoterProfile`, `SystemSetting` |
| **Election & Candidate** | Election lifecycle state machine (`DRAFT`..`RESULTS_PUBLISHED`) and candidates | `ElectionService`, `CandidateService` | `Election` (`elections`), `Candidate` (`candidates`) | `Organization`, `PollingStationRepository` |
| **Eligibility** | Pre-open voter eligibility & manual voter-to-polling-station distribution | `EligibilityService` | `ElectionEligibility` (`election_eligibility`) | `Election`, `VoterProfile`, `PollingStation` |
| **Voting & Stations** | Station management, officer uniqueness, booth check, token minting, ballot storage | `PollingStationService`, `VotingService` | `PollingStation`, `VotingAuthorization`, `Ballot` | `EligibilityService`, `WebAuthnService`, `BiometricService` |
| **Results & Reporting** | Vote tallying, tie calculation, visibility gating, sanitized CSV export | `ResultsService` | Reads `Election`, `Candidate`, `Ballot`, `ElectionEligibility` | `ElectionRepository`, `BallotRepository` |
| **Audit** | Immutable operational event logging across all administrative and booth flows | `AuditService` | `AuditLog` (`audit_logs`) | `User`, `Organization` |
| **Dashboard (Web)** | Server-rendered Thymeleaf views across all 5 role portals | `DashboardService`, 6 Web controllers | Read aggregations (`AdminDashboardView`) | All domain services |

---

## 13. Functional Architecture

BioVote connects four sequential macro-workflows so no election can open without verified authority, verified voters, assigned booths, and unique officers.

```mermaid
flowchart LR
    subgraph W1["1. Organization Onboarding"]
        O1["Representative Submits Application + Docs"] --> O2["Super Admin 5-Point Manual Review"]
        O2 --> O3["Org Activated & Admin Promoted"]
    end

    subgraph W2["2. Voter & Passkey Setup"]
        V1["Voter Signs Up Under Active Org"] --> V2["Org Admin Verifies Voter"]
        V2 --> V3["Voter Enrolls Touch ID / Device Passkey"]
    end

    subgraph W3["3. Election & Station Configuration"]
        E1["Org Admin Creates Election & Candidates"] --> E2["Assign Eligible Voters"]
        E2 --> E3["Create Stations, Unique Officers & Distribute Voters"]
        E3 --> E4["Open Election (Config Locked)"]
    end

    subgraph W4["4. Controlled Booth Voting & Tally"]
        B1["Polling Officer Identifies Assigned Voter"] --> B2["Voter Completes Passkey UV Check"]
        B2 --> B3["Voter Selects Candidate & Casts Ballot"]
        B3 --> B4["Close Election & Publish Results"]
    end

    W1 --> W2
    W1 --> W3
    W2 --> W4
    W3 --> W4
```

---

## 14. Data Flow Diagrams

### DFD Level 0 — Context Diagram

```mermaid
flowchart LR
    SA["Super Admin"] -->|"Review decisions, Org creation, Provider setting"| BV(("BioVote Platform"))
    BV -->|"Applications queue, Platform metrics, Audit logs"| SA

    OA["Organization Admin"] -->|"Voter approvals, Elections, Stations, Officer & voter assignments"| BV
    BV -->|"Org dashboard, Results, Audit logs, CSV reports"| OA

    PO["Polling Officer"] -->|"Station selection, Voter lookup, Session reset/revoke"| BV
    BV -->|"Eligibility check, Challenge options, Neutral receipt confirmation"| PO

    VT["Voter"] -->|"Registration, Passkey enrollment/revocation, Private ballot choice"| BV
    BV -->|"Verification status, Assigned booth info, Permitted results"| VT
```

### DFD Level 1 — Major Processes & Data Stores

```mermaid
flowchart TB
    Actors["Super Admin / Org Admin / Polling Officer / Voter / Applicant"]

    P1["1.0 Auth & RBAC"]
    P2["2.0 Organization & Staff Onboarding"]
    P3["3.0 Voter & Passkey Management"]
    P4["4.0 Election & Station Setup"]
    P5["5.0 Booth Authorization & Voting"]
    P6["6.0 Tally, Reporting & Audit"]

    D1[("users / org_memberships")]
    D2[("organizations / org_applications")]
    D3[("voter_profiles / webauthn_credentials")]
    D4[("elections / candidates / polling_stations / election_eligibility")]
    D5[("voting_authorizations / ballots")]
    D6[("audit_logs")]

    Actors --> P1 --> D1
    Actors --> P2 --> D2
    P2 --> D1
    Actors --> P3 --> D3
    Actors --> P4 --> D4
    Actors --> P5 --> D4
    P5 --> D3
    P5 --> D5
    P6 --> D4
    P6 --> D5
    P1 & P2 & P3 & P4 & P5 --> D6
    P6 --> Actors
```

### DFD Level 2 — Controlled Polling Booth Voting Workflow

> **Privacy Boundary:** The Polling Officer supervises voter lookup and challenge initiation, then steps back while the **voter personally selects the candidate and submits the ballot**. The Polling Officer never chooses a candidate on behalf of the voter.

```mermaid
flowchart TD
    S1["1. Officer Enters Member ID & Station"] --> P2["2. Retrieve Voter, Eligibility & Station"]
    P2 --> D1{"Voter VERIFIED, Eligible, Assigned to Station & Entitlement AVAILABLE?"}
    D1 -- No --> ERR1["Deny Authorization with Reason"]
    D1 -- Yes --> D2{"Election OPEN & Station ACTIVE & No Active Session?"}
    D2 -- No --> ERR2["Block Booth Challenge (409 / 400)"]
    D2 -- Yes --> P3["3. Issue Single-Use WebAuthn Challenge"]
    P3 --> P4["4. Voter Authenticates Locally via Device Passkey (UV=required)"]
    P4 --> D3{"WebAuthn4J Signature, Challenge, RP, Origin, UP, UV & signCount Valid?"}
    D3 -- No --> ERR3["Reject & Burn Challenge + Audit Failure"]
    D3 -- Yes --> P5["5. Lock Eligibility (PESSIMISTIC_WRITE) -> Mark CONSUMED"]
    P5 --> P6["6. Mint Session-Bound SHA-256 Token (TTL 300s)"]
    P6 --> P7["7. Voter Privately Selects Candidate & Confirms"]
    P7 --> P8["8. Atomically Consume Authorization Token"]
    P8 --> P9["9. Insert Unlinked Ballot + Generate BV-XXXX Receipt"]
    P9 --> P10["10. Display Neutral Confirmation & Reset Station UI"]
```

---

## 15. Entity Relationship Diagram

The diagram below illustrates the core entity relationships across the **20 PostgreSQL tables** defined in Flyway migrations [`V1`](src/main/resources/db/migration/V1__initial_schema.sql) through [`V6`](src/main/resources/db/migration/V6__webauthn_passkeys.sql) (`system_settings` is a standalone configuration table without foreign keys). Notice that `ballots` and `voting_authorizations` intentionally have **zero foreign keys** to `voter_profiles`, `users`, or each other.

```mermaid
erDiagram
    organizations ||--o{ organization_memberships : "has members"
    organizations ||--o| organization_settings : "configures"
    organizations ||--o{ organization_admin_assignments : "administered by"
    organizations ||--o{ elections : "conducts"
    organizations ||--o{ polling_stations : "scopes"
    organizations ||--o{ audit_logs : "scopes logs"

    users ||--o{ organization_memberships : "belongs to"
    users ||--o{ organization_admin_assignments : "assigned admin"
    users ||--o| voter_profiles : "has voter profile"
    users ||--o{ organization_applications : "submits"
    users ||--o{ polling_stations : "assigned officer"

    organization_applications ||--o{ organization_application_documents : "attaches"
    organization_applications ||--o{ organization_application_reviews : "reviewed in"
    organization_applications }o--o| organizations : "activates"

    voter_profiles ||--o{ webauthn_credentials : "enrolls passkeys"
    voter_profiles ||--o{ webauthn_challenges : "authenticates via"
    voter_profiles ||--o| biometric_credentials : "adapter credential"
    voter_profiles ||--o{ election_eligibility : "eligible in"

    elections ||--o{ candidates : "lists"
    elections ||--o{ polling_stations : "operates booths"
    elections ||--o{ election_eligibility : "grants entitlement"
    elections ||--o{ voting_authorizations : "issues tokens"
    elections ||--o{ ballots : "collects anonymous ballots"

    polling_stations ||--o{ election_eligibility : "assigned booth"
    polling_stations ||--o{ voting_authorizations : "session-bound booth"
    candidates ||--o{ ballots : "receives vote"

    organizations {
        bigint id PK
        varchar name UK
        varchar organization_type
        varchar status
        varchar verification_status
    }
    users {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar role
        varchar account_status
    }
    voter_profiles {
        bigint id PK
        bigint user_id FK
        varchar verification_status
        varchar webauthn_user_handle UK
    }
    webauthn_credentials {
        bigint id PK
        bigint voter_id FK
        varchar credential_id UK
        bytea cose_public_key
        bigint sign_count
        varchar status
    }
    elections {
        bigint id PK
        bigint organization_id FK
        varchar status
        varchar result_visibility
        timestamptz start_time
        timestamptz end_time
    }
    polling_stations {
        bigint id PK
        bigint organization_id FK
        bigint election_id FK
        bigint assigned_officer_id FK
        varchar station_code
        varchar status
    }
    election_eligibility {
        bigint id PK
        bigint election_id FK
        bigint voter_id FK
        bigint polling_station_id FK
        varchar eligibility_status
        varchar entitlement_status
    }
    voting_authorizations {
        bigint id PK
        bigint election_id FK
        bigint polling_station_id FK
        varchar token_hash UK
        varchar session_binding_hash
        varchar status
        timestamptz expires_at
    }
    ballots {
        bigint id PK
        bigint election_id FK
        bigint candidate_id FK
        varchar receipt_id UK
        varchar ballot_status
        timestamptz submitted_at
    }
```

> **Transparency Note on Ballot Secrecy:** At the relational schema level, `ballots` stores no `voter_id`, `user_id`, or `authorization_id`, preventing direct SQL joins from voter identity to candidate choice. However, because `authorizeVoting` updates `election_eligibility.entitlement_status` (`CONSUMED`) immediately prior to ballot submission and timestamps (`submitted_at`, `consumed_at`, `audit_logs.timestamp`) are recorded, narrow timing correlation under very low booth traffic remains a known prototype limitation (see [Section 28](#28-limitations-and-future-scope)).

---

## 16. Use Case Diagram

```mermaid
flowchart LR
    SA["Super Admin"]
    OA["Organization Admin"]
    PO["Polling Officer"]
    VT["Voter"]
    AP["Applicant"]

    subgraph SystemBoundary["BioVote System Boundary"]
        UC1(["Submit Org Application & Upload Docs"])
        UC2(["Track Application & Respond to Review"])
        UC3(["Manual 5-Point Checklist Review & Org Activation"])
        UC4(["Manage Orgs, Staff & Global Biometric Provider"])
        UC5(["Verify Voter Registrations & Reset Credentials"])
        UC6(["Configure Elections, Candidates & Eligibility"])
        UC7(["Create Polling Stations, Assign Officers & Voters"])
        UC8(["Open/Close Election, Publish Results & Export CSV"])
        UC9(["Enroll & Revoke Touch ID / WebAuthn Passkeys"])
        UC10(["View Assigned Stations, Eligibility & Published Results"])
        UC11(["Check Voter Eligibility & Initiate Booth Passkey Auth"])
        UC12(["Cast Secret Ballot at Authorized Polling Station"])
    end

    AP --> UC1
    AP --> UC2
    SA --> UC3
    SA --> UC4
    SA --> UC8
    OA --> UC5
    OA --> UC6
    OA --> UC7
    OA --> UC8
    VT --> UC9
    VT --> UC10
    VT --> UC12
    PO --> UC11
```

---

## 17. Activity Diagrams

### 17.1 Organization Registration and Manual Approval
```mermaid
flowchart TD
    A(["Start"]) --> B["Applicant submits org info, representative details & docs"]
    B --> C{"Valid file types, sizes & schema?"}
    C -- No --> C1["Return 400 validation errors"] --> Z(["End"])
    C -- Yes --> D["Create APPLICANT user & PENDING application + duplicate check"]
    D --> E["Super Admin inspects docs & marks UNDER_REVIEW"]
    E --> F{"Decision"}
    F -- Request Info --> G["NEEDS_MORE_INFORMATION -> Applicant uploads docs"] --> E
    F -- Reject --> H["Set REJECTED with reason -> Audit log"] --> Z
    F -- Approve --> I{"All 5 checklist items checked & method provided?"}
    I -- No --> I1["Reject approval (400)"] --> E
    I -- Yes --> J["Tx: Create Organization, Default PRIVATE Settings, Promote Admin"] --> Z
```

### 17.2 Election Creation and Opening
```mermaid
flowchart TD
    A(["Start"]) --> B["Org Admin creates election (DRAFT)"]
    B --> C["Add >= 2 ACTIVE candidates"]
    C --> D["Assign verified org voters to election_eligibility"]
    D --> E["Create ACTIVE polling stations with unique officers & assign voters"]
    E --> F{"Admin clicks Open Election"}
    F --> G{"Candidates >= 2, Eligible > 0, All stations have officer, All eligible voters assigned?"}
    G -- No --> G1["Block transition with BusinessRuleException (400)"] --> E
    G -- Yes --> H["Status -> OPEN (configuration locked)"] --> Z(["End"])
```

### 17.3 Voter Registration and Eligibility
```mermaid
flowchart TD
    A(["Start"]) --> B["User registers under ACTIVE organization"]
    B --> C["Account PENDING, VoterProfile PENDING"]
    C --> D["Org Admin reviews voter profile"]
    D -- Reject --> E["VerificationStatus = REJECTED"] --> Z(["End"])
    D -- Approve --> F["User ACTIVE, Membership ACTIVE, VoterProfile VERIFIED"]
    F --> G["Admin assigns voter to election (ELIGIBLE, AVAILABLE)"]
    G --> H["Admin assigns voter to specific PollingStation"] --> Z
```

### 17.4 Polling Station Allocation
```mermaid
flowchart TD
    A(["Start"]) --> B["Admin selects election & officer"]
    B --> C{"Officer belongs to org, has POLLING_OFFICER role, unassigned in election, no overlapping schedule?"}
    C -- No --> C1["Reject officer assignment (409/400)"] --> Z(["End"])
    C -- Yes --> D["Assign officer to PollingStation"]
    D --> E["Admin selects eligible voters & target station"]
    E --> F{"Any voter already VOTED or assigned elsewhere without confirmReassignment=true?"}
    F -- Yes --> F1["Block with current station conflict (409/400)"] --> E
    F -- No --> G["Save polling_station_id on election_eligibility"] --> Z
```

### 17.5 Passkey Registration
```mermaid
flowchart TD
    A(["Start"]) --> B["Verified Voter clicks Register Passkey"]
    B --> C["POST /api/v1/webauthn/register/options -> PENDING Challenge (120s)"]
    C --> D["Browser invokes navigator.credentials.create(UV=required)"]
    D --> E{"Device user verification succeeds?"}
    E -- No --> E1["Browser cancels / error alert"] --> Z(["End"])
    E -- Yes --> F["POST /api/v1/webauthn/register/finish"]
    F --> G["Backend atomically burns challenge (REQUIRES_NEW) & validates WebAuthn4J attestation"]
    G --> H{"Valid RP, Origin, UP, UV?"}
    H -- No --> H1["Reject registration + Audit failure"] --> Z
    H -- Yes --> I["Persist COSE public key & metadata in webauthn_credentials"] --> Z
```

### 17.6 Voter Authentication at Booth
```mermaid
flowchart TD
    A(["Start"]) --> B["Polling Officer runs /booth-check"]
    B --> C{"Station active, voter VERIFIED, assigned to station, not yet voted?"}
    C -- No --> C1["Display denial reason"] --> Z(["End"])
    C -- Yes --> D["POST /api/v1/voting/biometric/options"]
    D --> E["Browser calls navigator.credentials.get(UV=required)"]
    E --> F["Voter verifies via Touch ID or cross-device Phone QR"]
    F --> G["POST /api/v1/voting/authorize"]
    G --> H{"WebAuthn4J validates signature, UV, UP, signCount & burned challenge?"}
    H -- No --> H1["Deny token & audit failure"] --> Z
    H -- Yes --> I["Return single-use session-bound authorizationToken"] --> Z
```

### 17.7 Controlled Voting Workflow
```mermaid
flowchart TD
    A(["Start"]) --> B["Voter views candidate grid on station screen"]
    B --> C["Voter selects candidate & clicks Review"]
    C --> D["Voter confirms on Review step"]
    D --> E["POST /api/v1/voting/ballots (electionId, stationId, token, candidateId)"]
    E --> F{"Token hash valid, UNUSED, unexpired, same officer HTTP session?"}
    F -- No --> F1["Reject (401/409/410) & audit failure"] --> Z(["End"])
    F -- Yes --> G["Atomic consume authorizationToken & insert unlinked Ballot"]
    G --> H["Show neutral BV-XXXX receipt & clear UI for next voter"] --> Z
```

---

## 18. Sequence Diagrams

### 18.1 User Login
```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant B as Browser
    participant RL as RateLimitFilter
    participant SC as SecurityConfig / Spring Security
    participant C as CustomUserDetailsService
    participant DB as PostgreSQL

    U->>B: Enter email & password on /login
    B->>RL: POST /login (CSRF + credentials)
    RL->>SC: Pass if <= 30 req/min
    SC->>C: loadUserByUsername(email)
    C->>DB: SELECT user + active org membership
    DB-->>C: User (BCrypt hash, Role, AccountStatus)
    SC->>SC: Verify BCryptPasswordEncoder(12)
    SC-->>B: Create JSESSIONID & role redirect (/super-admin, /admin, /booth, /voter, /org-applications/my)
```

### 18.2 Organization Approval
```mermaid
sequenceDiagram
    autonumber
    actor SA as Super Admin
    participant B as Browser
    participant C as SuperAdminWebController
    participant S as OrganizationApplicationService
    participant DB as PostgreSQL

    SA->>B: Check all 5 checklist items + verification method, confirm modal
    B->>C: POST /super-admin/applications/{id}/approve
    C->>S: approveApplication(id, reviewerId, request)
    S->>DB: Verify status in (PENDING, UNDER_REVIEW, NEEDS_MORE_INFORMATION)
    S->>S: Validate all 5 boolean checks & non-blank method
    S->>DB: INSERT organizations, organization_settings (PRIVATE), organization_admin_assignments
    S->>DB: UPDATE users SET role='ELECTION_ADMIN' & organization_memberships ACTIVE
    S->>DB: INSERT organization_application_reviews & audit_logs
    S-->>C: OrganizationApplicationDetailResponse (APPROVED)
    C-->>B: Redirect /super-admin/applications/{id} with success alert
```

### 18.3 Election Creation
```mermaid
sequenceDiagram
    autonumber
    actor OA as Organization Admin
    participant B as Browser
    participant C as AdminWebController
    participant S as ElectionService
    participant DB as PostgreSQL

    OA->>B: Fill title, category, visibility, start/end times
    B->>C: POST /admin/elections
    C->>S: createElection(orgId, actorId, request)
    S->>S: Enforce org scoping & endTime > startTime
    S->>DB: INSERT elections (status='DRAFT', result_visibility)
    S->>DB: INSERT audit_logs (ELECTION_CREATED)
    S-->>C: ElectionResponse
    C-->>B: Redirect /admin/elections/{id}
```

### 18.4 Voter Assignment to Polling Station
```mermaid
sequenceDiagram
    autonumber
    actor OA as Organization Admin
    participant B as Browser
    participant C as ElectionController / AdminWebController
    participant S as EligibilityService
    participant DB as PostgreSQL

    OA->>B: Select eligible voters & target station
    B->>C: POST /admin/elections/{id}/polling-stations/assign-voters
    C->>S: assignVotersToStation(electionId, orgId, actorId, request)
    S->>DB: Validate election editable & station belongs to election
    S->>DB: SELECT election_eligibility FOR UPDATE (sorted voterIds)
    S->>S: Reject ALREADY_VOTED; require confirmReassignment if moving stations
    S->>DB: UPDATE polling_station_id, station_assigned_at, station_assigned_by
    S->>DB: INSERT audit_logs
    S-->>C: Updated EligibilityRecordResponse list
```

### 18.5 Passkey Registration (Browser + Backend)
```mermaid
sequenceDiagram
    autonumber
    actor V as Verified Voter
    participant B as Browser (webauthn.js)
    participant A as Device Authenticator (Touch ID / Passkey)
    participant C as WebAuthnController
    participant S as WebAuthnService
    participant DB as PostgreSQL

    V->>B: Click "Register Passkey"
    B->>C: POST /api/v1/webauthn/register/options
    C->>S: startRegistrationChallenge(voterUserId, sessionId, request)
    S->>DB: Cancel old PENDING, INSERT webauthn_challenges (32B random, TTL 120s)
    S-->>B: PublicKeyCredentialCreationOptions JSON (userVerification="required")
    B->>A: navigator.credentials.create(publicKey)
    A-->>V: Prompt Touch ID / Biometric
    V-->>A: Verify fingerprint locally
    A-->>B: AttestationObject + ClientDataJSON + CredentialID
    B->>C: POST /api/v1/webauthn/register/finish
    C->>S: finishRegistration(...)
    S->>DB: REQUIRES_NEW atomic challenge burn (status=CONSUMED)
    S->>S: WebAuthn4J validate(RegistrationRequest, ServerProperty, UV=true, UP=true)
    S->>DB: INSERT webauthn_credentials (COSE public key, signCount)
    S-->>B: 201 Created PasskeyCredentialSummaryResponse
```

### 18.6 Passkey Authentication & 18.7 Controlled Voting & 18.8 Ballot Submission
```mermaid
sequenceDiagram
    autonumber
    actor PO as Polling Officer
    actor V as Voter
    participant B as Booth Browser (booth.js + webauthn.js)
    participant A as Authenticator (Touch ID / Phone QR)
    participant C as VotingController
    participant VS as VotingService
    participant WS as WebAuthnService
    participant DB as PostgreSQL

    PO->>B: Enter Voter Member ID & click Verify
    B->>C: POST /api/v1/voting/booth-check
    C->>VS: checkVoterForBooth(...)
    VS->>DB: Validate station, officer, voter VERIFIED, eligibility & station lock
    VS-->>B: BoothCheckResponse (canProceedToBiometric=true)

    PO->>B: Click "Authenticate with Touch ID / Passkey"
    B->>C: POST /api/v1/voting/biometric/options
    C->>VS: initiateBoothBiometricChallenge(...)
    VS->>WS: startVotingVerificationChallenge(...) -> INSERT PENDING challenge
    VS-->>B: PasskeyAuthenticationOptionsResponse (allowCredentials, UV=required)
    B->>A: navigator.credentials.get(publicKey)
    V-->>A: Local biometric / cross-device QR confirmation
    A-->>B: Assertion (authenticatorData, clientDataJSON, signature, rawId)

    B->>C: POST /api/v1/voting/authorize (assertion)
    C->>VS: authorizeVoting(...)
    VS->>DB: SELECT election_eligibility FOR UPDATE (PESSIMISTIC_WRITE)
    VS->>WS: verifyVotingAssertion(assertion) -> REQUIRES_NEW challenge burn + WebAuthn4J validate
    VS->>DB: UPDATE election_eligibility SET entitlement_status='CONSUMED'
    VS->>DB: INSERT voting_authorizations (SHA-256 token_hash, session_binding_hash, NO voter_id)
    VS-->>B: AuthorizeVotingResponse (raw authorizationToken + candidates)

    Note over PO,V: Officer steps back; Voter privately selects candidate
    V->>B: Select candidate & Confirm Vote
    B->>C: POST /api/v1/voting/ballots (electionId, stationId, token, candidateId)
    C->>VS: submitBallot(...)
    VS->>VS: Verify constant-time sessionBindingHash match
    VS->>DB: Atomic UPDATE voting_authorizations SET status='CONSUMED' WHERE status='ISSUED' AND expires_at > NOW
    VS->>DB: INSERT ballots (election_id, candidate_id, receipt_id BV-XXXX; NO voter_id/auth_id)
    VS->>DB: INSERT audit_logs (BALLOT_RECORDED; stationCode only)
    VS-->>B: 201 Created BallotReceiptResponse
```

---

## 19. Authentication and WebAuthn Architecture

BioVote implements real **FIDO2 / WebAuthn** authentication via [`WebAuthnService`](src/main/java/com/biovote/biometric/service/WebAuthnService.java) powered by **`com.webauthn4j:webauthn4j-core` (`0.32.1.RELEASE`)** and `WebAuthnPasskeyProvider`.

### How Biometrics Actually Work in BioVote
- When a voter registers or authenticates a passkey, the browser invokes `navigator.credentials.create()` or `navigator.credentials.get()` via [`webauthn.js`](src/main/resources/static/js/webauthn.js).
- Biometric matching (such as **Apple Touch ID** inside macOS Secure Enclave or **Face ID / Touch ID** via cross-device QR passkey prompts) executes **entirely inside the user's device hardware**.
- **BioVote never captures, transmits, or stores raw fingerprint images or fingerprint templates.** BioVote stores only the **COSE public key** (`cose_public_key`), serialized `attested_credential_data`, `credential_id`, `user_handle`, transport hints, `backup_eligible`/`backup_state` flags, and signature counter (`sign_count`) in `webauthn_credentials`.

### Server-Side Cryptographic & Protocol Controls
1. **Fresh Single-Use Challenges (`webauthn_challenges`):** 32-byte `SecureRandom` Base64URL challenges with configurable TTL (`biovote.webauthn.challenge-ttl-seconds`, default `120s`), bound to `ceremony_type`, `voter_id`, `initiated_by_user_id`, optional `election_id`/`polling_station_id`, and `session_binding_hash`.
2. **Atomic Replay Protection (`REQUIRES_NEW`):** `consumeAndVerifyChallenge` marks a challenge `CONSUMED` in an independent `PROPAGATION_REQUIRES_NEW` transaction before running cryptographic verification, so tampered assertions immediately burn the challenge and cannot be replayed.
3. **Mandatory User Presence (`UP`) & User Verification (`UV`):** Both `RegistrationParameters` and `AuthenticationParameters` enforce `userPresenceRequired = true` and `userVerificationRequired = true` (`biovote.webauthn.require-user-verification: true`), and `WebAuthnService` explicitly asserts `authData.isFlagUV()` and `authData.isFlagUP()`.
4. **Supported Algorithms & Origins:** Configures `ES256`, `ES384`, `ES512`, `RS256`, and `EdDSA`, validating `ServerProperty` against configured `rp-id` and `allowed-origins`.
5. **Signature Counter Anomaly Check:** Rejects assertions (`401 SIGN_COUNTER_ANOMALY`) when either stored or returned `signCount > 0` and `returnedSignCount <= storedSignCount`.
6. **Hardware Adapter Separation (`BiometricProvider`):** Switching `biometric.active_provider` to `USB_FINGERPRINT` routes checks to `UsbFingerprintProvider`, which intentionally returns `503 USB_BIOMETRIC_UNAVAILABLE` with no silent fallback.

---

## 20. API Documentation

All JSON endpoints under `/api/v1` wrap payloads in `ApiResponse<T>` (`success`, `message`, `data`, `timestamp`) or `ApiErrorResponse` (`success=false`, `status`, `errorCode`, `message`, `path`, `fieldErrors`, `timestamp`). State-changing requests require a valid CSRF token (`X-XSRF-TOKEN` header matching `XSRF-TOKEN` cookie).

### Authentication (`/api/v1/auth`)
| HTTP Method | Endpoint | Purpose | Access |
|---|---|---|---|
| `POST` | `/api/v1/auth/register` | Register a new `PENDING` voter account | `permitAll` |
| `POST` | `/api/v1/auth/login` | Authenticate email/password and establish HTTP session | `permitAll` |
| `POST` | `/api/v1/auth/logout` | Invalidate HTTP session & clear security context | `permitAll` |
| `GET` | `/api/v1/auth/me` | Fetch authenticated principal summary | Authenticated |

### WebAuthn Passkeys & Biometrics (`/api/v1/webauthn`, `/api/v1`)
| HTTP Method | Endpoint | Purpose | Access |
|---|---|---|---|
| `POST` | `/api/v1/webauthn/register/options` | Generate WebAuthn passkey registration challenge | `VOTER` |
| `POST` | `/api/v1/webauthn/register/finish` | Verify attestation & store public-key credential | `VOTER` |
| `GET` | `/api/v1/webauthn/credentials` | List enrolled passkeys (summaries) for current voter | `VOTER` |
| `POST` | `/api/v1/webauthn/credentials/manage-options` | Generate passkey assertion challenge for revocation reauth | `VOTER` |
| `POST` | `/api/v1/webauthn/credentials/{credentialRowId}/revoke` | Revoke active passkey using password or passkey reauth | `VOTER` |
| `GET` | `/api/v1/biometrics/status` | View current enrollment & active platform provider status | `VOTER`, `POLLING_OFFICER`, `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `POST` | `/api/v1/admin/biometrics/{voterId}/reset` | Audited reset of voter biometric credentials | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `POST` | `/api/v1/admin/biometrics/provider` | Switch active platform biometric provider (`providerType`) | `SUPER_ADMIN` |

### Organization Onboarding & Management (`/api/v1`)
| HTTP Method | Endpoint | Purpose | Access |
|---|---|---|---|
| `POST` | `/api/v1/organization-applications` | Submit onboarding application (`multipart/form-data`) | `permitAll` |
| `GET` | `/api/v1/organization-applications/my` | List caller's submitted onboarding applications | Authenticated |
| `GET` | `/api/v1/organization-applications/my/{id}` | View full detail of own application | Authenticated |
| `POST` | `/api/v1/organization-applications/my/{id}/respond` | Submit clarification notes & extra documents | Authenticated |
| `POST` | `/api/v1/organization-applications/my/{id}/withdraw` | Withdraw pending application | Authenticated |
| `GET` | `/api/v1/organization-applications/{appId}/documents/{docId}` | Download supporting document (`nosniff`) | Applicant owner or `SUPER_ADMIN` |
| `GET` | `/api/v1/super-admin/organization-applications/stats` | Application pipeline counts | `SUPER_ADMIN` |
| `GET` | `/api/v1/super-admin/organization-applications` | Search/filter/paginate all onboarding applications | `SUPER_ADMIN` |
| `GET` | `/api/v1/super-admin/organization-applications/{id}` | Inspect complete application, checklist & review log | `SUPER_ADMIN` |
| `POST` | `/api/v1/super-admin/organization-applications/{id}/under-review` | Transition application to `UNDER_REVIEW` | `SUPER_ADMIN` |
| `POST` | `/api/v1/super-admin/organization-applications/{id}/request-info` | Request clarification (`NEEDS_MORE_INFORMATION`) | `SUPER_ADMIN` |
| `POST` | `/api/v1/super-admin/organization-applications/{id}/approve` | Complete 5-item checklist, activate org & promote admin | `SUPER_ADMIN` |
| `POST` | `/api/v1/super-admin/organization-applications/{id}/reject` | Reject onboarding application with reason | `SUPER_ADMIN` |
| `GET` | `/api/v1/organizations` | List organizations (active only for non-SuperAdmin) | `permitAll` |
| `GET` | `/api/v1/organizations/{id}` | Get organization details (tenant-checked) | Authenticated |
| `POST` | `/api/v1/organizations` | Create organization directly | `SUPER_ADMIN` |
| `PATCH` | `/api/v1/organizations/{id}` | Update organization details or `ACTIVE`/`SUSPENDED` status | `SUPER_ADMIN` |
| `PATCH` | `/api/v1/organizations/{id}/profile` | Update permitted org profile fields | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `GET` / `PATCH` | `/api/v1/organizations/{id}/settings` | Read or update default result visibility settings | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `GET` | `/api/v1/organizations/{id}/staff` | List org `ELECTION_ADMIN` & `POLLING_OFFICER` staff | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `POST` | `/api/v1/organizations/{id}/polling-officers` | Provision org-scoped `POLLING_OFFICER` | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `POST` | `/api/v1/organizations/{id}/staff` | Provision `ELECTION_ADMIN` or `POLLING_OFFICER` | `SUPER_ADMIN` |

### Voters, Elections, Stations, Voting, Results & Audit (`/api/v1`)
| HTTP Method | Endpoint | Purpose | Access |
|---|---|---|---|
| `GET` | `/api/v1/voters/me` | View own voter profile & biometric status | `VOTER` |
| `GET` | `/api/v1/admin/voters` | Search/filter/paginate organization voters | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `GET` | `/api/v1/admin/voters/{id}` | Inspect voter profile details | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `PATCH` | `/api/v1/admin/voters/{id}/{approve\|reject\|suspend\|reactivate}` | Manage voter verification & account lifecycle | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `POST` / `GET` / `PATCH` | `/api/v1/elections` & `/api/v1/elections/{id}` | Create, list/filter, inspect, or edit elections | `ELECTION_ADMIN`, `SUPER_ADMIN` (`GET` any auth) |
| `POST` | `/api/v1/elections/{id}/{schedule\|open\|close\|publish-results\|cancel}` | Validated election lifecycle transitions | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `POST` / `PATCH` / `DELETE` | `/api/v1/elections/{id}/candidates` & `/{candidateId}` | Manage candidates before election opens | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `POST` / `GET` / `DELETE` | `/api/v1/elections/{id}/eligibility` & `/{voterId}` | Assign, list, or revoke voter eligibility | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `GET` / `POST` / `PATCH` | `/api/v1/elections/{id}/polling-stations` & `/{stationId}/{officer\|status}` | Create stations, assign unique officers, toggle status | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `POST` / `DELETE` | `/api/v1/elections/{id}/polling-stations/assign-voters` & `/voters/{voterId}` | Manually distribute/unassign voters across stations | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `GET` | `/api/v1/voting/stations/my` | List active polling stations assigned to current officer | `POLLING_OFFICER` |
| `GET` | `/api/v1/voting/stations/{stationId}/voters` | Search voter roll assigned to officer's station | `POLLING_OFFICER` |
| `POST` | `/api/v1/voting/booth-check` | Verify voter identity, station assignment & entitlement | `POLLING_OFFICER` |
| `POST` | `/api/v1/voting/biometric/options` | Generate booth WebAuthn authentication challenge | `POLLING_OFFICER` |
| `POST` | `/api/v1/voting/authorize` | Validate assertion, lock eligibility & issue SHA-256 token | `POLLING_OFFICER` |
| `POST` | `/api/v1/voting/ballots` | Submit anonymous ballot (`electionId`, `pollingStationId`, `authorizationToken`, `candidateId`) | `POLLING_OFFICER` |
| `POST` | `/api/v1/voting/authorizations/revoke` | Revoke unused station authorization token | `POLLING_OFFICER` |
| `GET` | `/api/v1/voting/receipt/{receiptId}` | Verify recorded receipt without exposing choice | `POLLING_OFFICER`, `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `GET` | `/api/v1/elections/{id}/results` | Fetch tally JSON (gated by visibility & status) | `permitAll` (Service-enforced policy) |
| `GET` | `/api/v1/elections/{id}/results/export` | Download sanitized UTF-8 CSV tally report | `ELECTION_ADMIN`, `SUPER_ADMIN` |
| `GET` | `/api/v1/admin/audit-logs` | Paginated, filterable organization/platform audit logs | `ELECTION_ADMIN`, `SUPER_ADMIN` |

<details>
<summary><strong>Click to expand: Sample Request &amp; Response JSON Payloads (Actual DTO Fields)</strong></summary>

#### `POST /api/v1/voting/authorize` Request (`AuthorizeVotingRequest`)
```json
{
  "electionId": 1,
  "pollingStationId": 2,
  "memberIdentifier": "BCET-CSE-003",
  "assertion": {
    "challenge": "base64url-challenge",
    "credentialId": "base64url-credential-id",
    "rawId": "base64url-raw-id",
    "clientDataJSON": "base64url-client-data",
    "authenticatorData": "base64url-auth-data",
    "signature": "base64url-signature",
    "userHandle": "base64url-user-handle"
  }
}
```

#### `POST /api/v1/voting/ballots` Request (`SubmitBallotRequest`) &amp; Response (`BallotReceiptResponse`)
```json
// Request (notice: NO voterId or userId field exists)
{
  "electionId": 1,
  "pollingStationId": 2,
  "authorizationToken": "single-use-random-token",
  "candidateId": 10
}

// 201 Created Response
{
  "success": true,
  "message": "Anonymous ballot recorded successfully",
  "data": {
    "receiptId": "BV-48A1-9F02-C319",
    "electionId": 1,
    "electionTitle": "CSE Class Representative Election",
    "submittedAt": "2026-12-15T18:10:00Z",
    "ballotStatus": "VALID",
    "message": "Your anonymous ballot has been recorded."
  },
  "timestamp": "2026-12-15T18:10:00Z"
}
```

#### `POST /api/v1/super-admin/organization-applications/{id}/approve` (`ManualVerificationRequest`)
```json
{
  "orgIdentityVerified": true,
  "officialContactConfirmed": true,
  "applicantIdentityReviewed": true,
  "applicantAuthorityConfirmed": true,
  "documentsReviewed": true,
  "verificationMethod": "Verified institutional domain and registrar landline callback",
  "notes": "Signed authorization letter matched official contact record."
}
```

</details>

---

## 21. Database Design and Relationships

PostgreSQL (`16+`) is configured with `spring.jpa.hibernate.ddl-auto: validate` and **Flyway** migrations `V1`–`V6`:

### Key Integrity Mechanisms (Database vs. Service Layer)

| Integrity Rule | Enforced in PostgreSQL (`V1`–`V6`) | Enforced in Java Service Layer |
|---|---|---|
| Unique org name (case-insensitive) | `UNIQUE INDEX uq_organizations_name_lower` | Duplicate application flag (`OrganizationApplicationService`) |
| Unique user email & member ID per org | `users.email UNIQUE`, `uq_org_member_identifier (organization_id, member_identifier)` | `DuplicateResourceException` pre-checks |
| Election window validity | `CHECK (end_time > start_time)` | `BusinessRuleException` before save/update |
| Unique candidate name & ID per election | `uq_candidate_name_per_election`, partial index `uq_candidate_member_per_election` | Pre-open `isEditable()` checks |
| One eligibility record per voter/election | `uq_election_voter_eligibility (election_id, voter_id)` | Bulk assignment deduplication & tenant matching |
| One station per officer per election | Partial unique index `uq_polling_station_officer_per_election (election_id, assigned_officer_id)` | Overlapping time-window check (`PollingStationService`) |
| Station belongs to same election | Composite FK `fk_eligibility_station_same_election (election_id, polling_station_id)` | `ALREADY_VOTED` block & explicit reassignment confirm |
| Single-use challenge & auth token | `webauthn_challenges.challenge UNIQUE`, `voting_authorizations.token_hash UNIQUE` | `REQUIRES_NEW` challenge burn + atomic JPQL `consumeAtomically` |
| Duplicate-vote prevention | `uq_election_voter_eligibility` + unique `token_hash` + `receipt_id UNIQUE` | `PESSIMISTIC_WRITE` row lock on `ElectionEligibility` |
| Identity-to-ballot unlinkability | Zero `voter_id` / `user_id` / `authorization_id` columns on `ballots` & `voting_authorizations` | Receipts & audit logs exclude candidate selection & voter linkage |

---

## 22. Security Architecture

```mermaid
flowchart TB
    Req["Incoming HTTP Request"] --> RL["RateLimitFilter (30 POST/min auth & biometric)"]
    RL --> CSRF["CSRF Check (CookieCsrfTokenRepository)"]
    CSRF --> Auth["Session Auth (JSESSIONID, SameSite=Lax, HttpOnly)"]
    Auth --> RBAC["URL Matchers + @PreAuthorize RBAC"]
    RBAC --> Tenant["Tenant Isolation Check (organizationId == actor.organizationId)"]
    Tenant --> Tx["Transactional Business Rules + PESSIMISTIC_WRITE Locks"]
    Tx --> Crypto["WebAuthn4J Cryptographic Assertion & SHA-256 Token Hash"]
    Crypto --> Audit["AuditService (Non-secret metadata; REQUIRES_NEW on security failures)"]
```

- **Password Storage:** `BCryptPasswordEncoder` with strength `12`.
- **Session & CSRF Protection:** Stateful `JSESSIONID` (`30m` timeout, `http-only: true`, `same-site: lax`) paired with `CookieCsrfTokenRepository.withHttpOnlyFalse()`.
- **Rate Limiting:** `RateLimitFilter` limits `POST` requests per client IP per 60-second window (`30` default for auth and biometric routes).
- **Safe Document Uploads:** Organization documents (`PDF`, `PNG`, `JPEG` up to `5 MB`) are validated by extension, declared MIME type, and actual file magic bytes (`DocumentStorageService`), saved outside static web roots under random UUID filenames with SHA-256 checksums, and streamed only through authenticated access-checked endpoints with `X-Content-Type-Options: nosniff`.
- **Safe Error Handling & CSV Sanitization:** `application.yml` suppresses server stack traces (`include-stacktrace: never`, `include-message: never`), `ApiExceptionHandler`/`WebExceptionHandler` return controlled messages, and `CsvExportUtil` neutralizes spreadsheet formula prefixes (`=`, `+`, `-`, `@`).

---

## 23. Voting Architecture and Ballot Confidentiality

BioVote strictly separates **who is allowed to vote** from **what ballot was cast** across six distinct stages:

```mermaid
flowchart LR
    ID["1. Voter Identity (users / voter_profiles)"] -->|"Verified org member"| EL["2. Eligibility (election_eligibility PESSIMISTIC_WRITE)"]
    EL -->|"Marks CONSUMED (stores NO ballot/token link)"| VA["3. VotingAuthorization (SHA-256 token_hash + session_binding_hash; NO voter_id)"]
    VA -->|"Atomic single-use consume on booth submit"| BL["4. Ballot (election_id, candidate_id, receipt_id; NO voter_id / auth_id)"]
    BL -->|"Aggregated counts only"| REP["5. ElectionResultsResponse (Visible per ResultVisibility)"]
```

1. **Voter Identity (`voter_profiles`):** Holds verification status and `webauthn_user_handle`.
2. **Eligibility Verification (`election_eligibility`):** Tracks `ELIGIBLE`/`AVAILABLE` → `CONSUMED` and station assignment (`polling_station_id`), never storing any ballot or token identifier.
3. **Voting Authorization (`voting_authorizations`):** Stores only `election_id`, `polling_station_id`, SHA-256 `token_hash`, and `session_binding_hash` (locking the token to the issuing officer's HTTP session and booth).
4. **Ballot Submission (`ballots`):** Stores only `election_id`, `candidate_id`, `receipt_id`, `submitted_at`, and `ballot_status`.
5. **Participation vs. Choice:** `Voter` and `Admin` views show *whether* a voter voted (`CONSUMED`), whereas `ResultsService` reports *aggregate tallies* per candidate once an election is closed and published under `ResultVisibility` rules (`PRIVATE`, `ORGANIZATION_MEMBERS`, `PUBLIC`).

---

## 24. Installation and Local Setup

### Prerequisites
- **Java 25 JDK** (verified in `pom.xml` and `Dockerfile`)
- **PostgreSQL 16+** (or Docker + Docker Compose)
- **Maven Wrapper** (`./mvnw` included in the repository)
- **Frontend:** Served directly by Spring Boot (Thymeleaf + static assets); no Node.js/npm build step is required.

### Option A: Docker Compose (Recommended)
1. Copy the environment template:
   ```bash
   cp .env.example .env
   ```
   Review `.env` and update values as appropriate before starting containers.
2. Build and start PostgreSQL + BioVote:
   ```bash
   docker compose up --build -d
   ```
3. Open `http://localhost:8080`.

### Option B: Local PostgreSQL + Maven Wrapper
1. Create PostgreSQL user and database matching your local configuration (replace `<password>` with your chosen local credential):
   ```sql
   CREATE USER biovote WITH PASSWORD '<password>';
   CREATE DATABASE biovote OWNER biovote;
   ```
2. Export environment variables (or configure `.env` / shell variables — see `.env.example`):
   ```bash
   export DB_HOST=localhost
   export DB_PORT=5432
   export DB_NAME=biovote
   export DB_USERNAME=biovote
   export DB_PASSWORD=<password>
   export BIOVOTE_BIOMETRIC_PROVIDER=WEBAUTHN_PASSKEY
   export BIOVOTE_WEBAUTHN_RP_ID=localhost
   export BIOVOTE_WEBAUTHN_ALLOWED_ORIGINS=http://localhost:8080,https://localhost:8080
   export BIOVOTE_SEED_DEMO_DATA=true
   ```
3. Run using Maven Wrapper:
   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```
4. Access the application at **`http://localhost:8080`**.

> **Bootstrap Account Note:** When `BIOVOTE_SEED_DEMO_DATA=true` and no `SUPER_ADMIN` exists in the database, `DataSeeder` creates the initial `Platform Super Administrator` account (`superadmin@biovote.edu` using its default bootstrap password in `DataSeeder.java`) with zero sample organizations or test voters. Change the Super Admin password immediately if exposing the instance beyond local development.

### Key Environment Variables (`.env.example` / `application.yml`)

| Variable | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `local` (`.env.example`) | Enables `application-local.yml` (disables Thymeleaf template cache) |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | `localhost`, `5432`, `biovote` | PostgreSQL host, port, and schema |
| `DB_USERNAME`, `DB_PASSWORD` | `biovote`, *(local dev default)* | Database credentials (`SPRING_DATASOURCE_*` also supported) |
| `BIOVOTE_BIOMETRIC_PROVIDER` | `WEBAUTHN_PASSKEY` | Active provider: `WEBAUTHN_PASSKEY` or `USB_FINGERPRINT` |
| `BIOVOTE_WEBAUTHN_RP_ID` | `localhost` | WebAuthn Relying Party domain ID (must match browser domain) |
| `BIOVOTE_WEBAUTHN_ALLOWED_ORIGINS` | `http://localhost:8080,https://localhost:8080` | Comma-separated allowed WebAuthn origins |
| `BIOVOTE_WEBAUTHN_CHALLENGE_TTL_SECONDS` | `120` | Lifetime of single-use WebAuthn challenges (minimum 30s) |
| `BIOVOTE_AUTH_TOKEN_TTL_SECONDS` | `300` | Lifetime of booth voting authorization tokens |
| `BIOVOTE_COOKIE_SECURE` | `false` | Set `true` behind HTTPS in production |
| `BIOVOTE_UPLOAD_DIR` | `./data/org-documents` | Non-public directory for organization onboarding documents |

### Common Troubleshooting
- **WebAuthn fails on LAN IP / custom domain:** Browsers require a secure context (`https://`) for WebAuthn outside `localhost`. Use `http://localhost:8080` locally or terminate TLS and update `BIOVOTE_WEBAUTHN_RP_ID` + `BIOVOTE_WEBAUTHN_ALLOWED_ORIGINS`.
- **Flyway validation failure:** `ddl-auto: validate` requires clean migrations `V1`–`V6`; never edit already-applied migration files against an existing database.
- **Port 8080 conflict:** Set `SERVER_PORT=8081` and include `http://localhost:8081` in `BIOVOTE_WEBAUTHN_ALLOWED_ORIGINS`.

---

## 25. Deployment Architecture

The repository includes a multi-stage [`Dockerfile`](Dockerfile) (Eclipse Temurin 25 JDK builder → non-root `biovote` Temurin 25 JRE runtime) and [`docker-compose.yml`](docker-compose.yml) for containerized single-host orchestration. No cloud provider configuration (e.g., Kubernetes, AWS, or Railway config) is present in the repository; the diagram below illustrates the **recommended general production topology** required for WebAuthn and stateful sessions:

```mermaid
flowchart LR
    Users["Users & Authenticators"] -->|"HTTPS (TLS 1.2/1.3)"| Proxy["Reverse Proxy / TLS Terminator"]
    Proxy -->|"HTTP :8080 (X-Forwarded-For)"| App["BioVote Container (Temurin 25 JRE, non-root)"]
    App -->|"JDBC SSL"| PG[("Managed PostgreSQL 16+ (Flyway V1-V6)")]
    App --> Vol["Persistent Private Volume (BIOVOTE_UPLOAD_DIR)"]
```

**Production Deployment Checklist:**
- Terminate **HTTPS** at the reverse proxy and set `BIOVOTE_COOKIE_SECURE=true`.
- Match `BIOVOTE_WEBAUTHN_RP_ID` to your exact root/app domain and list exact `https://` origins in `BIOVOTE_WEBAUTHN_ALLOWED_ORIGINS`.
- Inject database credentials via secret management (`SPRING_DATASOURCE_*`), set `BIOVOTE_SEED_DEMO_DATA=false` after initial Super Admin creation, and persist `BIOVOTE_UPLOAD_DIR` on backed-up non-public storage.

---

## 26. Testing

BioVote includes **8 test suites (17 `@Test` methods)** plus `AbstractPostgresIntegrationTest` and `WebAuthnTestHelper` (real ECDSA P-256 / `ES256` CBOR attestation and assertion generator).

| Test Class | Type | `@Test` Count | Verified Scenarios |
|---|---|---|---|
| `AuthAndVoterLifecycleIntegrationTest` | PostgreSQL Integration | 2 | Voter registration, duplicate rejections, role routing, approval, real ECDSA P-256 WebAuthn registration/multi-passkey/replay/revocation, USB unavailability |
| `ElectionAndVotingEngineIntegrationTest` | PostgreSQL Integration | 4 | Full election lifecycle, booth-only enforcement, WebAuthn negative checks (`UV=false`, bad sig, wrong origin, expired/revoked cred), 6-thread concurrency locking, station officer uniqueness, manual 10-voter distribution, `ballots` schema unlinkability, tie results |
| `MultiTenantIsolationIntegrationTest` | PostgreSQL Integration | 1 | Cross-organization tenant boundaries across elections, voters, and `PRIVATE` vs `PUBLIC` results |
| `OrganizationOnboardingIntegrationTest` | PostgreSQL Integration | 3 | File signature validation, full manual review lifecycle (`PENDING`→`NEEDS_MORE_INFORMATION`→`UNDER_REVIEW`→5-point `APPROVED`/`REJECTED`), Super Admin CSRF/404/409 handling |
| `WebUiSmokeIntegrationTest` | PostgreSQL Integration | 1 | Clean `DataSeeder` bootstrap (`1` Super Admin, `0` sample orgs) & Thymeleaf rendering smoke tests |
| `BiometricProviderUnitTest` | Unit (JUnit 5) | 2 | `WebAuthnPasskeyProvider` ceremony enforcement & `UsbFingerprintProvider` no-fallback guarantee |
| `UtilityUnitTest` | Unit (JUnit 5) | 2 | `TokenHashUtil` (SHA-256 hex, `BV-` receipt format) & `CsvExportUtil` formula injection escaping |
| `ResultsServiceUnitTest` | Unit (Mockito) | 2 | Zero-vote safe tallying & tie detection logic |

### Running Tests

With Docker available (Testcontainers launches `postgres:16-alpine`):
```bash
./mvnw test
```

With an external local PostgreSQL test database:
```bash
./mvnw test -Dtest.db.url=jdbc:postgresql://localhost:5432/biovote_test \
            -Dtest.db.user=biovote \
            -Dtest.db.password=<test_password>
```

### Manual Verification Checklist
1. Register an organization (`/register-organization`) with a valid PDF letter → verify `PENDING` status in `/org-applications/my`.
2. Sign in as `SUPER_ADMIN` → inspect `/super-admin`, verify incomplete checklist is rejected (`400`), complete all 5 items + verification method, approve → verify `ELECTION_ADMIN` access activates.
3. As `ELECTION_ADMIN`, verify voter registrations, create an election + ≥2 candidates + polling stations with unique officers, distribute voters, and click **Open Election**.
4. Sign in as a `VERIFIED` `VOTER` on `/voter`, enroll a Touch ID / device passkey, and confirm direct self-voting is absent.
5. Sign in as the assigned `POLLING_OFFICER` on `/booth`, look up the voter, authenticate via passkey (`UV=required`), step back while the voter casts the ballot, verify receipt `BV-...`, and confirm a second voting attempt is blocked.

---

## 27. Screenshots

No rendered UI screenshots are currently committed in the repository (`src/main/resources/static/images/` contains logo and icon assets only). Add captured screenshots under `docs/screenshots/` and replace the placeholders below:

| View | Role / Route | Status |
|---|---|---|
| Public Landing Page & Hero | Public (`/`) | *Placeholder — add `docs/screenshots/landing.png`* |
| Sign In & Onboarding Hub | Public (`/login`) | *Placeholder — add `docs/screenshots/login.png`* |
| Super Admin & Org Applications Queue | `SUPER_ADMIN` (`/super-admin`) | *Placeholder — add `docs/screenshots/super-admin.png`* |
| Manual 5-Point Application Review | `SUPER_ADMIN` (`/super-admin/applications/{id}`) | *Placeholder — add `docs/screenshots/org-review.png`* |
| Organization Admin Console & Charts | `ELECTION_ADMIN` (`/admin`) | *Placeholder — add `docs/screenshots/admin-dashboard.png`* |
| Election, Station & Voter Allocation | `ELECTION_ADMIN` (`/admin/elections/{id}`) | *Placeholder — add `docs/screenshots/station-allocation.png`* |
| Voter Portal & Passkey Enrollment | `VOTER` (`/voter`) | *Placeholder — add `docs/screenshots/voter-passkeys.png`* |
| Polling Officer Console & Secret Ballot | `POLLING_OFFICER` (`/booth`) | *Placeholder — add `docs/screenshots/booth-voting.png`* |
| Published Results & Tallies | Scoped (`/results/{id}`) | *Placeholder — add `docs/screenshots/results.png`* |

---

## 28. Limitations and Future Scope

### Verified Current Limitations
- **Physical Biometric Scanners:** `UsbFingerprintProvider` is currently a placeholder adapter; BioVote relies on FIDO2/WebAuthn platform and cross-device authenticators rather than USB scanner SDKs or centralized template matching.
- **Temporal Correlation Window:** While `ballots` stores zero voter or authorization foreign keys, immediate synchronous insertion during low booth traffic means correlating `ballots.submitted_at` with `voting_authorizations.consumed_at` could theoretically narrow candidates in small booths.
- **In-Memory Rate Limiter:** `RateLimitFilter` stores sliding-window counters in JVM memory (`ConcurrentHashMap`), so multi-instance horizontal scaling would require a shared store (e.g., Redis).
- **Local Document Storage:** Onboarding documents are stored on local disk (`BIOVOTE_UPLOAD_DIR`), requiring shared volume or object storage for clustered deployments.

### Future Enhancements
- **Dedicated Fingerprint Hardware Integration:** Implement a signed local bridge/SDK inside `UsbFingerprintProvider` for compatible USB scanners where institutional hardware booths are preferred.
- **Cryptographic Ballot Batching / Delayed Flush:** Shuffle or batch ballot writes asynchronously after station closure to mitigate timing correlation.
- **Distributed Rate Limiting & Cloud Object Storage:** Move rate-limit buckets and uploaded documents to Redis / S3-compatible storage for multi-node high availability.
- **Multi-Factor Admin Security & Independent Audit:** Add mandatory WebAuthn MFA for `SUPER_ADMIN` / `ELECTION_ADMIN` accounts and conduct external penetration testing prior to institutional production rollouts.

---

## 29. Conclusion

BioVote demonstrates a cohesive, security-conscious architecture for internal institutional elections: gating organizational trust through manual verification, scoping data strictly by tenant, leveraging local hardware-backed WebAuthn passkeys instead of storing raw biometric templates, enforcing polling-station accountability at both database and service layers, and separating voter identity from recorded ballots.

---

## 30. Contribution and Project Information

- **Repository Status:** Active prototype (`0.1.0-SNAPSHOT` in `pom.xml`).
- **License:** No `LICENSE` file is currently present in the repository root. Please check with the repository owner before redistributing or deploying beyond academic/evaluation use.
- **Maintainer / Development Notes:** Built as a modular Spring Boot + PostgreSQL project; supplemental V1 architecture notes remain archived under [`docs/`](docs/) while this `README.md` reflects the complete current codebase through migration `V6`.
