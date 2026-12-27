# 0021 — The Admin user list crossed the layer rules

- **Date/time found:** 2026-12-01 14:10 (+07:00)
- **Date/time resolved:** 2026-12-01 14:30 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / admin user list
- **Related issue / spec:** `.scratch/admin-user-management/issues/03-list-and-search-users.md`
- **Related commits:**
  - Introduced by: none (found before commit)
  - Fixed by: the `feat(user): list and search Users for an Admin` commit
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
`./mvnw verify` failed in `ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure` (15 violations). The first design had the JDBC query in `repository` take and return `service` types (`AdminUserSearch`, `AdminUserView`), and `web.admin` use the `entity` enum `AccountStatus`.

```text
Rule 'Module internals follow the layer table in architecture.md#module-structure' was violated (15 times):
Field <...web.admin.AdminUserResponse.status> has type <...entity.AccountStatus>
Method <...repository.AdminUserListQuery.find(AdminUserSearch, OffsetPageRequest)> calls method <...service.AdminUserSearch.text()>
```

## Evidence
- **Failing test or command:** `./mvnw verify`, the unit test phase, 25 tests, 1 failure.
- **Database state / request / response:** n/a. `AdminUserListIT` (6 tests) was already green.

## Root cause
The layer table says `web` may depend on `service` only, and `repository` on `entity` only. The query was written as if `repository` could see `service` records, and the web DTOs reused the entity enum.

## Risks it brings
None at runtime. The risk was an architecture leak that later modules would copy.

## How we solved it
The repository gets its own `Filter`, `Row` and `Result` records and takes the ORDER BY text as a string. `AdminUserQueryService` maps them to `AdminUserView`. The Account status travels as its name (a `String`) through `service` and `web`, and `web` validates it with `@Pattern`. The sort whitelist is the `AdminUserSort` enum in `service`, so the SQL text never comes from input.

## Code before
```java
// repository/AdminUserListQuery.java
public OffsetPage<AdminUserView> find(AdminUserSearch search, OffsetPageRequest request)
```

## Code after
```java
// repository/AdminUserListQuery.java
public Result find(Filter filter, String orderBy, int limit, long offset)
```

## Prevention / lessons
Start a read model from the layer table: a repository returns its own projection, and the service maps it. `ArchitectureRulesTest` caught it.

## Verification
`./mvnw verify` in a clean worktree: 252 tests, all green except `OpenApiDriftIT`, which fails only because `docs/api/openapi.yaml` at HEAD already holds the addresses default endpoint from another session (not this change).
