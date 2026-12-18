# Catalog-and-stock concurrency, idempotency and event audit: plan

Agreed with the user on 2026-12-18 over two rounds of grilling (Q1–Q18). Test-only: no production code, configuration, migration or API contract changes. No commits, no branch switch, no push.

## Baseline

- Branch `docs/idempotency-rules` as it stands. It contains `feat/catalog-and-stock` (4036d05) plus the working `IdempotencyApi` store (Q1).
- Deliverables live in `.scratch/catalog-stock-audit/`: `plan.md`, `inventory.md`, `report.md`.

## Inventory and IDs (Q3)

- No earlier 767-row inventory exists in the repository. The inventory is rebuilt from the audit brief §6–§21, numbered in bullet order within each group. The counts are whatever the bullets give.
- Groups: ADM, GSI, MED, ADR, PRO, AVT, EMC, SLR, SHP, CAT, PRD, OPT, VAR, STK, PUB, **NEV** (the brief's NTF group: NTF-01…34 already belong to the verification-reset audit), plus STK-D01–08 deferred.
- Scenarios the auth and verification-reset audits already cover are cross-referenced, not re-tested.

## Phases (Q4)

1. Write `inventory.md`, then pause for the user's review.
2. Write and run the §22 P0 tests, then report.
3. P1.
4. The rest.

## Idempotency-Key target tests (Q2 = b, Q13–Q18)

- Written even where `concurrency.md` or `draft-credential-endpoints-never-replay` forbids the key. Each is classified `MISSING_CAPABILITY` and flagged against the standard in the report.
- Scope: every state-changing endpoint of the 15 features, in one `<Feature>IdempotencyTargetIT` class per feature, tagged `@Tag("idempotency-target")`. Race and invariant tests go in separate classes with no tag.
- For endpoints already idempotent through their guard (state actions, a `PUT` with the same body), the test replays after a newer change: the replay must not revert it.
- Same key with a different request: 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`. Keys are scoped per User.
- A concurrent duplicate may get a replay or 409 `IDEMPOTENCY_REQUEST_IN_PROGRESS`. The work must run exactly once (rows, events, counters).
- Business errors that commit nothing: a retry gets the same status and code, with no new side effect. Business errors that commit something (a wrong password at Email change start, a wrong code at proof): the same response, and the counter moves once.
- Token-bearing endpoints (Google sign-in, Seller registration): assert the effects, not the body. That means one Session, User and registration event; one reissue; the first refresh token still works; no extra refresh chain; never another User's tokens. Reported separately as conflicting with the credential ADR.

## Policy positions

| # | Topic | Position |
|---|---|---|
| 4 | Pending-upload cap | Soft cap (media spec). An overshoot under concurrency is not a defect. |
| 6 | Event ordering | Recipient email freshness is strict: an older email event must not overwrite a newer email. A stale display name is reported separately at P2. |
| 7 | A pending Email change across credential changes | Target: Password reset and Google takeover cancel it, a password change does not. `POLICY_DECISION_REQUIRED`, tests written ready to switch on. |
| 8 | Publication versus Shop deactivation | Publish reads `ACTIVE`, then a deactivation commits: a valid serialisation (story 39). A defect only if publish succeeds after reading the committed deactivation. |
| 9 | Swapping Option Value names in one request | An accepted limit unless the spec promises it. Recorded, not a bug. |
| 10 | ADMIN grant on Google sign-in and Email change | Target: both grant once the email is verified. `POLICY_DECISION_REQUIRED`. |
| 11 | Suspended User's live access token | Settled by `security.md`: valid until it expires (accepted risk). Only the documented suspended checks are tested. |
| 12 | Orphaned processed S3 objects | Accepted for now. Tests assert that no `CONFIRMED` row points at a missing object and that a retry converges. Orphan cleanup is `POLICY_DECISION_REQUIRED`. |

## Method (Q12)

- Interleavings use Mockito spies on real beans, which call the real method and then wait on a bounded latch (as in `LoginCredentialRaceIT`). Faults are injected by spies that throw at the chosen point. Existing support (`RaceSupport`, `AuthSupport`, `SellerSupport`, `ConfirmedImages`, `IdentityDb`, `TestClock`, MinIO) is reused. No new Maven dependencies.

## Out of band (Q11)

- No error-log entries during the audit. The user logs each defect when fixing it.
