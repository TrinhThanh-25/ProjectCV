# Transaction standards

Rationale: [ADR-0007](../adr/0007-single-local-transaction-for-checkout.md).

## Boundaries

- `@Transactional` goes on application service methods only, one transaction per use case. *(auto: ArchUnit rules 13, 14; review)*
  - Never on controllers, repositories, or private methods.
- `*QueryService` classes are annotated `@Transactional(readOnly = true)` at class level. Command methods override it per method. *(review)*
- A class never calls its own `@Transactional` method: self-invocation bypasses the proxy. *(review)*

## No I/O inside a transaction

- A DB transaction performs no network I/O: no MoMo HTTP calls, no S3 calls, no emails. *(review)*
- Pattern for external calls:
  1. Commit local state first (e.g. `PaymentAttempt` with status `PENDING`).
  2. Call the provider outside the transaction.
  3. Record the result in a second short transaction, or let the provider's callback (MoMo IPN) finish it.

## Checkout

- One local transaction covers checkout's critical section, across modules through their `*Api` calls:
  - validate the cart
  - reserve stock
  - redeem the voucher
  - create the checkout and its per-shop orders
- Everything after commit runs through events: clearing the cart, initiating MoMo payment, notifications.
- If payment never arrives, a scheduled expiry job releases reservations and voucher usage after the MoMo payment timeout of 15 minutes.
- COD orders confirm immediately.

## Propagation and isolation

- Default propagation `REQUIRED`, default isolation `READ_COMMITTED`. *(review)*
- `REQUIRES_NEW` or a non-default isolation level needs a code comment stating why (e.g. recording a failed attempt that must survive rollback). *(review)*
- `SERIALIZABLE` is not used for contention. Contention is handled as described in [concurrency.md](concurrency.md). *(review)*

## Rollback

- Domain exceptions extend `RuntimeException`. Services declare no checked exceptions. *(review)*
- A transactional method never catches and swallows an exception. Let it propagate. *(review)*

## Tests

Integration tests are not wrapped in `@Transactional`. See [testing.md](testing.md#infrastructure).
