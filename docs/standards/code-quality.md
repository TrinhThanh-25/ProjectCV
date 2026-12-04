# Code quality standards

## Formatting

- **Java:** formatted with Spotless + Palantir Java Format, which also orders and prunes imports. *(auto: `spotless:check` in CI check 1; `spotless:apply` in the lefthook pre-commit hook)*
- **Other files** (YAML, SQL, Markdown): formatted according to `.editorconfig`. *(review)*

## Compiler and analysers

Rationale: [ADR-0038](../adr/0038-quality-gate-stack.md).

- **Compiler:** `-Xlint:all -Werror`, excluding only `processing` and `serial`. *(auto: `maven-compiler-plugin`)*
- **Error Prone:** compile-time bug patterns. *(auto: `maven-compiler-plugin`)*
- **NullAway** (an Error Prone plugin, level ERROR): *(auto: `maven-compiler-plugin`)*
  - Every package is annotated `@NullMarked` (JSpecify), so non-null is the default.
  - Nullable values are marked `@Nullable`.
- **SpotBugs + FindSecBugs:** bytecode and security patterns. *(auto: `spotbugs:check` in CI check 1)*

PMD, Checkstyle and SonarQube are not used.

## Suppressions

Every `@SuppressWarnings` or analyser exclusion carries a comment explaining why. *(review)*

## Lombok

- `@Slf4j` is allowed everywhere.
- `@Data` and `@SneakyThrows` are banned.
- Which annotations entities may use is defined in [persistence.md](persistence.md#entities).
- DTOs and events are Java records, not Lombok classes.

*(review)*

## Mapping

A response record maps from its source with a static factory on the record named `from`: `AddressResponse.from(view)`. Existing `of(...)` factories (`AdminUserResponse::of`) are legacy. No mapping library. Rationale: [ADR-0039](../adr/0039-dto-mapping-by-record-factories.md). *(review)*

## Dependency injection

Constructor injection only: [architecture.md](architecture.md#layering-rules) rule 15.
