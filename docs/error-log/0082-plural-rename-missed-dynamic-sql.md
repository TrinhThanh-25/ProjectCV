# 0082 — The plural table rename missed two table names built at run time

- **Date/time found:** 2026-12-04 15:55 (+07:00)
- **Date/time resolved:** 2026-12-04 16:05 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / tests for the table rename
- **Related issue / spec:** [ADR-0035](../adr/0035-plural-table-names.md)
- **Related commits:**
  - Introduced by: uncommitted (the rename script, before `50ce3aa`)
  - Fixed by: `50ce3aa` refactor: name tables in the plural (ADR-0034)
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
The first full `./mvnw verify` after renaming the singular tables failed with 1 failure and 3 errors. Two tests named tables in a form the rename's regex did not match: SessionCleanupIT passes a bare table name to a helper that prefixes `identity.`, and RegisterAndLoginIT reads `information_schema.columns` for `table_name = 'session'`.

```text
[ERROR]   SessionCleanupIT.codesAndTokensExpiredADayAgoAreDeleted:121->count:186 » BadSqlGrammar PreparedStatementCallback; bad SQL grammar [select count(*) from identity.email_verification_code where user_id = ?::uuid]
Caused by: org.postgresql.util.PSQLException: ERROR: relation "identity.email_verification_code" does not exist
[ERROR]   RegisterAndLoginIT.sessionStoresNoIp:284
[ERROR] Tests run: 308, Failures: 1, Errors: 3, Skipped: 0
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw verify` on fix/addresses-review, output above
- **Stack trace:** see above
- **Database state:** the table is `identity.email_verification_codes` after the rename
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The rename matched `identity.<table>` and `<prefix>_<table>_`. A name passed as a bare string literal (`count("email_verification_code", user)`) or compared as a catalog value (`table_name = 'session'`) has neither form.

## Risks it brings
Low: only tests were affected, and they failed loudly. The `information_schema` check would have weakened silently: its `noneMatch(... "ip")` passes on an empty column list. Only its `contains(...)` half caught the miss.

## How we solved it
Renamed the literals to `email_verification_codes`, `password_reset_tokens` and `sessions`. The full verify then passed. A grep for each old name as a quoted literal found no other uses (the `refresh_token` cookie name is not a table).

## Code before
```java
// file: SessionCleanupIT.java
assertThat(count("email_verification_code", user)).isZero();
// file: RegisterAndLoginIT.java
"... where table_schema = 'identity' and table_name = 'session'"
```

## Code after
```java
// file: SessionCleanupIT.java
assertThat(count("email_verification_codes", user)).isZero();
// file: RegisterAndLoginIT.java
"... where table_schema = 'identity' and table_name = 'sessions'"
```

## Prevention / lessons
When renaming a table, also grep for its bare name as a quoted literal, not only for its schema-qualified form.

## Verification
`./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
