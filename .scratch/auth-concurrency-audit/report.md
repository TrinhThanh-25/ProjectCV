# Auth concurrency and event reliability audit: report

Reference commit `aa4f66b`, branch `docs/idempotency-rules`. Test-only. Nothing committed. Where the prompt and `plan.md` differ, `plan.md` was followed.

## 22.1 Summary

| Metric | Count |
|---|---:|
| Scenario IDs reviewed (IDM 48, REG 23, LOG 22, PWD 25, LCK 26, REF 40, SES 32, RAT 20, CLN 25, EVT-P 18, EVT-C 22, EVT-O 16, EPR 16, TX 20) | 393 |
| New executable test methods | 42 in 9 new classes |
| New tests passing | 37 |
| New tests failing (valid, expose defects) | 5 |
| Existing coverage (rows mapped to an existing test, wholly or partly) | ~20 |
| `POLICY_CONFLICT_WITH_ADR` (not tested) | ~120 (listed in the matrix) |
| `POLICY_DECISION_REQUIRED` | 6 |
| `BLOCKED_BY_*` | ~75 (about 10 moved to `OUT_OF_SCOPE_SINGLE_INSTANCE`, below) |
| `OUT_OF_SCOPE_SINGLE_INSTANCE` | REF-30, IDM-22, CLN-08, EPR-05, RAT-12/13 (the deployment is one instance) |
| Tests not executed | 0 of the new ones. |
| Inconclusive | 0 |

One test method can cover several IDs. Failing tests are the deliverable.

## 22.3 Confirmed defects (reproduced, deterministic)

| # | Severity | Classification | Test | Expected | Actual | Production code |
|---|---|---|---|---|---|---|
| D1 | High | Reproduced credential/lockout race (LOG-09/14/20, LCK-09/20) | `LoginCredentialRaceIT.loginVerifiedBeforeTheLockoutDoesNotClearIt` | A login verified before the fifth failure must not clear the lock or open a Session | Lock is cleared (`locked_until` null) and a Session opens | `AccountService.signIn` (`lockIfActiveWithPasswordHash` does not check `locked_until`; `resetFailedLogins` clears the lock), `AuthService.login` (`ensureNotLocked` reads an old snapshot) |
| D2 | High | Reproduced (PWD-11/25) | `changeVerifiedBeforeTheLockoutIsRefused` | Change verified before a lockout is 423, password unchanged | 204, password changed under an active lock | `AccountService.changePassword` (`lockIfPasswordHashIs` ignores `locked_until`), `PasswordService.change` |
| D3 | Medium | Reproduced, approved requirement LCK-18 (LCK-19, PWD-10) | `staleWrongPasswordDoesNotCountAgainstTheNewCredential` | Wrong password checked against a hash that has changed: 401, count and lock as the change left them | Count becomes 1 on the new credential | `AuthService.login` -> `LoginAttemptService.recordFailure` (no hash condition) |
| D4 | Medium | Same, change-password path | `staleWrongCurrentPasswordDoesNotCountAgainstTheNewCredential` | as D3 | count 1 | `PasswordService.change` -> `recordFailure` |
| D5 | Medium | Reproduced in a 20 000-key stress run: 22 keys got more than the capacity (RAT-08/09) | `BucketLifecycleRaceTest.purgeRacingFirstConsumptionNeverDoublesTheQuota` | One grant for a capacity-1 key | Two grants: a purge removed the full bucket between the lookup and the consume, a second bucket was created | `Bucket4jRateLimiter.check` / `purge` |

LCK-18 is not yet in `security.md`: the fix commit adds it there.

Credential races that **passed** (already protected): login vs password change (LOG-10/22, PWD-08), two concurrent password changes (PWD-04/05/24: exactly one wins, loser 422), refresh vs password change, reuse detection under N concurrent requests.

## 22.4 Race analysis

**D1 (login vs lockout).** Start: 4 failures, no lock. A: correct password, verified against the hash, parked. B: wrong password, 5th failure, commits (`locked_until` set, count 0). A resumes: `signIn` locks the row only on status and hash, `resetFailedLogins` sets `locked_until = null`, a Session opens. Expected: 423 and the lock kept. Deterministic (a spy on `PasswordEncoder.matches` parks A after the real check), repeatable.

