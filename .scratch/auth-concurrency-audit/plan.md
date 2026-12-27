# Auth concurrency and event reliability test audit: agreed plan

Status: ready-for-agent

Settled in a grilling session on 2026-12-15. The task brief is the user's long audit prompt (sections 1–23: scenario tables IDM, REG, LOG, PWD, LCK, REF, SES, RAT, CLN, EVT-P, EVT-C, EVT-O, EPR, TX). Pass that prompt to the implementing session together with this file. Where they differ, this file wins.

## Hard limits

- Test-only. Write only under `src/test/`, plus the report in this folder. No production code, migration, config, OpenAPI, ADR or standard changes.
- No commits, no branch switch, no push. No error-log entries: the user logs each defect when fixing it.
- Failing tests are the deliverable. Never weaken, skip or delete one to get green. `./mvnw verify` ends red on purpose.
- Reference commit: `aa4f66b` (HEAD of `docs/idempotency-rules`).

## Decisions

1. **Idempotency vs the accepted ADR.** `docs/adr/draft-credential-endpoints-never-replay.md` and `concurrency.md#idempotent-requests` win over the prompt.
   - `/api/v1/auth/...` endpoints never replay. Test the ADR contract: an `Idempotency-Key` there changes nothing, a retried login/registration opens another Session, a retried refresh with the same token triggers Reuse detection.
   - Session revocation (`DELETE`) and password change take no key (`concurrency.md`).
   - Replay rows (most of IDM, REG/LOG/PWD/REF/SES replay rows, LCK-06, PWD-14, IDM-13, IDM-40, IDM-42) get no test. Report them as `POLICY_CONFLICT_WITH_ADR`, quoting the conflicting rule (raw-body `request_hash`, `IDEMPOTENCY_KEY_REUSED` not `..._PAYLOAD_MISMATCH`, key not Session-bound, only 2xx stored).
   - IDM-38 is decided: missing/malformed key → 400 `VALIDATION_FAILED`, only on the listed endpoints (none in identity).
   - Every race, atomic-update, transaction and event row that does not need a key stays in scope.
2. **Scope.** The prompt's tables, plus cross-operation pairs on the same columns: Password reset vs login/lockout, seller registration vs refresh. Google takeover and email change already have race ITs: leave them.
3. **Seams.** `@MockitoSpyBean` on collaborators only (`PasswordEncoder`, repositories, `Clock`), and the spy may only pause (latch around `callRealMethod()`) or throw. Never stub a result, never spy the service under test. No seam at the needed window → `BLOCKED_BY_TEST_INFRASTRUCTURE`. Reuse `testsupport/RaceSupport` and `TestClock`; real Postgres via Testcontainers.
4. **Lockout policy.**
   - LCK-05/17: when a lockout expires the count starts again at 0; one new failure does not re-lock.
   - LCK-13: attempts during an active lockout never extend `locked_until`.
   - **LCK-18 is an approved requirement:** a wrong password checked against a password hash that has since changed returns 401 `IDENTITY_INVALID_CREDENTIALS` and leaves the failure count and `locked_until` exactly as the hash change wrote them. Test it against password change and Password reset (pause inside `PasswordEncoder.matches`). The rule is not yet in `security.md`; the report must say the fix commit adds it there.
5. **Multiple instances.** DB-only rows (REF-31, EPR-05) run as parallel threads on one Postgres. RAT-12/13 are documented single-instance behaviour (`security.md`: in memory, single instance), not defects. Two Spring contexts → `BLOCKED_BY_TEST_INFRASTRUCTURE`.
6. **Events.** `notification`'s `RecipientDirectoryService` is a real `UserRegisteredEvent` consumer: EVT-C rows test it. Test-only listeners may verify registry and transaction-phase behaviour only, labelled as infrastructure evidence. Config confirmed: `completion-mode: delete`, `republish-outstanding-events-on-restart: true`.
7. **Report.** Write `.scratch/auth-concurrency-audit/report.md` with every section 22 asks for (summary, full matrix covering every scenario ID, defects, race analysis, event analysis, changed files, execution log, production-code verification from `git diff`). Uncommitted. A short summary in chat.

## Facts already gathered

- Lockout: `identity/internal/service/auth/LoginAttemptService` (`recordFailure` is `REQUIRES_NEW`, two UPDATEs; `ensureNotLocked` reads the entity snapshot).
- Cleanup: `identity/internal/service/session/SessionCleanupService`, ShedLock `identity-session-cleanup` (`PT30M` / `PT1M`).
- Rate limiter: `platform/internal/ratelimit/Bucket4jRateLimiter` (existing `Bucket4jRateLimiterTest`).
- Existing related ITs: `LoginLockoutIT`, `LoginAttemptServiceIT`, `ChangePasswordIT`, `AuthRateLimitIT`, `SessionCleanupIT`, the `EmailChange*RaceIT` and `GoogleTakeoverRaceIT` classes. Read them before writing, and don't duplicate them.
- Docker is available. Linux needs `JAVA_HOME` pointed at JDK 25 before `./mvnw`.
