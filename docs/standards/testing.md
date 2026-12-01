# Testing standards

## Test types

| Type | Scope | Tooling |
|---|---|---|
| Unit | Real domain logic only: entity behaviour and state machines, `Money`, pricing and voucher calculations, mappers. No Spring context. | JUnit 6 (as managed by Spring Boot), AssertJ |
| Module integration | One module bootstrapped with its real repositories. Other modules' `*Api` are mocked. Published events are verified. | `@ApplicationModuleTest`, Modulith `Scenario` |
| Persistence | Custom queries, projections, constraints, N+1 guards, Flyway migrations | Testcontainers Postgres |
| API | Status codes, Problem Details bodies, auth rules, ownership 404s. Security enabled. | `MockMvc` / `RestTestClient` |
| End-to-end flow | Full app: register → browse → cart → checkout → IPN → order confirmed → review | `@SpringBootTest`, Testcontainers Postgres, MinIO, WireMock (MoMo) |
| Concurrency | One test per hot spot in [concurrency.md](concurrency.md) | Parallel threads, real Postgres |
| Architecture | Module boundaries + the 20 rules in [architecture.md](architecture.md#layering-rules) | `ApplicationModules.verify()`, ArchUnit |

## Unit vs integration split

The class-name suffix decides which Maven plugin runs a test. *(auto: ArchUnit rule on test classes)*

| Suffix | What it covers | Runs in |
|---|---|---|
| `*Test` | Unit and architecture tests: no Spring context, no containers | Surefire, `test` phase |
| `*IT` | Everything that starts a Spring context or a container: module integration, persistence, API, end-to-end, concurrency | Failsafe, `integration-test` / `verify` phases |

JaCoCo merges both runs into one coverage report.

## Test rules

- Most coverage SHOULD come from module integration and API tests.
- Mockito is used only at module API boundaries. Query behaviour is tested against real Postgres, never with mocked repositories.
- The database in tests is always Postgres via Testcontainers. H2 is not used.

## Required tests

These MUST accompany the change that introduces the behaviour:

- **Bug fix:** a test that fails without the fix, written first.
- **Ownership rule:** a negative API test (another user gets 404).
- **Contended write path:** a concurrency test.
- **Event listener:** a test that delivering the same event twice leaves the same state.
- **Heavy read endpoint:** an N+1 guard asserting the query count.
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

- **Containers:** singleton Testcontainers, one Postgres per JVM, wired with `@ServiceConnection`, and one MinIO per JVM, wired with a `DynamicPropertyRegistrar` ([ADR-0032](../adr/0032-minio-from-chainguard-pinned-by-digest.md)).
- **Database state:** tables are truncated between tests. Tests are never wrapped in `@Transactional`, because rollback hides commit-time behaviour such as after-commit events, constraint checks, and flush errors.
- **Test data:** builders in a `testFixtures` package (e.g. `aProduct().withVariants(3).build()`). No SQL dump fixtures (the demo seeder is separate, see [delivery.md](delivery.md#environments)).
- **Time:** a fixed `Clock` bean makes time-dependent logic deterministic.

## Style

- Test names are `@DisplayName` sentences. *(review)*
- Each test has given / when / then sections and tests one behaviour. *(review)*
- Test classes mirror the production package. *(review)*

## Gates

- **JaCoCo:** ≥ 80% line and ≥ 70% branch coverage overall, excluding config and DTO packages. Fails the build. *(auto)*
- **PIT mutation testing:** runs nightly on the `order`, `inventory` and `promotion` domain packages. Reported, never blocking. *(auto, nightly)*
- **OpenAPI drift test:** see [api.md](api.md#openapi-contract). *(auto)*