**D2 (change vs lockout).** Same with a password change parked after its check: the change commits under the lock and also resets the counter.

**D3/D4 (stale failure).** Start: 2 failures. A: wrong password parked after its check against hash H1. B: password change commits H2, count 0. A resumes: `recordFailure(userId)` increments the new credential's counter. Deterministic.

**D5.** Interleaving of the prompt (A holds bucket X, B purges it while full, C creates Y). Not deterministic (no seam between `computeIfAbsent` and `tryConsume`), so it is a bounded stress test. The failure proves the race. Rate: about 1 key in 1000 under 3 callers plus a purger.

## 22.5 Event reliability

- Duplicate logical events: none from concurrent same-email registrations (`RegisterConcurrencyIT`: one event, one recipients row). API-retry duplicates (EVT-P02/P03/P15) are `POLICY_CONFLICT_WITH_ADR`: a retried registration is a new request.
- Ghost events / lost events on rollback: a failure issuing the first refresh token leaves no User, Session, role, `event_publication` row or recipient (`AuthTransactionIT`).
- Payload: id, email, display name, no password (`RegisterConcurrencyIT`).
- Verified consumer behaviour already exists in `RecipientDirectoryModuleIT` (duplicate delivery, EVT-C01/02, `insertIfAbsent` and per-field updates, EVT-O03/09 stale display name accepted by design). Registry behaviour (`delete` completion, republish on restart) is configuration, confirmed in `application*.yml`.
- Not tested (see matrix): recovery after crash, listener failure and retry, multi-listener independence, schema evolution. They need either a test-only listener (infrastructure evidence only) or two contexts. Out-of-order updates (EVT-O01/02/04/06/07/16): `BLOCKED_BY_MISSING_FEATURE`, no versioned projection exists. Nothing here proves exactly-once processing.

## 22.2 Coverage matrix (by scenario group)

Legend: P pass, F fail, EX covered by an existing test, ADR `POLICY_CONFLICT_WITH_ADR` (the rule is `draft-credential-endpoints-never-replay`, Status Accepted, for `/api/v1/auth/...`; for password change and Session revocation it is `concurrency.md#idempotent-requests`, which says they take no key), SI `OUT_OF_SCOPE_SINGLE_INSTANCE` (the deployment is one instance: no two-context test is needed), MF `BLOCKED_BY_MISSING_FEATURE`, INF `BLOCKED_BY_TEST_INFRASTRUCTURE`, POL `POLICY_DECISION_REQUIRED`.

