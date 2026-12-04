# 06: Pending email lifecycle and races

**What to build:** a new Email change replaces the previous Pending email, and only the newest code works. If someone else takes the address before the proof, the change is refused and dropped. Two proofs at once switch the email exactly once. Expired rows are cleaned up. Covers stories 16–18 (P2).

**Blocked by:** 04

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Email change rules, Non-Functional Requirements → Concurrency, Retention)

- [ ] A second start replaces the row's address, code, expiry and attempts, so the first code then returns 422 `USER_VERIFICATION_CODE_EXPIRED`.
- [ ] At proof time, if the unique constraint on `email` fails, the transaction rolls back. A new transaction then deletes the Pending email row, and the call returns 409 `USER_EMAIL_TAKEN`.
- [ ] When the conditional delete changes nothing, the User is re-read. If their email already equals the Pending email that was read, the call returns 200 with the Profile. Otherwise it returns `USER_VERIFICATION_CODE_EXPIRED`.
- [ ] The existing daily cleanup job also deletes `email_change_codes` rows that expired more than a day ago.
- [ ] Tests:
  - two starts in a row (the per-minute send limit raised with `@TestPropertySource`): the first code fails, and the second switches to the second address;
  - a start to A, then another User registers with A, then the proof: 409, `pendingEmail` is null, and the email is unchanged;
  - two Users hold the same Pending email: the first proof wins, and the second gets 409;
  - two proofs of one code released together both return 200 with the same body, and exactly one `UserEmailChangedEvent` is published;
  - the cleanup job, run directly with the test clock moved past a day, removes the expired row and keeps a fresh one.
