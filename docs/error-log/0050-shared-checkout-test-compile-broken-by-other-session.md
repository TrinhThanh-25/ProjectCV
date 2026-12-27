# 0050 — Test compilation broken in the shared checkout by another session's unfinished `SuspensionRaceIT`

- **Date/time found:** 2026-12-04 15:25 (+07:00)
- **Date/time resolved:** 2026-12-04 15:27 (+07:00) (worked around)
- **Status:** workaround
- **Severity:** low
- **Module / feature:** user (tests) / dev workflow: two agent sessions in one working tree
- **Related issue / spec:** none (encountered while fixing error 0044)
- **Related commits:**
  - Introduced by: none committed. The cause is an untracked `src/test/java/com/trinhthanh/marketplace/user/internal/service/SuspensionRaceIT.java` that another session was writing.
  - Fixed by: none. Worked around by building in a separate git worktree.
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Running the new `ConfirmRaceIT` in the main checkout failed at `testCompile`, before any test ran. The error was in a file this session had never touched. Another agent session was writing user-module race tests in the same working tree at the same time (untracked `SuspensionRaceIT`, `GoogleTakeoverRaceIT`, and modified user sources).

```text
[ERROR] COMPILATION ERROR :
[ERROR] An unknown compilation problem occurred
[ERROR] .../user/internal/service/SuspensionRaceIT.java:[123,68] [NullAway] dereferenced expression '((DomainException) e.getCause())' is @Nullable
[ERROR] Failed to execute goal org.apache.maven.plugins:maven-compiler-plugin:3.16.0:testCompile (default-testCompile) on project marketplace: Compilation failure
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw -Dit.test=ConfirmRaceIT -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false verify`
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
$ git status --short   (at the time)
 M src/test/java/com/trinhthanh/marketplace/user/internal/web/buyer/EmailVerificationIT.java
 M src/test/java/com/trinhthanh/marketplace/user/internal/web/buyer/VerificationSendRateLimitIT.java
 M src/test/resources/application-test.yml
?? src/test/java/com/trinhthanh/marketplace/media/internal/web/buyer/ConfirmRaceIT.java
?? src/test/java/com/trinhthanh/marketplace/user/internal/service/SuspensionRaceIT.java
?? src/test/java/com/trinhthanh/marketplace/user/internal/web/buyer/GoogleTakeoverRaceIT.java
```

## Root cause
Two sessions shared one working tree, and Maven compiles every test source. One session's half-written file therefore fails the other session's build, even for an unrelated test class. The trigger was a NullAway error in `SuspensionRaceIT` (`Throwable.getCause()` is `@Nullable`).

## Risks it brings
- Low for the code, medium for the workflow.
- A session might "fix" or delete the other session's file to get its build green, destroying in-progress work.
- Its `verify` results also mix in the other session's uncommitted changes, so green or red in the shared tree doesn't describe one change.
- The two sessions can also pick the same next error-log number.

## How we solved it
- Did not touch the other session's files.
- Created a detached worktree from `HEAD` in the scratchpad (`git worktree add --detach <scratchpad>/wt0044 HEAD`) and copied only this fix's files into it.
- Ran the failing-test, fix, media-test and full `verify` loop there.
- The real fix (NullAway-safe `getCause()` handling) belongs to the session that owns `SuspensionRaceIT`.

## Code before
```java
// SuspensionRaceIT.java:123 (other session's file, not changed here)
... ((DomainException) e.getCause()).code() ...
```

## Code after
```java
// unchanged: worked around by building in a separate worktree
```

## Prevention / lessons
- Run parallel agent sessions each in their own git worktree, not in one checkout.
- When a build breaks in a file you didn't write, check `git status` for another writer before editing anything.
- Before taking an error-log number, check `ls docs/error-log` again right before writing.

## Verification
`ConfirmRaceIT` and the media tests ran in the worktree: they failed before the fix and pass after it (see 0044). The main checkout still contains the other session's file. Its state is that session's to verify.