| IDs | Status | Test / reason |
|---|---|---|
| IDM-01, 02, 03, 04, 05, 06, 08, 09, 10, 11, 12, 13, 14, 15, 16, 17, 19, 23, 25, 33, 34, 35, 36, 40, 41, 42, 44, 47, 48 | ADR | For `/api/v1/auth/...` the ADR says never replay (a retried login opens another Session); password change and Session revocation take no key (`concurrency.md`). `AuthIdempotencyKeyContractIT` tests the contract instead (a key changes nothing). The same IDs are tested against the platform store itself by the other session: see 22.9 |
| IDM-07 | P | `AuthIdempotencyKeyContractIT.keyedLoginOpensAnotherSession`, `concurrentKeyedLoginsAreIndependent` |
| IDM-18, 43 | EX (platform store) | `IdempotencyIT.failedRequestLeavesNoKey` (a rolled-back request leaves no key, the retry runs again) |
| IDM-20, 45 | MF | a failure while storing the result needs a throw seam on the store, not written |
| IDM-22 | SI | out of scope (single instance) |
| IDM-21, 28, 29, 30, 31, 32 | ADR / MF | no key store on `/auth` (ADR); restart and recovery of a claimed row belong to the lease mode of the store, not built (`concurrency.md`: Planned) |
| IDM-24, 46 (and 26/27 for the store only) | EX (platform store) | `IdempotencyIT.expiredKeyRunsAgain`, `IdempotencyKeyCleanupIT.deletesOnlyExpiredKeys`; see 22.9 |
| IDM-37 | EX | auth tests (invalid bearer 401) |
| IDM-38, 39 | EX (platform store) / n.a. in identity | `IdempotencyIT.missingKeyIs400`, `malformedKeyIs400`; no identity endpoint lists a key |
| REG-01, 03, 09, 10, 11, 12, 21, 22, 23 | ADR | |
| REG-02 | ADR / P (concurrent same-key part) | `AuthIdempotencyKeyContractIT.keyedRegistrationIsNotReplayed` |
| REG-04 | EX/P | `RegisterAndLoginIT`, `AuthIdempotencyKeyContractIT.keyedRegistrationIsNotReplayed` |
| REG-05, 06, 07, 08, 18 | P | `RegisterConcurrencyIT.sameEmailCreatesOneAccount` |
| REG-14 | P | `RegisterConcurrencyIT.differentEmailsStayIndependent` |
| REG-15, 16, 17 | P | `AuthTransactionIT.registrationFailureLeavesNothing` (REG-15 shares the same transaction as 16) |
| REG-13 | INF | no seam between user insert and commit without changing production code |
| REG-19 | ADR | |
| REG-20 | EX | auth tests keep a Session across a registration; not asserted for a bearer caller: PARTIALLY_COVERED |
| LOG-01, 03, 04, 05, 06 (key part), 15, 16, 17 | ADR | LOG-06 itself: P via `keyedLoginOpensAnotherSession` |
| LOG-02 | P | `concurrentKeyedLoginsAreIndependent` |
| LOG-07 | P | same test, independent Sessions |
| LOG-08, LCK-08 | P | `SessionPairRaceIT.successRacingFailure` (count 0 or 1 after a correct and a wrong login), `LoginAttemptConcurrencyIT.mixedFailuresShareTheCounter` |
| LOG-09, 14, 20, LCK-09, LCK-20 | F | D1 |
| LOG-10, 22 | P | `LoginCredentialRaceIT.loginVerifiedBeforeAPasswordChangeOpensNoSession` |
| LOG-11 | P | same (new password not usable until commit, by construction of the parked order) |
| LOG-12, SES-13 | P | `SessionPairRaceIT.loginRacingRevokeOthers` (the new Session is live or revoked, and `revoked_at` agrees with a refresh) |
| LOG-13 | P | `LoginAttemptConcurrencyIT.expiryBoundary` |
| LOG-18, 19 | INF | browser coordination, no client seam |
| LOG-21 | MF | no failure seam after `resetFailedLogins` without production change: INF |
| PWD-01, 02, 06, 07, 14, 20, 21 | ADR | password change takes no key |
| PWD-03, 04, 05, 24 | P | `LoginCredentialRaceIT.twoChangesFromTheSamePasswordOnlyOneWins` |
| PWD-08 | P | `loginVerifiedBeforeAPasswordChangeOpensNoSession` |
| PWD-09 | P | `loginBeforeAPasswordChangeIsRevoked` (committed-before order); parked-login order is `loginVerifiedBeforeAPasswordChangeOpensNoSession` |
| PWD-10, LCK-19 | F | D3 |
| PWD-11, 25, LCK-15 | F | D2 (LCK-15 on its own: EX `ChangePasswordIT`/`LoginLockoutIT`) |
| PWD-12 | PARTIALLY | `mixedFailuresShareTheCounter` |
| PWD-13 | P | `LoginAttemptConcurrencyIT.concurrentWrongCurrentPasswordsAllCount` |
| PWD-15 | P | same (each request is a logical failure) |
| PWD-16 | P | `AuthTransactionIT.passwordChangeFailureKeepsTheOldPassword` |
| PWD-17, SES-15 | P | `SessionPairRaceIT.passwordChangeRacingLogoutOfTheSameSession` |
| PWD-19, SES-14 | P | `SessionPairRaceIT.passwordChangeRacingRevokeOthers` |
| PWD-18, SES-28 | POL/EX | access token stays valid until expiry (existing policy); no test changes it |
| PWD-22, REF-21 | P | `SessionRaceIT.refreshRacingAPasswordChangeEndsRevoked` (current device stays valid) |
| PWD-23, REF-20 | P | same (other device ends non-refreshable) |
| LCK-01, 02, 03, 04, 05 | EX | `LoginLockoutIT.concurrentFailuresCannotUndercount`, `...AboveTheLimitDoNotCarryOver`, `LoginAttemptServiceIT` |
| LCK-06, 26 | ADR | |
| LCK-07 | EX | each request counts (`LoginLockoutIT`) |
| LCK-10, 11 | P | `LoginAttemptConcurrencyIT.mixedFailuresShareTheCounter` |
| LCK-12, 13 | P | `attemptsDuringTheLockDoNotExtendIt` |
| LCK-14 | EX | `LoginLockoutIT.locksOnTheFifthFailure` |
| LCK-16, 17, 24 | P | `expiryBoundary` |
| LCK-18 | F | D3, D4 |
| LCK-21 | EX/P | `LoginLockoutIT` (error returned, count committed) |
| LCK-22 | P | `usersLockIndependently` |
| LCK-23 | PARTIALLY | `SessionRaceIT.independentSessionsDoNotInterfere` (lock itself does not touch Sessions) |
| LCK-25 | INF | needs a seam at the clock boundary inside one request |
| REF-01, 06, 07, 08, 09, 10, 11, 12, 27, 28, 32, 33, 37, 38, 39 | ADR | no replay |
| REF-02 | ADR | contract: same token retried is Reuse (`keyedRefreshRetryIsReuse` P) |
| REF-03, 04, 05, 13, 31, TX-13 | P | `SessionRaceIT.oneTokenManyRequestsRotatesOnceAndRevokes`, `AuthIdempotencyKeyContractIT.keyedRefreshRetryIsReuse` |
| REF-14 | P | `independentSessionsDoNotInterfere` |
| REF-15 | P | `oldTokenRacingTheLatestRevokesTheSession` |
| REF-16, 17, 18, SES-10 | P | `refreshRacingRevocationNeverRestoresTheSession` |
| REF-19 | P | `SessionPairRaceIT.refreshRacingRevokeOthers` |
| REF-22 | EX | `RefreshIT` expiry boundary |
| REF-23, 24 (cleanup part) | P | `SessionCleanupConcurrencyIT.cleanupRacingRefreshOfAnExpiredSession` |
| REF-24, 25, TX-09, TX-10 | P | `AuthTransactionIT.refreshFailureDoesNotConsumeTheToken` |
| REF-26 | EX | `RefreshIT` |
| REF-29 | EX | `AuthRateLimitIT` |
| REF-30 | SI | two instances: out of scope (single instance) |
| REF-34, 35, 36 | INF | browser ordering |
| REF-40 | MF | |
| SES-01, 02 | EX/ADR | logout takes no key; idempotent state in `SessionsIT` |
| SES-03, 06 | P | `sameSessionRevokedConcurrentlyTransitionsOnce` |
| SES-04, 07, 08, 23, 24, 25, 26, 31 | ADR | revocation takes no key |
| SES-05 | EX | `SessionsIT` |
| SES-09 | EX | `SessionsIT` |
| SES-12, 18, 30 | P | `SessionRaceIT.bulkRevocationsRacingEndConsistent` |
| SES-11 | P | `SessionPairRaceIT.revokeOneRacingRevokeOthers` |
| SES-16, 17 | P | `SessionPairRaceIT.revocationRacingCleanupOfAnExpiredSession` (logout and revoke-one vs cleanup) |
| SES-19, 20, 21 | P | `SessionPairRaceIT.listingRacingLoginAndRevocation` (only committed Sessions of the caller, one current) |
| SES-29, 32 | not raced | revocation vs expiry at the exact instant needs a seam at the clock; a failing bulk revocation needs a throw seam on `SessionRepository.revokeAllExcept` (possible, not written) |
| SES-22 | P | `anotherUsersSessionIsUntouched` |
| SES-27 | EX | `SessionsIT`/`RefreshIT` |
| RAT-01, 02, 14 | P | `BucketLifecycleRaceTest.concurrentCallersGetExactlyTheCapacity` |
| RAT-08, 09 | F (stress) | D5 |
| RAT-03, 04, 05, 07, 10, 15, 16, 17, 19, 20 | EX / PARTIALLY | `AuthRateLimitIT`, `AuthRateLimitTest`, `Bucket4jRateLimiterTest`; not raced |
| RAT-06, 18 | ADR | |
| RAT-11 | EX | `Bucket4jRateLimiterTest.purgeKeepsTheMapSmall` |
| RAT-12, 13 | SI | single instance, in memory (`security.md`, ADR-0010): not a defect |
| CLN-01, 02, 03, 11, 18, 19, 20, 22, 23 | P | `SessionCleanupConcurrencyIT.workersNeverDeleteTheSameRowTwice` |
| CLN-04, 12, 13 (no deadlock seen), 24, 25 | P | `cleanupRacingRefreshOfAnExpiredSession` (expired Session case; extension boundary: INF) |
| CLN-05, 06, 07 | P | `SessionPairRaceIT.revocationRacingCleanupOfAnExpiredSession`, `recentRevocationsSurviveCleanup` |
| CLN-08 | SI | ShedLock across instances: out of scope (single instance); the database protection (SKIP LOCKED) is `SessionCleanupConcurrencyIT` |
| CLN-09, 10, 14, 15, 16, 17, 21 | EX / INF | boundaries and retention: `SessionCleanupIT`, `VerificationResetCleanupIT` (SKIP LOCKED on held rows); a crash between batches needs a production seam |
| EVT-P01, P05, P13, P14, P16 | P | `RegisterConcurrencyIT` |
| EVT-P04 | P | `sameEmailCreatesOneAccount` |
| EVT-P02, P03, P15 | ADR | |
| EVT-P06, P10, P12 | P | `AuthTransactionIT.registrationFailureLeavesNothing` (rollback leaves no publication) |
| EPR-05 | SI | two instances recovering one publication: out of scope (single instance) |
| EVT-P07, P08, P09, P11, P17, P18, EPR-01..04, 06..16, EVT-C04..C19 | partly EX / INF | see 22.9 for what the other session's `RecipientDirectoryFailureIT` and `NotificationRedeliveryIT` cover (failing listener, retry, other listener unaffected); crash windows and schema evolution still need a production seam |
| EVT-C01, C02, C20 | EX / P | `RecipientDirectoryModuleIT`; C20 also `differentEmailsStayIndependent` |
| EVT-C21 | EX | `RecipientDirectoryModuleIT` |
| EVT-C22, EVT-O01..O16 | MF | no versioned projection; display-name last-write accepted by design |
| TX-01, 02, 06, 07 | P | `AuthTransactionIT` |
| TX-03, 04, 05, 16, 19 | MF / INF | |
| TX-08 | P | `passwordChangeFailureKeepsTheOldPassword` |
| TX-11 | INF | |
| TX-12 | P | `staleWrongPasswordDoesNotCountAgainstTheNewCredential` and `LoginLockoutIT` (failure count committed with the 401) |
| TX-14, 15 | INF | |
| TX-17, 18, 20 | INF | |

