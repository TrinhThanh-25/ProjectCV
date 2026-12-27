# A keyed request that catches a unique violation and continues runs SQL on an aborted transaction

- **Date/time found:** 2026-12-19 17:41 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** platform / idempotency (affects shop, identity)
- **Found by:** transaction-locking review on `docs/idempotency-rules` (`.scratch/transaction-locking-review/report.md`, row 11)
- **Fixed by:** `fix(shop,identity): keyed Shop create and Email change proof own their transaction` (`.scratch/architecture-resurvey-3` ticket 01)

## What
`IdempotentExecutionFilter` wraps the whole request in one transaction (`src/main/java/com/trinhthanh/marketplace/platform/internal/idempotency/IdempotentExecutionFilter.java:50`). `ShopWriter.insert` and `EmailChangeWriter.check` then join it instead of owning one. After a unique violation, Postgres aborts the transaction, and the catch blocks keep issuing SQL on it:
- `ShopService.create` with a key and a taken name: `answer` queries `existsByOwnerId` (`shop/internal/service/ShopService.java:77`), so 500 instead of 409 `SHOP_NAME_TAKEN`. A slug race retries at `:42` on the aborted transaction.
- `EmailChangeService.prove` with a key after the address was taken: `discard` (`identity/internal/service/verification/EmailChangeService.java:78`), so 500 instead of 409 `IDENTITY_EMAIL_TAKEN`.
Without a key each attempt has its own transaction, so it works.

## Root cause
The filter's outer transaction changes the propagation of every service under it. The catch-and-continue pattern assumed the writer owned its transaction. No standard or test covers keyed requests on paths that hit a unique violation.

## Fix
Not done. Smallest: `Propagation.NESTED` (a savepoint) on `ShopWriter.insert` and `EmailChangeWriter.check`, with the comment transactions.md asks for, or decide the answer from the constraint name with no query. Guard it with a keyed test of each path (taken name, then expect 409).

## Lesson
A service that catches a database exception and continues must own its transaction or a savepoint. Add this to transactions.md next to the idempotency filter.

## Update 2026-12-22
Fixed by moving the key into the writers, not by a savepoint. `ShopWriter.insert` and `EmailChangeWriter.check` claim the key (scopes `shop-create`, `email-change-proof`) in their own transaction, so a caught violation leaves the service free to query, retry or discard in a fresh one. Both endpoints left `@Idempotent`, and `Idempotent.refusals` is deleted. Guarded by `ShopIdempotencyIT.keyedTakenNameIs409`, `ShopIdempotencyIT.keyedSecondShopIs409`, `ShopNameRaceIT.keyedFoldedNamesBothCreate` and `EmailChangeReplayIdempotencyIT.keyedProofOfATakenAddressIs409`; each answered 500 before the fix. transactions.md now carries the lesson.
