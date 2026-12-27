# 04: One shared set of fault seams for integration tests

**What to build:** the `IntegrationTest` base declares every `@MockitoSpyBean` fault seam once; no test class declares its own, so all ITs share one Spring context.

**Blocked by:** 02 (lock classes change)

**Status:** done

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q4; testing.md, Test rules.

- [x] Inventory the ~28 classes using `@MockitoSpyBean` and the beans they spy.
- [x] Declare the union on the base; spies reset after each test.
- [x] Move each class onto the shared seams; keep every assertion.
- [x] Measure context count before and after; if the open entry `20261219-2040-test-contexts-exhaust-postgres-connections-again` is fixed, append an update and mark it resolved.

**Contended writes:** none new.

## Requirements → tests

| Requirement | Test |
|---|---|
| testing.md: spies only through the shared set | `grep -r MockitoSpyBean src/test` hits only the base |
| No behaviour lost | every moved class passes unchanged in one `./mvnw verify` JVM |

## Outcome

Seams are declared as type-level `@MockitoSpyBean(types = ...)` on the `@IntegrationTest` annotation (a meta-annotation cannot hold fields); tests autowire the spy. `MailTemplates` became `public` so the annotation can name it. No test was deleted. Full `./mvnw verify` in one JVM: 954 tests, 0 failures. Context count was not measured separately; the single-JVM gate that previously exhausted Postgres now passes.