Rows left as "not raced", MF or INF are gaps of this pass, not passes. `SI` rows are not gaps: the deployment is one instance.

## 22.6 Changed test files (all new)

| File | Purpose | IDs |
|---|---|---|
| `testsupport/PasswordCheckGate.java` | Spy helper that only waits after `PasswordEncoder.matches`, to hold a request between check and write. Needed for deterministic TOCTOU tests without touching production code | all parked tests |
| `identity/.../LoginCredentialRaceIT` (7) | Credential and lockout TOCTOU | LOG-09/10/14/20/22, PWD-04/05/08/09/11/24/25, LCK-09/18/19/20 |
| `identity/.../SessionRaceIT` (7) | Refresh, reuse, revocation races | REF-03/05/14/15/16/17/18/20/21/31, SES-03/06/10/12/18/22/30 |
| `identity/.../LoginAttemptConcurrencyIT` (5) | Shared counter, lock duration, boundary on `TestClock` | LCK-10/11/12/13/16/17/22/24, PWD-13/15 |
| `identity/.../RegisterConcurrencyIT` (3) | Registration races and event | REG-05..08/14/18, EVT-P01/04/05/13/14/16 |
| `identity/.../AuthIdempotencyKeyContractIT` (4) | ADR contract of keys on auth endpoints | IDM-07, REF-02/05 |
| `identity/.../AuthTransactionIT` (3) | Failure injection with throw-only spies on repositories | REG-15/16, PWD-16, REF-24/25, TX-01/02/06/07/08/09/10 |
| `identity/.../SessionCleanupConcurrencyIT` (2) | Four workers, 1 200 rows, SKIP LOCKED, cascade | CLN-01/02/11/12/18-20/22/23/25 |
| `identity/.../SessionPairRaceIT` (9) | Operation pairs on shared Session rows: change vs logout, change vs revoke-all, refresh vs revoke-all, revoke-one vs revoke-all, login vs revoke-all, success vs failure, listing vs login/revoke, logout/revoke vs cleanup, recent revocations vs cleanup | PWD-17/19, REF-19, SES-11/13/14/15/16/17/19/20/21, LOG-08/12, LCK-08, CLN-05/06/07 |
| `platform/.../BucketLifecycleRaceTest` (2) | Real `Bucket4jRateLimiter`: capacity under contention, purge stress | RAT-01/02/08/09/14 |

