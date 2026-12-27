# SpotBugs failed the build on the new Order transition log line

- **Date/time found:** 2026-12-24 17:45 (+07:00)
- **Date/time resolved:** 2026-12-24 17:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / seller confirm and ship
- **Related issue / spec:** `.scratch/order-lifecycle/issues/05-seller-confirm-and-ship.md`
- **Related commits:**
  - Introduced by: the uncommitted ticket 05 change (`SellerOrderTransitionService.settle`)
  - Fixed by: the ticket 05 commit (exclusion added in `spotbugs-exclude.xml`)
- **Related branch / PR:** docs/order-lifecycle

## What occurred
The new ITs passed (11 tests), then `verify` failed at `spotbugs:check` on the INFO line that logs each transition.

```text
[ERROR] Medium: This use of org/slf4j/Logger.info(Ljava/lang/String;[Ljava/lang/Object;)V might be used to include CRLF characters into log messages [...SellerOrderTransitionService...] At SellerOrderTransitionService.java:[line 78] CRLF_INJECTION_LOGS
```

## Evidence
- **Failing test or command:** `./mvnw -Dit.test='SellerOrderTransitionIT,OrderTransitionRaceIT,OrderTransitionIdempotencyIT' verify`: Tests run: 11, Failures: 0, then BUILD FAILURE at spotbugs.
- **Other fields:** n/a

## Root cause
SpotBugs flags any logged value it cannot prove clean. The values are the Order ID (a UUID) and two status enum names, so there is no real injection, but no exclusion covered the new class.

## Risks it brings
Low. It only blocks the build.

## How we solved it
Added a method-scoped exclusion for `SellerOrderTransitionService.settle`, with the reason. A class-wide match was rejected (same reasoning as 0049).

## Code before
n/a (no exclusion)

## Code after
```xml
<Class name="com.trinhthanh.marketplace.order.internal.service.SellerOrderTransitionService"/>
<Method name="settle"/>
```

## Prevention / lessons
A new INFO log line with non-literal arguments needs its exclusion in the same change.

## Verification
`./mvnw verify` (see the ticket 05 commit).
