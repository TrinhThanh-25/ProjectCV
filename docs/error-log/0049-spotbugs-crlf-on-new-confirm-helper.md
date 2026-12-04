# 0049 — SpotBugs failed the build on the log lines of the new Confirm helper `rawUploadMissing`

- **Date/time found:** 2026-12-04 15:30 (+07:00)
- **Date/time resolved:** 2026-12-04 15:32 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** media / Confirm (fix for error 0044)
- **Related issue / spec:** `.scratch/media-upload/issues/06-repeat-and-concurrent-confirm.md`
- **Related commits:**
  - Introduced by: the uncommitted fix for 0044 (new method `ConfirmImageService.rawUploadMissing`)
  - Fixed by: committed together with the 0044 fix, `fix(media): a Confirm whose raw upload vanished while it waited answers 200 or 404`
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
After the 0044 fix, all 52 media tests passed, but `verify` failed at `spotbugs:check`. FindSecBugs flagged the three `log.info` calls in the new private method `rawUploadMissing`. It was noticed when running the media tests through `verify` in a clean worktree.

```text
[ERROR] Medium: This use of org/slf4j/Logger.info(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V might be used to include CRLF characters into log messages [...ConfirmImageService...] At ConfirmImageService.java:[line 138] ... CRLF_INJECTION_LOGS
(same for lines 143 and 146)
[ERROR] Failed to execute goal com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check (default) on project marketplace: failed with 3 bugs and 0 errors
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw -Dit.test='com.trinhthanh.marketplace.media.**.*IT' -Dtest='com.trinhthanh.marketplace.media.**.*Test' -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true verify`. Tests run: 52, Failures: 0, then BUILD FAILURE at spotbugs.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
spotbugs-exclude.xml (before):
    <Match>
        <Bug pattern="CRLF_INJECTION_LOGS"/>
        <Class name="com.trinhthanh.marketplace.media.internal.service.ConfirmImageService"/>
        <Method name="~confirm|deleteRawUpload"/>
    </Match>
```

## Root cause
The existing exclusion for `ConfirmImageService` lists its methods by name. The outcome logging moved out of `confirm` into a new method that the regex didn't cover. The logged values are an Image ID (a UUID) and a fixed outcome label, so there is no real injection: FindSecBugs taints the UUID because it comes from the request path.

## Risks it brings
Low. It only blocks the build. Widening the exclusion to the whole class instead would hide a real CRLF case added to this class later.

## How we solved it
Added `rawUploadMissing` to the method regex, which keeps the exclusion per method. The rejected alternative was a class-wide match.

## Code before
```xml
<Method name="~confirm|deleteRawUpload"/>
```

## Code after
```xml
<Method name="~confirm|deleteRawUpload|rawUploadMissing"/>
```

## Prevention / lessons
When extracting a method that logs from a class with a method-scoped SpotBugs exclusion, update the exclusion in the same edit, and run `verify` (not only the tests) before calling the step green.

## Verification
The media-only `verify` run (52 tests) is green after the change. Full `./mvnw verify` in a clean worktree off `HEAD` plus the 0044 fix: BUILD SUCCESS, 308 integration tests, 0 failures, including spotbugs.