`SessionPairRaceIT` has no seam at all: it races real requests (`RaceSupport`) and asserts final-state invariants that hold in every serialization order, so it needs no spy. None of its 9 tests fails; they show no defect, which is a result for those pairs and not proof for other interleavings (8 rounds each, repeated runs stable).

No test-only Spring configuration. Spies: `PasswordEncoder`, `RefreshTokenRepository`, `SessionRepository`, each only waiting or throwing.

## 22.7 Execution

- JDK: `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64`. Docker and Testcontainers PostgreSQL available.
- `./mvnw -Dit.test=LoginCredentialRaceIT,SessionRaceIT,LoginAttemptConcurrencyIT verify` : 20 run, 4 failed (D1-D4), 16 passed.
- `./mvnw -Dtest=BucketLifecycleRaceTest verify`: 2 run, 1 failed (D5).
- `-Dit.test=SessionCleanupConcurrencyIT,RegisterConcurrencyIT,AuthIdempotencyKeyContractIT`: 9 run, 0 failed. `AuthTransactionIT`: 3 run, 0 failed.
- `SessionPairRaceIT`: 9 run, 0 failed, three runs in a row (first run had 2 wrong assertions of mine: a list size bound of 2..3 instead of 1..3, and "the expired Session is always deleted" when a revoked Session is kept 30 days by design; corrected, no invariant weakened).
- Full `./mvnw -Dmaven.test.failure.ignore=true verify` (CLI flag only, no config change), after the other session's tests were in the tree. Unit tests: 284 run, 1 failed (D5). Integration tests: 717 run, 35 failures, 35 errors.
  - Failures from my tests: D1-D4 (`LoginCredentialRaceIT`), D5. `SessionPairRaceIT` passes.
  - Failures from the other session's tests (their own report owns them): 6 more stale-failure tests in `LoginCredentialRaceIT` (the same defect as D3/D4, against a Password reset), 4 in `VerificationCodeRaceIT`, 1 in `PasswordResetVerificationRaceIT`, 1 in `PasswordResetRaceIT`, 15 in `VerificationResetIdempotencyIT` (no key store on those endpoints yet), 7 in `StaleEmailSuppressionIT`.
  - 35 errors are `CannotGetJdbcConnection` (and one context load failure of `SlotRateLimitIT`) in unrelated classes (`ConfirmFailuresIT`, `MediaApiIT`, `ConfirmImageIT`, `RepeatConfirmIT`, `VerificationEmailServiceIT`, `PasswordResetEmailServiceIT`, `DatabaseCleanupIT`, `TestClockIT`). They did not reproduce: those classes pass when rerun (27 and 6 tests, 0 failed). I do not know the cause. The database connection pool or container gave out late in a long run; some test leaking connections is a possibility I did not check. Treat as an open risk of the full run, not as a result.
  - No baseline run before the tests were added, so I cannot say every other failure is new.
