# BioVote Test Plan & Verification Matrix

## 1. Test Categories
- **Unit Tests (`*UnitTest`):** Fast JUnit 5 & Mockito tests covering `SimulatedBiometricProvider`, `UsbFingerprintProvider` no-fallback enforcement, `TokenHashUtil`, `CsvExportUtil`, and `ResultsService` edge cases (zero-vote elections and ties).
- **PostgreSQL Integration Tests (`*IntegrationTest`):** Full Spring Boot + Flyway + PostgreSQL + MockMvc + Spring Security tests exercising real transactions, `PESSIMISTIC_WRITE` row locks, and database uniqueness constraints.

## 2. Coverage Matrix (30 Required Scenarios)
1. Successful voter registration (`PENDING`) — `AuthAndVoterLifecycleIntegrationTest`
2. Duplicate email & duplicate member ID rejection — `AuthAndVoterLifecycleIntegrationTest`
3. Successful login — `AuthAndVoterLifecycleIntegrationTest`
4. Role-based access restrictions (`VOTER`, `POLLING_OFFICER`, `ELECTION_ADMIN`) — `AuthAndVoterLifecycleIntegrationTest`
5. Admin voter approval — `AuthAndVoterLifecycleIntegrationTest`
6. Rejected voter cannot vote — `ElectionAndVotingEngineIntegrationTest`
7. Suspended voter cannot vote — `ElectionAndVotingEngineIntegrationTest`
8. Unverified (`PENDING`) voter cannot vote or enroll — both integration suites
9. Simulated biometric enrollment — `AuthAndVoterLifecycleIntegrationTest`
10. Duplicate biometric enrollment prevention — `AuthAndVoterLifecycleIntegrationTest`
11. Successful simulated biometric verification — `BiometricProviderUnitTest` & `AuthAndVoterLifecycleIntegrationTest`
12. Failed simulated biometric verification & USB no-fallback — `BiometricProviderUnitTest` & `AuthAndVoterLifecycleIntegrationTest`
13. Election creation — `ElectionAndVotingEngineIntegrationTest`
14. Election lifecycle validation (candidates, eligibility, start time, immutability, no reopen) — `ElectionAndVotingEngineIntegrationTest`
15. Candidate creation & immutability — `ElectionAndVotingEngineIntegrationTest`
16. Eligibility assignment — `ElectionAndVotingEngineIntegrationTest`
17. Duplicate eligibility prevention (`UNIQUE(election_id, voter_id)`) — `ElectionAndVotingEngineIntegrationTest`
18. Ineligible voter cannot vote — `ElectionAndVotingEngineIntegrationTest`
19. Closed election cannot accept votes — `ElectionAndVotingEngineIntegrationTest`
20. Successful voting authorization — `ElectionAndVotingEngineIntegrationTest`
21. Expired authorization rejection (`410 GONE`) — `ElectionAndVotingEngineIntegrationTest`
22. Consumed authorization rejection (`409 CONFLICT`) — `ElectionAndVotingEngineIntegrationTest`
23. Successful anonymous ballot submission — `ElectionAndVotingEngineIntegrationTest`
24. Duplicate vote rejection — `ElectionAndVotingEngineIntegrationTest`
25. Concurrent duplicate authorization & concurrent duplicate ballot protection — `ElectionAndVotingEngineIntegrationTest`
26. Ballot & authorization schema verification (no `voter_id` / `user_id`) — `ElectionAndVotingEngineIntegrationTest`
27. Administrators & receipts cannot retrieve individual ballot choices — `ElectionAndVotingEngineIntegrationTest`
28. Results gated until closure & publication — `ElectionAndVotingEngineIntegrationTest`
29. Correct result calculation (zero votes, percentages, ties) — `ResultsServiceUnitTest` & `ElectionAndVotingEngineIntegrationTest`
30. Audit log generation without secret leakage — both integration suites
