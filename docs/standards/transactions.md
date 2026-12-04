# Transaction standards

Rationale: [ADR-0007](../adr/0007-single-local-transaction-for-checkout.md).

## Boundaries

- `@Transactional` goes on application service methods only (`internal.service`, and `platform`), one transaction per use case. Never on controllers, repositories, integration classes, or private methods. *(review; controllers and the web layer: `ArchitectureRulesTest` rules 13, 14)*
- `*QueryService` classes are annotated `@Transactional(readOnly = true)` at class level. Command methods override it per method. *(review)*
- A class never calls its own `@Transactional` method: self-invocation bypasses the proxy. *(review)*

## No I/O inside a transaction

- A DB transaction performs no network I/O: no MoMo HTTP calls, no S3 calls, no emails. *(review)*
- Pattern for external calls:
  1. Commit local state first (e.g. `PaymentAttempt` with status `PENDING`).
  2. Call the provider outside the transaction.
  3. Record the result in a second short transaction, or let the provider's callback (MoMo IPN) finish it.
- **Orchestrator and writer.** A use case with slow or external work (password hashing, a Google token check, an S3 call) is split into two services: an orchestrator with no `@Transactional` that does the slow work, and a writer whose short `@Transactional` methods do the database work. The split is needed because a class can't call its own transactional method (see [Boundaries](#boundaries)). Examples: `AuthService` and `AccountService`, `ConfirmImageService` and `ImageRecords`. Existing names stay as they are. *(review)*
- A write that relies on a check made before the external call asserts that check again in its own `WHERE` clause ([concurrency.md](concurrency.md#conditional-updates)). *(review)*

## Propagation and isolation

- Default propagation `REQUIRED`, default isolation `READ_COMMITTED`. *(review)*
- `REQUIRES_NEW` or a non-default isolation level needs a code comment stating why (e.g. recording a failed attempt that must survive rollback). *(review)*
- `SERIALIZABLE` is not used for contention. Contention is handled as described in [concurrency.md](concurrency.md). *(review)*

## Rollback

- Domain exceptions extend `RuntimeException`. Services declare no checked exceptions. *(review)*
- A transactional method never catches and swallows an exception. Let it propagate. *(review)*

## Tests

Integration tests are not wrapped in `@Transactional`. See [testing.md](testing.md#infrastructure).

## Planned

- **Checkout** (the `order` module is not built yet). One local transaction covers checkout's critical section, across modules through their `*Api` calls: validate the cart, reserve stock, redeem the voucher, create the checkout and its per-shop orders. Everything after commit runs through events: clearing the cart, initiating MoMo payment, notifications. If payment never arrives, a scheduled expiry job releases reservations and voucher usage after the MoMo payment timeout of 15 minutes. COD orders confirm immediately.
- `ArchitectureRulesTest` checks the `@Transactional` placement in [Boundaries](#boundaries) (engineering-foundation Phase 4, [architecture.md](architecture.md#planned)).
