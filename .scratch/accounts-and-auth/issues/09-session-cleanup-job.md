# 09: Session cleanup job

**What to build:** A daily job deletes Sessions that can no longer be used, along with their Refresh tokens, so the tables stay small. It keeps revoked Sessions long enough for Reuse detection to keep working.

**Blocked by:** 02 (Register)

**Status:** ready-for-agent

Spec: [Accounts and auth](../spec.md), stories 51–53, decision 14.

- [x] It's a scheduled job in `identity` that runs daily under a ShedLock lock ([concurrency.md](../../../docs/standards/concurrency.md#scheduled-jobs)).
- [x] It deletes Sessions that expired without being revoked, and Sessions revoked more than 30 days ago, along with their Refresh tokens.
- [x] It keeps a Session revoked less than 30 days ago, even after its expiry has passed.
- [ ] It works in batches. Each batch claims its rows with `FOR UPDATE SKIP LOCKED`, so two instances never delete the same rows.
- [x] Tests, calling the job directly with a fixed clock and arranging rows directly:
  - an expired Session is deleted with its tokens;
  - a Session revoked 29 days ago is kept and one revoked 31 days ago is deleted;
  - a Session revoked 10 days ago is kept past its expiry;
  - an active Session is kept;
  - the job is scheduled daily under a ShedLock lock.

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories 51–52 (expired and revoked Sessions deleted, recent kept) | `SessionCleanupIT.expiredSessionIsDeleted`, `.revokedSessionsAreKeptFor30Days`, `.recentlyRevokedSessionIsKeptPastExpiry`, `.activeSessionIsKept` |
| Story 53 (daily, under ShedLock) | `SessionCleanupIT.runsDailyUnderALock` |

**Contended writes:** 

- **Two instances running the job.** The job runs under ShedLock (`runsDailyUnderALock` checks the annotation only). The spec's `FOR UPDATE SKIP LOCKED` batch claim against a set-based delete is **unresolved** (standards review S16 / SPEC-13), so no race test is asked for here until it is decided.

**Review note (2026-12-05):** Open decision, standards review S16 / SPEC-13: the batch claim with `FOR UPDATE SKIP LOCKED` against a set-based delete. The fourth checkbox stays unticked until it is decided.
