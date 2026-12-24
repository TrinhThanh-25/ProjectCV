# SpotBugs failed the build on the Buyer cancel log line

- **Date/time found:** 2026-12-24 19:25 (+07:00)
- **Date/time resolved:** 2026-12-24 19:27 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / cancel
- **Related issue / spec:** `.scratch/order-lifecycle/issues/07-cancel.md`
- **Related commits:**
  - Introduced by: the uncommitted ticket 07 change
  - Fixed by: the ticket 07 commit (exclusion in `spotbugs-exclude.xml`)
- **Related branch / PR:** docs/order-lifecycle

## What occurred
The cancel ITs passed, then `verify` failed at `spotbugs:check` with one bug.

```text
[ERROR] Medium: This use of org/slf4j/Logger.info(Ljava/lang/String;[Ljava/lang/Object;)V might be used to include CRLF characters into log messages [...BuyerOrderTransitionService...] CRLF_INJECTION_LOGS
```

## Evidence
- **Failing test or command:** `./mvnw verify`: all tests green, then BUILD FAILURE at spotbugs.
- **Other fields:** n/a

## Root cause
Same as the ticket 05 and 06 entries: SpotBugs cannot prove the logged values clean. They are the Order's ID and two status enum names; the cancel note is not logged.

## Risks it brings
Low. It only blocks the build.

## How we solved it
Extended the method-scoped CRLF exclusion of `BuyerOrderTransitionService` to `cancel`.

## Code before
```xml
<Method name="confirmReceipt"/>
```

## Code after
```xml
<Method name="~confirmReceipt|cancel"/>
```

## Prevention / lessons
A new INFO log line in a transition needs its exclusion in the same change.

## Verification
`./mvnw verify` (see the ticket 07 commit).