- Reports: `target/surefire-reports`, `target/failsafe-reports`.
- Coverage-rule warnings in partial runs are because only some classes ran.
- First run of `LoginCredentialRaceIT` had two wrong-status assertions of mine (400 instead of 422); corrected, no invariant changed.

## 22.8 Production code verification

```
Production code modified: NO (by me: `git status` shows other `src/main` changes, the idempotency store from the other session, which I did not make)
Business logic modified: NO
Database migrations modified: NO
Production configuration modified: NO
Failing tests disabled: NO
Git commits created: NO
Git pushes performed: NO
```
Pre-existing change: untracked `.scratch/auth-concurrency-audit/` (plan, this report). All other changes are the new files above under `src/test/`.

## 22.9 Tests written by the other session (verification-reset audit, same working tree)

These are untracked files that I did not write and did not run as part of this audit's own counts. I read their class comments and `@DisplayName`s only. They overlap these IDs as follows (what each shows today is in their own report).

| Their class | Overlaps | How |
|---|---|---|
| `platform/internal/idempotency/IdempotencyIT`, `IdempotencyRaceIT`, `IdempotencyKeyCleanupIT` | IDM-02/03/04/05/08/12/13/18/23/24/38/39/43/46 (for the store, not for `/auth`) | replay of status and body, ten parallel requests with one key do the work once, `IDEMPOTENCY_KEY_REUSED` for another body or path (not `..._PAYLOAD_MISMATCH`), key per User, not Session-bound, 24 h expiry, rollback leaves no key, missing or malformed key 400 |
| `identity/.../VerificationResetIdempotencyIT` (30) | IDM rows for verify, resend and Password reset | target contract of keys on those four endpoints; per its own comment the retry tests fail today (`MISSING_TARGET_BEHAVIOUR`) |
| `identity/.../LoginCredentialRaceIT` (extended with XFC-01..06, 08, 11, 13) | cross pairs: Password reset vs login/lockout/failed attempt | same file as my D1-D4 tests |
| `PasswordResetRaceIT`, `PasswordResetSessionRaceIT`, `PasswordResetVerificationRaceIT`, `VerificationCodeRaceIT` | Reset vs login, refresh, Sessions, verification | parked with `MethodGate` and `HeldRowLock` |
| `VerificationResetTransactionIT` (18) | TX-01/02/08/09 and rollback rows for the Verification and Reset flows | throw-only spies |
| `VerificationResetRateLimitRaceIT` (7) | RAT-01/14/15/16 for the Verification and Reset limits | real Bucket4j, single instance |
| `identity/.../VerificationResetCleanupIT` (7) | CLN-11/14/15/23 for Verification codes and Reset tokens | `SKIP LOCKED` on held rows |
| `notification/.../RecipientDirectoryFailureIT` (3) | EVT-C01/02/03/05/07/15/16/20, EPR-02/03/13/14/15 for the Recipient listener | concurrent delivery, a failing listener leaves no entry and one pending publication, retry fills it, the email listener still runs |
| `notification/.../NotificationRedeliveryIT` (5) | EVT-C01/02/03/13/14/20, EPR-14 for the email listeners | redelivery sends the same code and mutates nothing; template failure leaves the other listeners finishing |
| `notification/.../StaleEmailSuppressionIT` (7) | EVT-C12, EVT-O03/09 for the email listeners | a late event must not mail a dead secret (fails today per its comment) |
| `testsupport/MethodGate`, `HeldRowLock`, `VerifyResetDb`, `VerifyResetSupport` | seams | reusable for the rows still marked INF |

I did not remap every EVT/EPR row to these tests one by one: where a row above says "partly", the exact status needs their results. The full run in 22.7 includes them.

## Policy decisions still open

PWD-18/SES-28 access-token lifetime after revocation (kept as current policy), replay TTLs and missing-key behaviour (only matter if keys are ever added to auth endpoints), LCK-18 text in `security.md`, event consumer retry bound (EVT-C10), cleanup retention edges.
