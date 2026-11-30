# 0001 — Session cleanup job deleted recently revoked Sessions

- **Date/time found:** 2026-11-30 (before 15:35 +07:00; exact time not recorded)
- **Date/time resolved:** 2026-11-30 15:35 (+07:00)
- **Status:** resolved
- **Severity:** high (security: weakens refresh-token reuse detection)
- **Module / feature:** user / accounts and auth, session cleanup job
- **Related issue / spec:** `.scratch/accounts-and-auth/issues/09-session-cleanup-job.md`
- **Related commits:**
  - Introduced by: `b5322e5` feat(user): add accounts and auth
  - Fixed by: `ea36b1d` fix(user): keep recently revoked Sessions past expiry in cleanup
- **Related branch / PR:** `feat/accounts-and-auth` (no PR yet)

## What occurred
The daily cleanup job selected Sessions to delete with `expires_at < :now or revoked_at < :revokedBefore`. The `expires_at` condition applied to every Session, including ones revoked less than 30 days ago. A Session that was revoked and then passed its expiry was deleted together with its refresh tokens. Issue 09 requires the opposite: "It keeps a Session revoked less than 30 days ago, even after its expiry has passed."

It was found because no test covered that acceptance criterion. The existing test only covered a Session revoked long ago. No exception or failure was raised: the job ran "successfully" and deleted too much.

## Evidence
No log, stack trace or failing run was captured before the fix; the defect is a silent wrong result, and the original failure output was not saved. Evidence below is reconstructed from the repository.

- **Logs:** none (the job logs no error; it deleted rows without complaint).
- **Failing test or command:** none existed. The criterion "a Session revoked 10 days ago is kept past its expiry" (issue 09, test list) had no test. `SessionCleanupIT.recentlyRevokedSessionIsKeptPastExpiry` was added in `ea36b1d`. It was not run against the old query, so a red run is unconfirmed.
- **Stack trace:** n/a
- **Database state:** n/a. Per the old query, a row with `revoked_at = now - 10d` and `expires_at = now - 1d` matches `expires_at < :now`, so it was claimed and deleted.
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
-- SessionRepository.claimDeletable at b5322e5
where expires_at < :now or revoked_at < :revokedBefore

-- Row: revoked_at = now - 10 days, expires_at = now - 1 day
--   expires_at < now            -> true  => claimed and deleted (should be kept)
```

## Root cause
Operator precedence of intent, not of syntax: the `or` made the two conditions independent. "Expired" was meant to mean "expired and never revoked", but the query did not say `revoked_at is null`. The missing test hid it.

## Risks it brings
- **Security (high impact):** reuse detection compares a presented refresh token against stored tokens. Once the revoked Session and its tokens were deleted, a stolen, already-rotated token would look unknown instead of reused, so the whole token family would not be revoked.
- **Likelihood:** every daily run that met a Session revoked less than 30 days ago whose expiry had passed.
- **Visibility:** none. No error, no alert, no failing test.

## How we solved it
Changed the condition to `(revoked_at is null and expires_at < :now) or revoked_at < :revokedBefore`, so only never-revoked expired Sessions and Sessions revoked more than 30 days ago are claimed. Updated the Javadoc on the query and on `SessionCleanupService` to state this. Added `SessionCleanupIT.recentlyRevokedSessionIsKeptPastExpiry`: a Session revoked 10 days ago with expiry 1 day ago must remain, with its refresh token.

## Code before
```java
// file: src/main/java/.../user/internal/repository/SessionRepository.java
@Query(value = """
        select id from identity.session
        where expires_at < :now or revoked_at < :revokedBefore
        order by id
        limit :batch
        for update skip locked
        """, nativeQuery = true)
```

## Code after
```java
// file: src/main/java/.../user/internal/repository/SessionRepository.java
@Query(value = """
        select id from identity.session
        where (revoked_at is null and expires_at < :now) or revoked_at < :revokedBefore
        order by id
        limit :batch
        for update skip locked
        """, nativeQuery = true)
```

```java
// file: src/test/java/.../user/internal/service/SessionCleanupIT.java (new test)
@Test
@DisplayName("A Session revoked 10 days ago is kept even after its expiry has passed")
void recentlyRevokedSessionIsKeptPastExpiry() {
    String user = db.insertUser(AuthSupport.newEmail());
    String revoked = db.insertSession(
            user,
            TestInfrastructure.NOW.minus(Duration.ofDays(1)),
            TestInfrastructure.NOW.minus(Duration.ofDays(10)));

    cleanup.deleteUnusableSessions();

    assertThat(db.sessionExists(revoked)).isTrue();
    assertThat(db.tokenCount(revoked)).isEqualTo(1);
}
```

## Prevention / lessons
- Write a test for every acceptance criterion in the issue, especially "keeps X" criteria: a delete job is wrong silently.
- Parenthesise mixed `and` / `or` conditions in SQL and state each branch's meaning in the Javadoc.
- Cheaper lesson for this log: capture the failing run before fixing, so the Evidence section holds real output.

## Verification
Not re-run while writing this entry. `ea36b1d` added the regression test; run `./mvnw -Dit.test=SessionCleanupIT verify` to confirm it passes, and temporarily revert the query to see it fail.
