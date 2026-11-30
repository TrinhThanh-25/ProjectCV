# 06: Cleanup of expired codes and tokens

**What to build:** the existing daily cleanup job also removes Verification codes and reset tokens that expired more than a day ago, so the tables stay small.

**Blocked by:** 03 (Rules for the Verification code), 04 (Password reset).

**Status:** done

Spec: [Email verification and password reset](../spec.md#cleanup)

- [x] The daily ShedLock Session cleanup job also deletes rows of both tables whose `expires_at` is more than a day in the past.
- [x] Rows that are still valid, or expired less than a day ago, are kept.
- [x] Tests, calling the job directly as `SessionCleanupIT` does, with the movable clock:
  - a code and a token expired 25 hours ago are deleted;
  - ones expired an hour ago are kept;
  - valid ones are kept;
  - Session cleanup still behaves as before.

## Requirements → tests

| Requirement | Test |
|---|---|
| Expired rows deleted, recent kept | `SessionCleanupIT.codesAndTokensExpiredADayAgoAreDeleted`, `.recentlyExpiredCodesAndTokensAreKept`, `.validCodesAndTokensAreKept` |

**Contended writes:** none. The same job as accounts-and-auth ticket 09 (see its unresolved item).
