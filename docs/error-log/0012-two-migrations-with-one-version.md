# 0012 — Two sessions created a Flyway migration with the same version

- **Date/time found:** 2026-12-01 03:00 (+07:00)
- **Date/time resolved:** 2026-12-01 03:05 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / addresses
- **Related issue / spec:** `.scratch/addresses/issues/01-save-and-list-addresses.md`
- **Related commits:**
  - Introduced by: uncommitted work (two sessions on one checkout)
  - Fixed by: the commit that adds `V2026_12_01_1100__create_addresses.sql`
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
While implementing addresses issue 01, `AddressesIT` failed to load the Spring context. At the same time another session was building admin user management in the same checkout and had added its own migration with the same timestamp. A second symptom: that session's unfinished test file crashed Error Prone, so the shared checkout could not compile its tests.

```text
FlywayException: Found more than one migration with version 2026.12.01.1000
Error Prone: BugPattern: StringConcatToTextBlock, java.util.NoSuchElementException
  (AdminSuspensionIT.java:[81,1])
```

## Evidence
- **Failing command:** `./mvnw -Dit.test=AddressesIT verify`, 19 tests errored with "Failed to load ApplicationContext".
- **Database state:** `src/main/resources/db/migration/user/` held `V2026_12_01_1000__create_addresses.sql` and `V2026_12_01_1000__add_account_status.sql`.

## Root cause
Migration names use a minute-resolution timestamp, and two sessions picked the same minute. Nothing checks for a duplicate version before Flyway starts.

## Risks it brings
If both had been merged, every start-up would fail on every environment. Likelihood is low: it needs two branches to choose the same minute.

## How we solved it
Renamed the addresses migration to `V2026_12_01_1100__create_addresses.sql`. It had not been committed, so persistence.md's "never edit a merged migration" did not apply. The final check ran in a separate worktree at HEAD, so the other session's unfinished files could not break it.

## Code before
`V2026_12_01_1000__create_addresses.sql`

## Code after
`V2026_12_01_1100__create_addresses.sql`

## Prevention / lessons
Before naming a migration, list `db/migration/<module>/` and check `git status` for untracked migrations. Do not run two sessions that write to the same checkout. Use a worktree each.

## Verification
`./mvnw verify` in the worktree: 108 tests, BUILD SUCCESS.
