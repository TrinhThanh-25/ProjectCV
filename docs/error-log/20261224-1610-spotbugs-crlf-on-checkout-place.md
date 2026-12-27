# SpotBugs failed the build on the checkout log line after it moved into `CheckoutService.place`

- **Date/time found:** 2026-12-24 16:10 (+07:00)
- **Date/time resolved:** 2026-12-24 16:12 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / checkout hardening
- **Related issue / spec:** `.scratch/order-lifecycle/issues/02-checkout-hardening.md`
- **Related commits:**
  - Introduced by: the uncommitted ticket 02 change (the checkout body moved from `checkoutCod` into the new private method `place`)
  - Fixed by: 277750a, `feat(order): require an Idempotency-Key and rate-limit checkout`
- **Related branch / PR:** docs/order-lifecycle

## What occurred
After wrapping checkout in `IdempotencyApi.execute`, the body of `checkoutCod` moved into a private method `place`. The 21 checkout ITs passed, then `verify` failed at `spotbugs:check` on the INFO line that logs the Checkout.

```text
[ERROR] Low: This use of org/slf4j/Logger.info(Ljava/lang/String;[Ljava/lang/Object;)V might be used to include CRLF characters into log messages [...CheckoutService...] At CheckoutService.java:[line 166] CRLF_INJECTION_LOGS
[ERROR] Failed to execute goal com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check (default) on project marketplace: failed with 1 bugs and 0 errors
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false -Dit.test='Checkout*IT' -Djacoco.skip=true verify`. Tests run: 21, Failures: 0, then BUILD FAILURE at spotbugs.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The exclusion for `CheckoutService` names the method that logs (`checkoutCod`). The log line moved to `place`, which the exclusion does not cover. The logged values are the Checkout ID, the User ID (UUIDs) and a count, so there is no real injection.

## Risks it brings
Low. It only blocks the build.

## How we solved it
Pointed the method-scoped exclusion at `place`. A class-wide match was rejected: it would hide a real CRLF case added later (same reasoning as 0049).

## Code before
```xml
<Method name="checkoutCod"/>
```

## Code after
```xml
<Method name="place"/>
```

## Prevention / lessons
Same lesson as 0049: when a logging line moves into a new method of a class with a method-scoped SpotBugs exclusion, update the exclusion in the same edit.

## Verification
`./mvnw -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify` is green after the change (spotbugs included); the full `./mvnw verify` ran green before the commit.
