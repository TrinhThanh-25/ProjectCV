# 20261225-0054 — A new rate-limit IT with its own Spring context exhausted Postgres connections

- **Date/time found:** 2026-12-25 00:30 (+07:00)
- **Date/time resolved:** 2026-12-25 00:54 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** promotion / voucher Claim
- **Related issue / spec:** `.scratch/vouchers/issues/04-voucher-wallet-and-claim.md`
- **Related commits:**
  - Introduced by: uncommitted (ticket 04 work, `VoucherClaimRateLimitIT`)
  - Fixed by: the ticket 04 commit
- **Related branch / PR:** feat/vouchers

## What occurred
`./mvnw verify` failed. `VoucherClaimRateLimitIT` could not load its context, and every IT that ran after it (including the existing `PublicVoucherListIT`) timed out at 30 s. The unit tests (295) passed; the same ITs passed when run alone.

```text
FlywaySqlUnableToConnectToDbException: Unable to obtain connection from database: FATAL: sorry, too many clients already
```

## Evidence
- **Failing command:** `./mvnw verify` (full run); `./mvnw -Dit.test='Voucher*IT' verify` was green.
- **Test output:** `target/failsafe-reports/...VoucherClaimRateLimitIT.txt`, `PSQLException: FATAL: sorry, too many clients already`.

## Root cause
The IT used `@TestPropertySource(properties = "...voucher-claim-user.requests=10")`, which differs from every other context, so Spring built and cached one more context. Each cached context keeps its own Hikari pool, and one more pool went past the test Postgres `max_connections`. The trigger is the extra context; the cause is the connection budget, as in entry 0016.

## Risks it brings
Any new IT with distinct properties can fail the whole suite late, and the failures show up in unrelated tests. Likely to recur, low impact (CI red, no production effect).

## How we solved it
`VoucherClaimRateLimitIT` and the existing `CheckoutRateLimitIT` now carry the same two property overrides, so they share one cached context. No test was weakened: both still assert the production limit of 10. Rejected: `@DirtiesContext` (not used anywhere in the repo) and raising `max_connections`.

## Code before
```java
@TestPropertySource(properties = "marketplace.rate-limit.limits.voucher-claim-user.requests=10")
```

## Code after
```java
@TestPropertySource(
        properties = {
            "marketplace.rate-limit.limits.checkout-user.requests=10",
            "marketplace.rate-limit.limits.voucher-claim-user.requests=10"
        })
```

## Prevention / lessons
Production-value limit ITs must use the identical `@TestPropertySource` to share one context. A new limit IT adds its property to that shared list.

## Verification
`./mvnw verify` green (295 unit, 1268 total tests).
