# Code quality standards

## Formatting

- **Java:** formatted with Spotless + Palantir Java Format, which also orders and prunes imports. *(auto: `spotless:check` in CI check 1; `spotless:apply` in the lefthook pre-commit hook)*
- **Other files** (YAML, SQL, Markdown) follow `.editorconfig`. *(review)*

## Compiler and analysers

Rationale: [ADR-0038](../adr/0038-quality-gate-stack.md).

- **Compiler:** `-Xlint:all -Werror`, excluding only `processing` and `serial`. *(auto: `maven-compiler-plugin`)*
- **Error Prone:** compile-time bug patterns. *(auto: `maven-compiler-plugin`)*
- **NullAway** (an Error Prone plugin, level ERROR): *(auto: `maven-compiler-plugin`)*
  - Every package is annotated `@NullMarked` (JSpecify), so non-null is the default.
  - Nullable values are marked `@Nullable`.
- **SpotBugs + FindSecBugs:** bytecode and security patterns. *(auto: `spotbugs:check` in CI check 1)*
- PMD, Checkstyle and SonarQube are not used.

## Suppressions

- Every `@SuppressWarnings` or analyser exclusion carries a comment explaining why. *(review)*

## Lombok

- Lombok is allowed only as listed here: `@Slf4j` anywhere, and `@Getter` and `@NoArgsConstructor(access = PROTECTED)` on entities ([persistence.md](persistence.md#entities)). *(review)*
- DTOs and events are Java records, not Lombok classes. *(review)*

## Mapping

- A response record maps from its source with a static factory on the record named `from` (`AddressResponse.from(view)`). Existing `of(...)` factories are legacy ([ADR-0039](../adr/0039-dto-mapping-by-record-factories.md)). *(review)*
- No mapping library. *(review)*

## Language rules

- `Optional` is used only as a return type, never as a field or parameter. *(auto: `ArchitectureRulesTest.noOptionalFields`, `noOptionalParameters`)*
- Time is read from the injected `Clock`. No no-argument `now()` call. *(auto: `ArchitectureRulesTest.timeComesFromTheClock`)*
- Constructor injection only: [architecture.md](architecture.md#layering-rules) rule 15.

## Javadoc

- Every public `*Api` type and method has Javadoc. *(review)*
- Elsewhere, Javadoc or a comment only where the *why* isn't obvious. *(review)*
- Every Javadoc starts with a summary sentence. *(auto: Error Prone `MissingSummary` under `-Werror`)*

## Logging

- `ERROR` only for unexpected failures (the 500 path). *(review)*
- `WARN` for a recoverable abnormal state. *(review)*
- `INFO` for one line per significant background or state event. *(review)*
- An exception is either logged or rethrown, never both. *(review)*
- What a log line may carry: [security.md](security.md#logs).
