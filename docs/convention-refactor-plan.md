# Convention adoption plan

## Authorized scope

Review main/test code, migrations, configuration, and related documentation. Refactor and
fix evidenced defects while preserving HTTP contracts. Timestamp schemas may be simplified
in the initial development migrations by explicit owner request; existing databases remain
untouched. Tests use disposable infrastructure. No concurrency tests.
Admin placeholders and simulated payment remain incomplete rather than being implemented.

## Maximum three validation rounds

1. Establish baseline; inspect domain boundaries, naming, converters, validators, persistence,
   security, and test support. Fix safe convention violations and evidenced defects.
2. Validate corrections with targeted tests and the broad unit/slice suite; inspect repository,
   integration/API/E2E behavior using disposable PostgreSQL. Correct remaining scoped issues.
3. Rerun checks justified by remaining failures or new corrections; record unresolved issues
   rather than claiming all conventions are satisfied.

## Tasks

- [x] Capture baseline unit/slice results and inspect test isolation (909 passed).
- [x] Review controller/DTO boundaries and service ownership/naming; preserve HTTP semantics.
- [x] Review converters/validators; record remaining query-callback gap in completion report.
- [x] Review entity/repository/fetch/transaction/locking structure; no concurrency proof claimed.
- [x] Review media/storage, configuration, Docker, and migrations; Docker image not built.
- [x] Replace wildcard imports without removing existing scenarios; normalize import ordering.
- [x] Confirm historical timestamp timezone and permission to change timestamp JSON contracts.
- [x] Adopt Instant/TIMESTAMPTZ directly in the initial schema; verify fresh schema and timestamp persistence.
- [x] Run unit/slice and integration/API/E2E checks; no concurrency tests.
- [x] Record changes, exact validation, gaps, and scope limits in convention-refactor-report.md.

## Confirmed time policy

The current development schema defines Instant/TIMESTAMPTZ from initialization. Legacy
conversion infrastructure has been removed by explicit owner request. Verification uses
disposable databases; existing crawler data remains untouched. Birth dates retain the
existing LocalDateTime contract. See absolute-timestamps.md for database recreation guidance.

## Validation rounds

1. Baseline: 909 unit/slice tests passed. Timestamp/refactor validation found an outdated
   JSON timestamp assertion; compiler feedback identified Instant arithmetic changes in fixtures.
2. 916 unit/slice tests passed. 406 integration/API/E2E invocations found five issues:
   three JDBC Instant bindings, seed-role fixture duplication, and a schema assertion that
   accidentally included Flyway's internal timestamp. All five were corrected.
3. Maven verify passed 916 unit/slice tests, packaged app.jar, and passed 386/406 integration
   invocations. Twenty admin invocations exposed initialization order in the repaired fixture.
   permissions was initialized before persist; the four affected AdminControllerIT classes
   were rerun (38 invocations, all passed). Latest reports cover 406 integration invocations
   with no failures/errors/skips. The original verify log remains a failed run; it is not
   retrospectively described as a one-shot successful verify.

Three logical review/correction rounds are complete. Remaining gaps are explicitly recorded,
not silently marked fixed. This is convention adoption with structural/source checks and
existing test evidence, not a proof of all business requirements or query performance.
