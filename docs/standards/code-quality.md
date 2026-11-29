# Code quality standards

## Formatting

- **Java:** formatted with Spotless + Palantir Java Format, which also orders and prunes imports. *(auto: `spotless:check` in CI; `spotless:apply` in pre-commit)*
- **Other files** (YAML, SQL, Markdown): formatted according to `.editorconfig`. *(config)*

## Compiler and analysers

All of these fail the build. *(auto)*

- **Compiler:** `-Xlint:all -Werror`, excluding only `processing` and `serial` where needed.
- **Error Prone:** compile-time bug patterns.
- **NullAway** (an Error Prone plugin, level ERROR):
  - Every package is annotated `@NullMarked` (JSpecify), so non-null is the default.
  - Nullable values are marked `@Nullable`.
- **SpotBugs + FindSecBugs:** bytecode and security patterns.
- **SonarQube Cloud quality gate** on new code: 0 new bugs, 0 new vulnerabilities, coverage ≥ 80%, duplication < 3%. A required PR check.

PMD and Checkstyle are not used.

## Suppressions

Every `@SuppressWarnings`, `// NOSONAR` or analyser exclusion carries a comment explaining why. *(review)*

## Lombok

- `@Slf4j` is allowed everywhere.
- `@Data` and `@SneakyThrows` are banned.
- Which annotations entities may use is defined in [persistence.md](persistence.md#entities).
- DTOs and events are Java records, not Lombok classes.

*(review)*

## Mapping

Entity ↔ DTO mapping uses MapStruct with `unmappedTargetPolicy = ERROR`. *(auto: compile fails on an unmapped field)*

## Dependency injection

Constructor injection only. *(auto: ArchUnit rule 15)*
