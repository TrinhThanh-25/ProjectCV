# 0078 — `identity.addresses` was plural while persistence.md required singular table names

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / addresses (schema convention)
- **Related issue / spec:** `.scratch/addresses/spec.md` (Schema)
- **Related commits:**
  - Introduced by: `9ff2c5e` feat(user): save and list addresses
  - Fixed by: `50ce3aa` refactor: name tables in the plural (ADR-0034)
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
The Standards review found `CREATE TABLE identity.addresses` against persistence.md#tables-and-columns ("singular table names", with only `users` and `orders` exempt). `media.images` had the same problem, while the other tables were singular.

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
V2026_12_01_1100__create_addresses.sql:3  CREATE TABLE identity.addresses
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

Schema survey: `users`, `addresses` and `images` were plural; `user_role`, `session`, `refresh_token`, `email_verification_code`, `google_account`, `password_reset_token` and `recipient` were singular.

## Root cause
The spec named the table in the plural and was not checked against the convention. The convention was also applied unevenly.

## Risks it brings
Low. Mixed naming makes SQL harder to write and review.

## How we solved it
The user chose to change the convention to plural rather than rename `addresses`. [ADR-0035](../adr/0035-plural-table-names.md) supersedes the rule, and persistence.md and the standards' table examples were updated. The seven singular tables and their constraints and indexes were renamed in their CREATE migrations, which is allowed because none is merged. The library-owned `platform.event_publication` and `platform.shedlock` keep their names. Every SQL string in `src/` and the in-flight profile-and-avatar spec were updated.

## Code before
```java
-- file: V2026_11_30_1000__create_identity_schema.sql
CREATE TABLE identity.session ( ... CONSTRAINT pk_session_id PRIMARY KEY (id), ...
```

## Code after
```java
-- file: V2026_11_30_1000__create_identity_schema.sql
CREATE TABLE identity.sessions ( ... CONSTRAINT pk_sessions_id PRIMARY KEY (id), ...
```

## Prevention / lessons
New tables are plural (ADR-0035). Uncommitted work on other branches that names an old table must be updated when it merges. A local database that already applied the edited migrations needs a reset.

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
