# Testing standards

Rationale: [ADR-0027](../adr/0027-spec-structure-and-test-integrity.md), [ADR-0038](../adr/0038-quality-gate-stack.md).

## Test types

| Type | Scope | Tooling |
|---|---|---|
| Unit | Real domain logic only: entity behaviour and state machines, value objects, calculations. No Spring context. | JUnit (as managed by Spring Boot), AssertJ |
| Integration | The full application context with real infrastructure: persistence, API, events, cross-module flows | `@SpringBootTest`, Testcontainers Postgres and MinIO |
| API | Status codes, Problem Details bodies, auth rules, ownership 404s, with security enabled | `MockMvc` / `RestTestClient`, inside an integration test |
| Concurrency | One race test per contended write path ([Required tests](#required-tests)) | Parallel threads, real Postgres |
| Architecture | Module boundaries and the [layering rules](architecture.md#layering-rules) | `ModularityTest`, `ArchitectureRulesTest` |

- Integration tests start the full context by default. `@ApplicationModuleTest` MAY be used where bootstrapping one module is enough. *(review)*

## Unit vs integration split

The class-name suffix decides which Maven plugin runs a test. *(auto: `TestNamingConventionTest`)*

| Suffix | What it covers | Runs in |
|---|---|---|
| `*Test` | Unit and architecture tests: no Spring context, no containers | Surefire, `test` phase |
| `*IT` | Everything that starts a Spring context or a container | Failsafe, `integration-test` / `verify` phases |

JaCoCo merges both runs into one coverage report.

## Test rules

- Most coverage SHOULD come from integration and API tests.
- Mockito mocks only at module API boundaries. Queries are tested against real Postgres, never with mocked repositories. *(review)*
- A fault-injection or interleaving test (fail a step, or hold it while a competing request runs) MAY spy an internal bean, but only through the shared set of fault seams declared on the `IntegrationTest` base, so every integration test shares one Spring context. A test never declares its own `@MockitoSpyBean`. *(review)*
- Test data owned by `identity` is seeded with SQL only through `testsupport/IdentityDb`, so `identity`'s column names live in one test file. Seeding over HTTP (register, captured mail, verify) was rejected because it slows every integration test (decided 2026-12-20). *(review)*
- The test database is always Postgres via Testcontainers. No H2. *(review)*
- Assertions use AssertJ only: no Hamcrest matchers, no JUnit `assertEquals`. *(review)*
- An asynchronous outcome is awaited with Awaitility, never with `Thread.sleep`. *(review)*

## Required tests

These accompany the change that introduces the behaviour. *(review; each ticket lists them, see [specs.md](specs.md#tickets))*

- **Bug fix:** a test that fails without the fix, written first.
- **Ownership rule:** a negative API test where another user gets 404.
- **Secured endpoint:** a request without a token gets 401. `SecuredEndpointsIT` checks this for every mapped endpoint that is not public, so a new endpoint needs no test of its own, and a new public endpoint is added to its list. *(auto: `SecuredEndpointsIT`)*
- **Contended write path:** a race test. A contended write path is any write whose correctness depends on a condition read earlier: a status, a count, a threshold, or uniqueness. The race test:
  - starts the competing requests together on a shared start barrier (`RaceSupport.raceAll`);
  - for a threshold (a lockout, a cap, stock), sends more parallel requests than the threshold;
  - asserts the invariant and the state after every request has finished.
- **Event listener:** delivering the same event twice leaves the same state.
- **Heavy read endpoint:** an N+1 guard asserting the query count with `QueryCounter`. A heavy read endpoint returns a list or a page, or a resource built from more than one table.
- **Paginated endpoint:** a test of the `size` limit and the sort whitelist.

TDD for new features SHOULD be used, and is not required.

## Test integrity

Decision: [ADR-0027](../adr/0027-spec-structure-and-test-integrity.md). *(review)*

- A failing test is never made green by deleting it, skipping or disabling it (`@Disabled`, `assumeTrue`, commenting it out, excluding it in the build), or weakening its assertions.
- Fix the code. If the test itself is wrong, say why in the commit message or PR description, correct the test so it still checks the behaviour, and tell the user before continuing.
- A flaky test is fixed or quarantined with a linked issue, never silently retried or removed.
- Coverage gates are met with real tests, not by excluding packages.
- A PR whose diff removes or disables a test states the reason.

## Infrastructure

- Singleton Testcontainers: one Postgres per JVM wired with `@ServiceConnection`, and one MinIO per JVM wired with a `DynamicPropertyRegistrar` ([ADR-0032](../adr/0032-minio-from-chainguard-pinned-by-digest.md)). *(review)*
- Shared test support lives in the `testsupport` package. *(review)*
- Tables are truncated between tests. Tests are never wrapped in `@Transactional`, because rollback hides commit-time behaviour (after-commit events, constraint checks, flush errors). *(review)*
- A fixed `Clock` bean (`TestClock`) makes time-dependent logic deterministic. *(review)*

## Style

- Test names are `@DisplayName` sentences. *(review)*
- Each test has given / when / then sections and tests one behaviour. *(review)*
- Test classes mirror the production package. *(review)*

## Gates

- **Coverage:** JaCoCo, ≥ 80% line and ≥ 70% branch overall, excluding config and DTO packages and the application entry-point class, which holds only framework startup logic (`MarketplaceApplication`). It is the only coverage gate ([ADR-0038](../adr/0038-quality-gate-stack.md)). *(auto: `jacoco-maven-plugin` check in `./mvnw verify`)*
- **OpenAPI drift:** see [api.md](api.md#openapi-contract).
- PIT mutation testing runs nightly (`nightly-pit.yml`) for information. It is not a gate.

## Planned

- **Test data builders** in a `testFixtures` package (`aProduct().withVariants(3).build()`). No SQL dump fixtures.
- **End-to-end flow:** register → browse → cart → checkout → IPN → Order confirmation → review, with WireMock for MoMo, once those modules exist.
