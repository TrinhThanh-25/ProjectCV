# Email verification, Password reset and Notification test audit: agreed plan

Status: ready-for-agent

Settled in a grilling session on 2026-12-16. The task brief is the user's long audit prompt "Comprehensive Testing Audit — Email Verification, Password Reset, and Notification" (sections 1–17: EVR, EVS, PRR, PRS, XFC, NTF, RCP, VTX, VCL, VRT). Pass that prompt to the implementing session together with this file. Where they differ, this file wins.

## Hard limits

- Test-only. Write only under `src/test/`, plus the report `.scratch/auth-concurrency-audit/verification-reset-report.md`. No production code, migration, config, OpenAPI, spec, ADR, standard or `CONTEXT.md` changes.
- No commits, no branch switch, no push. No error-log entries: the user logs each defect when fixing it.
- Failing tests are the deliverable. Never weaken, skip or delete one to get green. `./mvnw verify` ends red on purpose.
- Leave the uncommitted files from the previous audit (`.scratch/auth-concurrency-audit/plan.md`, `report.md`, and the 9 untracked test files) as they are, except the extension of `LoginCredentialRaceIT` below.

## Decisions

1. **Baseline.** HEAD `aa4f66b` on `docs/idempotency-rules` is the tree under test, not the prompt's `f1e68f3` / `3136a9d`. Google sign-in, profile, avatar: out of scope, list relevant interactions in the report as future inventory. Suspension and email change: test only the interactions inside `PasswordResetTokenService.complete` (the suspended refusal rolling back the token consumption, and `emailChangeCodes.discard` lock order against an email-change proof), and only if `PasswordResetSuspendedIT` / the `EmailChange*RaceIT` classes do not already cover them.

