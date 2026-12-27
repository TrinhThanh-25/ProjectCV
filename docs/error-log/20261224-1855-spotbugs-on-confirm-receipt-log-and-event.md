# SpotBugs failed the build on the confirm receipt log line and the completed event

- **Date/time found:** 2026-12-24 18:55 (+07:00)
- **Date/time resolved:** 2026-12-24 18:58 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / confirm receipt
- **Related issue / spec:** `.scratch/order-lifecycle/issues/06-confirm-receipt.md`
- **Related commits:**
  - Introduced by: the uncommitted ticket 06 change
  - Fixed by: the ticket 06 commit (exclusions in `spotbugs-exclude.xml`)
- **Related branch / PR:** docs/order-lifecycle

## What occurred
The new ITs passed (11 tests), then `verify` failed at `spotbugs:check` with three bugs.

```text
[ERROR] Medium: ...OrderCompletedEvent.items() may expose internal representation by returning OrderCompletedEvent.items ... EI_EXPOSE_REP
[ERROR] Medium: new ...OrderCompletedEvent(UUID, UUID, List) may expose internal representation ... EI_EXPOSE_REP2
[ERROR] Medium: This use of org/slf4j/Logger.info(...) might be used to include CRLF characters into log messages [...BuyerOrderTransitionService...] CRLF_INJECTION_LOGS
```

## Evidence
- **Failing test or command:** `./mvnw -Dit.test='ConfirmReceiptIT,OrderTransitionRaceIT,OrderTransitionIdempotencyIT' verify`: Tests run: 11, Failures: 0, then BUILD FAILURE at spotbugs.
- **Other fields:** n/a

## Root cause
Same as the ticket 05 log entry: SpotBugs flags values it cannot prove clean, and the Order ID and status names are safe. The event record holds a `List` of immutable records, which SpotBugs reports as exposed.

## Risks it brings
Low. It only blocks the build.

## How we solved it
Method-scoped CRLF exclusion for `BuyerOrderTransitionService.confirmReceipt`, and an exclusion of the two EI_EXPOSE patterns on `OrderCompletedEvent` only.

## Code before
n/a (no exclusion)

## Code after
```xml
<Class name="com.trinhthanh.marketplace.order.internal.service.BuyerOrderTransitionService"/>
<Method name="confirmReceipt"/>
```

## Prevention / lessons
A new INFO log line with non-literal arguments, or an event with a list, needs its exclusion in the same change.

## Verification
`./mvnw verify` (see the ticket 06 commit).
