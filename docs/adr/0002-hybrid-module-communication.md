# ADR-0002: Hybrid module communication (sync API calls + durable events)

- Status: Accepted
- Date: 2026-11-29

## Context
Some interactions need an answer immediately, such as validating a price or reserving stock at checkout. Others are side effects that should not couple modules, such as notifications and recommendations.

## Decision
- **Synchronous calls** to another module's `*Api` interface when the caller needs an answer now.
- **Domain events** for side effects after a state change:
  - handled by `@ApplicationModuleListener` (after commit, async)
  - made durable by the Spring Modulith Event Publication Registry on Postgres, which acts as an outbox
  - listeners are idempotent
- No message broker.
- Rules: [architecture.md](../standards/architecture.md#cross-module-communication).

## Rejected alternatives
- **Synchronous only:** couples transactions and lets the dependency graph grow.
- **Events only:** cannot answer queries that checkout needs immediately.
- **Kafka/RabbitMQ:** unnecessary for one process. The registry already gives durability.
