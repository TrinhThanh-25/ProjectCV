# 05: Move audit-shaped tests to their modules; one replay test per endpoint

**What to build:** tests live in the package of what they test; the idempotency mechanism is tested once.

**Blocked by:** 03, 04

**Status:** done

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q7, Q12.

- [ ] Move `idempotencytarget/*IdempotencyTargetIT` into each module; drop `@Tag("idempotency-target")`, `Targets` and stale MISSING_* Javadoc.
- [ ] Split `IdentityRulesIT`, `CatalogRulesIT`, `AuditEventsAndRulesIT` by owning module; drop "Audit tests" headers.
- [ ] Per endpoint keep one replay test plus its own behaviour (fresh presigned URL, anonymous scope, stored wrong code); the PR lists each removed test and the `IdempotencyIT`/`IdempotencyRaceIT` test that covers it.
- [ ] Update the enforcement tag in concurrency.md, Idempotent requests, to the new class names.

**Contended writes:** none new.

## Requirements → tests

| Requirement | Test |
|---|---|
| Mechanism (claim, replay, mismatch, expiry, race) | `IdempotencyIT`, `IdempotencyRaceIT` |
| Each keyed endpoint replays | one `*IdempotencyIT.retryReplays` per module |

## Removed tests and what covers them

Covering tests: `IdempotencyIT.retryReplaysStatusAndBody` (stored status and body replay, including after the resource changed), `IdempotencyRaceIT` (parallel same-key requests do the work once and answer alike).

| Removed | Covered by |
|---|---|
| `AddressIdempotencyIT`: ADR-42 concurrent creates | `IdempotencyRaceIT` |
| `AddressIdempotencyIT`: ADR-49 create replayed after delete | `IdempotencyIT` replay; ADR-41 create replay |
| `AvatarIdempotencyIT`: AVT-25 replay after newer assignment | AVT-22 replay + `IdempotencyIT` |
| `OptionIdempotencyIT`: OPT-38 concurrent creates; OPT-39 replay after newer change | `IdempotencyRaceIT`; OPT-35/36 replay |
| `ProductIdempotencyIT`: PRD-39, PUB-49 concurrent; PRD-44 replay after later edit; PUB-53, PUB-55 publish replays after hide/archive | `IdempotencyRaceIT`; PRD-43, PUB-46, PUB-54 replay |
| `VariantIdempotencyIT`: VAR-67 update replay after newer; STK-27 concurrent; STK-31 replay after newer | `IdempotencyRaceIT`; VAR-64, STK-26 replay |
| `EmailChangeReplayIdempotencyIT`: EMC-67 concurrent starts | `EmailChangeIdempotencyIT.parallelSameKeyIssuesOnce` |

Kept for their own behaviour: media fresh presigned URL, stored wrong password and wrong code, rename event count, Shop PUT and state actions. The per-module replay test keeps its original method name (`sameKey*`), not `retryReplays`.
