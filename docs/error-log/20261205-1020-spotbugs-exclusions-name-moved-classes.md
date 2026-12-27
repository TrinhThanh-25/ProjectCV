# SpotBugs failed after the service package split: exclusions named the old classes

- **Date/time found:** 2026-12-05 10:15 (+07:00)
- **Date/time resolved:** 2026-12-05 10:25 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / service sub-packages (review finding S5)
- **Related issue / spec:** `.scratch/standards-review/full-review-user-module.md` S5
- **Related commits:**
  - Introduced by: the S5 move (see the refactor commit on this branch)
  - Fixed by: the same branch, `spotbugs-exclude.xml` updated in the S5 commit
- **Related branch / PR:** `claude/fix-user-module-review-262f09`

## What occurred
`./mvnw verify` failed at SpotBugs after the move, with all tests green:

```text
[ERROR] Low: ... CRLF_INJECTION_LOGS At AdminBootstrapService.java:[line 61]
[ERROR] Failed to execute goal com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check (default) on project marketplace: failed with 4 bugs and 0 errors
```

## Evidence
Four `CRLF_INJECTION_LOGS` reports in `AdminBootstrapService`, `AdminUserService` (two) and `GoogleIdTokenRules`, each already excluded in `spotbugs-exclude.xml` under the old `...internal.service.<Class>` names.

## Root cause
Exclusions match by fully qualified class name, and the classes changed package.

## Risks it brings
None at runtime. A rename that is not followed by the exclusions turns a reviewed false positive into a red build.

## How we solved it
The three `<Class name=...>` entries now use the `service.admin` and `service.google` names.

## Code before
```xml
<Class name="com.trinhthanh.marketplace.user.internal.service.AdminUserService"/>
```

## Code after
```xml
<Class name="com.trinhthanh.marketplace.user.internal.service.admin.AdminUserService"/>
```

## Prevention / lessons
After moving or renaming a class, grep `spotbugs-exclude.xml` for its name.

## Verification
`./mvnw verify` green: 231 unit tests, 330 integration tests, OpenAPI drift check, SpotBugs.