2. **Idempotency, target policy (supersedes parts of accepted docs).**
   - Replaying endpoints: `POST /api/v1/me/email-verification/code` (resend), `POST /api/v1/me/email-verification` (verify), `POST /api/v1/auth/password-reset/request`, `POST /api/v1/auth/password-reset`. Their responses hold no secret, so they may replay. This amends `docs/adr/draft-credential-endpoints-never-replay.md` (which lists every `/api/v1/auth/...` endpoint) and the "state actions take no key" line of `concurrency.md`. The report must say the fix commit amends both, and that the stored request hash must be keyed (HMAC) because verify and reset-submit bodies hold secrets.
   - Registration, login, refresh, Google sign-in still never replay (their responses hold tokens). XFC-09/10/21/41/42 and any replay row depending on them: `POLICY_CONFLICT_WITH_ADR`, quote the rule, no test.
   - Same key + same payload: replay the original response, success **or completed business error**, with the original HTTP status and body. This supersedes the 2xx-only rule in `concurrency.md`.
   - A failed OTP verification increments attempts once per logical operation. Replaying a business error repeats no mutation and publishes no event.
   - Same key + different payload: 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`. (The ADR text says `IDEMPOTENCY_KEY_REUSED`; use the prompt's code and flag the discrepancy in the report.) Assert it on resend and verify (authenticated, scope is the User).
   - Not cached as completed outcomes: 401, 403, 429, transient infrastructure failures, rolled-back operations. A same-key retry after one of them executes for real.
   - Unsupported behaviour: classification `MISSING_TARGET_BEHAVIOUR` (add it to the prompt's list). These tests are expected to fail today because the header is ignored.
   - Anonymous scope: PRR-04/05 and PRS-04/05 are `POLICY_DECISION_REQUIRED`. Assert only the settled part: a different email/token never changes another User's token or password.
   - Still `POLICY_DECISION_REQUIRED`: TTL, mandatory vs optional header, replay against an exhausted rate quota, replay after the credential expired or was replaced (assert only that no mutation happens and no expiry is extended).

3. **Events.**
   - Settled invariants (must pass or expose a defect): redelivery never mutates code, token, password or verified state; an old event cannot make an old credential usable (it is checked against the stored hash); concurrent events for different Users never mix recipients or secrets; the "expires in N minutes" text is never negative or presented as valid.
   - Suppression is a required behaviour, tests expected to fail today:
     - An event past its own `expiresAt` sends no mail (NTF-24/25/32). Publish the event directly, as `VerificationEmailServiceIT` does, with `TestClock` past expiry.
     - A superseded or already-verified event does not send its secret (NTF-26/27/29/30/31): black-box end to end. Issue code 1, issue code 2 (or verify, or reset), deliver event 1 late, assert no mail with code 1. Hold event 1 back with a test-only gate in front of `MailSender` (pause only). Do not invent the suppression mechanism; the fix is the maintainer's design.
   - Don't repeat generic registry tests (EVT-P/C/O, EPR) or `VerificationAndResetLoggingIT`, `RecipientDirectoryModuleIT.duplicateDeliveryLeavesOneEntry` and the other `RecipientDirectoryModuleIT` cases.

4. **Seams.** `@MockitoSpyBean` on collaborators only: `PasswordEncoder`, repositories (`UserRepository`, `EmailVerificationCodeRepository`, `PasswordResetTokenRepository`, ...), `Clock`, `SessionService`, `ApplicationEventPublisher`, `MailSender`. A spy may only pause (latch around `callRealMethod()`) or throw before/after it. Never stub a result, never spy the service under test. Reuse `testsupport/RaceSupport`, `PasswordCheckGate`, `TestClock`, `RecordingMailSender`, `CapturedMail`, `AuthSupport`, `IdentityDb`. Real Postgres via Testcontainers. VTX-07 (failure during commit): `BLOCKED_BY_TEST_INFRASTRUCTURE`. VTX-10/18 (idempotency store failure): `MISSING_TARGET_BEHAVIOUR`. VTX-19 reuses the failing-sender pattern of `VerificationEmailServiceIT.failedSendIsRetried`.

5. **Shape.** One test method per distinct invariant, scenario IDs mapped to it. Extend `LoginCredentialRaceIT` with the Password reset cases (LCK-18 approved in the previous audit: a wrong password checked against a hash that a reset has since replaced returns 401 and leaves count and `locked_until` as the reset wrote them; XFC-01/02/05/08/13 and siblings). New classes for: verification resend/verify races, reset request/submit races, reset vs verification, reset vs refresh/sessions, idempotency contract for the four endpoints, notification suppression and redelivery, VTX failure injection, VCL cleanup, VRT rate limits. `*IT` suffix for anything with Spring/Postgres.

6. **Report.** `.scratch/auth-concurrency-audit/verification-reset-report.md` with every section A–I of the prompt (full matrix over every scenario ID, test changes, execution log per command, reproduced defects with interleavings, missing target behaviour separated from defects, blocked/policy rows, duplicate-test prevention, production-integrity check from `git status` / `git diff`). Uncommitted. A short summary in chat.

## Facts already gathered

- Verification: `identity/internal/service/verification/EmailVerificationService` (not transactional; checks `isVerified` and send limits, then calls `VerificationCodeService.request`, a separate transaction: the verified check is a stale read, relevant to XFC-35). `VerificationCodeService.storeAndPublish` is UPDATE-then-INSERT (`replaceCode` then `save`): the missing-row race (EVR-14) needs a pause between them, e.g. on `EmailVerificationCodeRepository.replaceCode` returning 0. `check()` reads `existsByIdAndEmailVerifiedAtIsNotNull`, then `claimAttempt` (atomic), then `findByUserId`, then hash match, `deleteByUserId`, `markEmailVerified`. `LIFETIME` 5 min, `MAX_ATTEMPTS` 5.
- Reset: `identity/internal/service/reset/PasswordResetService` (not transactional, rate limits then `PasswordResetTokenService`). `issueFor` (unknown and suspended emails return silently; `lockIfActive` then `upsert`, then publishes `PasswordResetRequestedEvent`). `complete` (`consume` → `emailChangeCodes.discard` → `updatePasswordHashIfActive` → `resetFailedLogins` → `markEmailVerified` → `adminBootstrap.grantIfListed` → `sessions.revokeAll`, one transaction). `markEmailVerified` behaviour on an already verified User decides XFC-30/PRS-21 (original timestamp preserved?): read the query.
- Notification: `notification/internal/service/VerificationEmailService`, `PasswordResetEmailService` (`@ApplicationModuleListener`, render template, `MailSender.send`, no staleness check; minutes from `ExpiryMinutes.until`), `RecipientDirectoryService`.
- Cleanup: `SessionCleanupService` also deletes Verification codes, Pending email rows and Reset tokens expired more than a day ago, via `deleteExpiredBatch(cutoff, batchSize)`. Check the native queries for `SKIP LOCKED` before writing VCL rows.
- Existing tests to read first: `EmailVerificationIT` (incl. `parallelGuessesAreCapped`), `VerificationCodeRulesIT`, `PasswordResetIT`, `PasswordResetTokenRaceIT.oneTokenSwitchesThePasswordOnce` (PRS-16/17), `PasswordResetSuspendedIT`, `VerificationAndResetLoggingIT`, `VerificationSendMinuteLimitIT`, `VerificationSendRateLimitIT`, `PasswordResetRateLimitIT`, `VerificationEmailServiceIT`, `PasswordResetEmailServiceIT`, `RecipientDirectoryIT`, `RecipientDirectoryModuleIT`, `SessionCleanupIT`, `SessionCleanupConcurrencyIT`, `LoginCredentialRaceIT`, `SessionRaceIT`, `RegisterConcurrencyIT`, `AuthTransactionIT`, `AuthIdempotencyKeyContractIT`, and `.scratch/auth-concurrency-audit/report.md` (previous defects D1–D5; don't re-implement those).
- Spec: `.scratch/email-verification-and-reset/spec.md` and `issues/`. ADRs: 0026 (plaintext secrets in events, duplicate SMTP accepted), 0029 (conditional updates carry their guard), the draft never-replay ADR.
- Config: `spring.modulith.events.completion-mode: delete`, `republish-outstanding-events-on-restart: true`.
- Docker is available. Linux needs `JAVA_HOME` pointed at JDK 25 before `./mvnw`.
