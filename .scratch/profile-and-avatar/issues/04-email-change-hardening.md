# 04: Email change hardening: lifecycle, races, clearing and send limits

**What to build:** the edges of an Email change, all in `identity`. A new Email change replaces the previous Pending email, and only the newest code works. If someone else takes the address before the proof, the change is refused and dropped. Two proofs at once switch the email exactly once. A Password reset or a Suspension clears the Pending email. Starting an Email change counts toward the Verification code send limits. Expired rows are cleaned up. Covers stories 17–19, 22 and 23 (P2).

**Blocked by:** 03

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Email change rules, Non-Functional Requirements → Limits, Concurrency, Retention)

### Lifecycle and races
- [ ] A second start replaces the row's address, code, expiry and attempts, so the first code then returns 422 `IDENTITY_VERIFICATION_CODE_EXPIRED`.
- [ ] At proof time, if the unique constraint on `email` fails, the transaction rolls back. A new transaction then deletes the Pending email row, and the call returns 409 `IDENTITY_EMAIL_TAKEN`.
- [ ] When the conditional delete changes nothing, the User is re-read. If their email already equals the Pending email that was read, the call returns 200 with the User view. Otherwise it returns `IDENTITY_VERIFICATION_CODE_EXPIRED`.
- [ ] `SessionCleanupService` also deletes `email_change_codes` rows that expired more than a day ago, in batches, like the other codes.

### Clearing
- [ ] A Password reset deletes the User's `email_change_codes` row in the same transaction as its own update.
- [ ] A Suspension does the same, in the same transaction as its own conditional update (ADR-0029).
- [ ] Reinstatement brings back nothing.

### Send limits
- [ ] The start checks the existing named limits before anything else: 20 per hour per IP, plus 1 per minute and 5 per hour per User. The buckets are shared with Email verification sends. No new named limit and no new property.
- [ ] Exceeding a limit returns 429 `RATE_LIMITED` with `Retry-After`. Nothing is stored and no code is sent.

### Tests
- [ ] Two starts in a row (the per-minute send limit raised with `@TestPropertySource`): the first code fails, and the second switches to the second address.
- [ ] A start to A, then another User registers with A, then the proof: 409, `pendingEmail` is null, and the email is unchanged.
- [ ] Two Users hold the same Pending email and prove together (`RaceSupport.raceAll`): exactly one switches, and the other gets 409.
- [ ] Two proofs of one code released together both return 200 with the same body, and exactly one `UserEmailChangedEvent` is published.
- [ ] Two starts released together leave exactly one Pending email row, holding one request's address and code.
- [ ] The cleanup job, run directly with the test clock moved past a day, removes the expired row and keeps a fresh one.
- [ ] Start an Email change, complete a Password reset: `pendingEmail` is null, and the old code returns `IDENTITY_VERIFICATION_CODE_EXPIRED`. The same after an Admin suspends and reinstates the User and they sign in afresh. The row is gone in both cases (`IdentityDb`).
- [ ] A Suspension and a Password reset each raced against a proof leave a consistent state.
- [ ] Send limits (lowering only the limit under test, each test with its own client address): a second start within a minute returns 429; a Verification code request right after a start returns 429, and so does the reverse; the IP limit returns 429 across two Users from the same client address.

## Requirements → tests

The test names are planned: none of these tests exists yet, because the feature is not built.

| Requirement | Test |
|---|---|
| Story 17 | `EmailChangeLifecycleIT.secondStartReplacesTheFirst` (to be written) |
| Story 17, contended | `EmailChangeStartRaceIT.parallelStartsLeaveOneRow` (to be written) |
| Story 18 | `EmailChangeLifecycleIT.addressTakenBeforeProofIsRefused` (to be written) |
| Story 18, contended | `EmailChangeProveRaceIT.twoUsersProveTheSameAddress` (to be written) |
| Story 19 | `EmailChangeProveRaceIT.sameCodeProvedTwiceSwitchesOnce` (to be written) |
| Story 22 | `EmailChangeClearedIT.passwordResetClearsPendingEmail` and `EmailChangeClearedIT.suspensionClearsPendingEmail` (to be written) |
| Story 22, contended | `EmailChangeClearedRaceIT.suspensionAgainstProof` and `EmailChangeClearedRaceIT.passwordResetAgainstProof` (to be written) |
| Story 23, per-minute limit | `EmailChangeRateLimitIT.secondStartWithinAMinuteIsLimited` (to be written) |
| Story 23, shared with Verification code requests | `EmailChangeRateLimitIT.limitsAreSharedBothWays` (to be written) |
| Story 23, per-IP limit | `EmailChangeRateLimitIT.ipLimitAcrossUsers` (to be written) |
| NFR Limits: send limits | `EmailChangeRateLimitIT` |
| NFR Retention: daily cleanup of expired rows | `EmailChangeCleanupIT.removesExpiredKeepsFresh` (to be written) |
| NFR Concurrency: the attempt counter | `EmailChangeAttemptRaceIT` (ticket 03) |

**Contended writes:**

- **The Pending email upsert** (two starts at once). `EmailChangeStartRaceIT`, started together with `RaceSupport.raceAll`. It asserts one row, holding one request's address and code.
- **The proof's switch** (the same code proved twice). `EmailChangeProveRaceIT`: both return 200 with the same body and exactly one `UserEmailChangedEvent` is published.
- **The unique `email`** (two Users hold the same Pending email). The same race test class: exactly one switches, and the other gets 409 `IDENTITY_EMAIL_TAKEN`.
- **A Suspension or a Password reset against a proof.** `EmailChangeClearedRaceIT`, `RaceSupport.raceAll`: both outcomes leave a consistent state (the Pending email row gone, and a suspended User still suspended).
- The send limits are Bucket4j buckets in `platform`, not a database write.
