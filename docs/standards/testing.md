# Testing standards

## Test types

| Type | Scope | Tooling |
|---|---|---|
| Unit | Real domain logic only: entity behaviour and state machines, `Money`, pricing and voucher calculations. No Spring context. | JUnit 6 (as managed by Spring Boot), AssertJ |
| Module integration | One module bootstrapped with its real repositories. `platform` is infrastructure and runs for real. Other modules' `*Api` are mocked. Published events are verified. | `@ApplicationModuleTest`, Modulith `Scenario` |
| Persistence | Custom queries, projections, constraints, N+1 guards, Flyway migrations | Testcontainers Postgres |
| API | Status codes, Problem Details bodies, auth rules, ownership 404s. Security enabled. | `MockMvc` / `RestTestClient` |
| End-to-end flow | The full app across modules | `@SpringBootTest`, Testcontainers Postgres, MinIO |
| Concurrency | One race test per contended write path (see [Required tests](#required-tests)) | Parallel threads, real Postgres |
| Architecture | Module boundaries and the [layering rules](architecture.md#layering-rules) | `ModularityTest`, `ArchitectureRulesTest` |

## Unit vs integration split

The class-name suffix decides which Maven plugin runs a test. *(auto: `TestNamingConventionTest`)*

| Suffix | What it covers | Runs in |
|---|---|---|
| `*Test` | Unit and architecture tests: no Spring context, no containers | Surefire, `test` phase |
| `*IT` | Everything that starts a Spring context or a container: module integration, persistence, API, end-to-end, concurrency | Failsafe, `integration-test` / `verify` phases |

JaCoCo merges both runs into one coverage report.

## Test rules

- Most coverage SHOULD come from module integration and API tests.
- Mockito is used only at module API boundaries. Query behaviour is tested against real Postgres, never with mocked repositories. *(review)*
- The database in tests is always Postgres via Testcontainers. H2 is not used. *(review)*

## Required tests

These MUST accompany the change that introduces the behaviour. *(review; each ticket lists them, see [specs.md](specs.md#tickets))*

- **Bug fix:** a test that fails without the fix, written first.
- **Ownership rule:** a negative API test (another user gets 404).
- **Secured endpoint:** a request without a token gets 401.
- **Contended write path:** a race test. A contended write path is any write whose correctness depends on a condition read earlier: a status, a count, a threshold, or uniqueness. The race test:
  - starts the competing requests together on a shared start barrier, so the losing interleaving actually happens;
  - for a threshold (a lockout, a cap, stock), sends more parallel requests than the threshold;
  - asserts the invariant and the state after every request has finished.
- **Event listener:** a test that delivering the same event twice leaves the same state.
- **Heavy read endpoint:** an N+1 guard asserting the query count with `QueryCounter`. A heavy read endpoint is one that returns a list or a page, or a resource built from more than one table.
- **Paginated endpoint:** a test of the `size` limit and the sort whitelist.

TDD for new features is recommended (SHOULD), not required.

## Test integrity

Decision: [ADR-0027](../adr/0027-spec-structure-and-test-integrity.md). *(review)*

- A failing test MUST NOT be made green by deleting it, skipping or disabling it (`@Disabled`, `assumeTrue`, commenting it out, excluding it in the build), or weakening its assertions.
- Fix the code. If the test itself is wrong, say why in the commit message or PR description, correct the test so it still checks the behaviour, and tell the user before continuing.
- A flaky test is fixed or quarantined with a linked issue. It is not silently retried or removed.
- Coverage gates are met with real tests, not by excluding packages.
- A PR whose diff removes or disables a test states the reason.

## Infrastructure

- **Containers:** singleton Testcontainers, one Postgres per JVM, wired with `@ServiceConnection`, and one MinIO per JVM, wired with a `DynamicPropertyRegistrar` ([ADR-0032](../adr/0032-minio-from-chainguard-pinned-by-digest.md)). Shared test support lives in the `testsupport` package.
- **Database state:** tables are truncated between tests. Tests are never wrapped in `@Transactional`, because rollback hides commit-time behaviour such as after-commit events, constraint checks, and flush errors. *(review)*
- **Time:** a fixed `Clock` bean (`TestClock`) makes time-dependent logic deterministic.

## Style

- Test names are `@DisplayName` sentences. *(review)*
- Each test has given / when / then sections and tests one behaviour. *(review)*
- Test classes mirror the production package. *(review)*

## Gates

- **Coverage:** JaCoCo, ≥ 80% line and ≥ 70% branch coverage overall, excluding config and DTO packages. It is the only coverage gate ([ADR-0038](../adr/0038-quality-gate-stack.md)). *(auto: `jacoco-maven-plugin` check in `./mvnw verify`)*
- **OpenAPI drift:** see [api.md](api.md#openapi-contract).
- PIT mutation testing runs nightly (`nightly-pit.yml`) for information. It is not a gate.

## Planned

Engineering-foundation Phase 4 adds these. Until then the rules above stay as tagged.

- A generic `SecuredEndpointsIT` sends a request without a token to every handler mapping that the security config does not make public, and expects 401. It turns the secured-endpoint row of [Required tests](#required-tests) into *(auto)*, and per-endpoint 401 tests are no longer needed.
- A shared start-barrier helper for race tests in `testsupport`, reusing what the existing race ITs (`SuspensionRaceIT`, `AddressCapIT`) already do.
- **Test data builders** in a `testFixtures` package (e.g. `aProduct().withVariants(3).build()`). No SQL dump fixtures (the demo seeder is separate, see [delivery.md](delivery.md#environments)).
- **End-to-end flow:** register → browse → cart → checkout → IPN → order confirmed → review, with WireMock for MoMo, once those modules exist.
