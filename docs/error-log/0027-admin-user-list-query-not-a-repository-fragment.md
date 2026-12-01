# 0027 — `AdminUserListQuery` is a standalone bean without the `Repository` suffix, not a repository fragment

- **Date/time found:** 2026-12-01 17:52 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** user / admin user list
- **Related issue / spec:** `.scratch/admin-user-management/issues/03-list-and-search-users.md`
- **Related commits:**
  - Introduced by: `e15ecee` feat(user): list and search Users for an Admin
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Standards review found that the Admin user list's dynamic `JdbcClient` query lives in `AdminUserListQuery`, a `@Repository` bean of its own. It is not a custom fragment of `UserRepository`, and its name has no `Repository` suffix. No test fails, because ArchUnit locates the class by its package. Found by the `code-review` skill's review of the admin-user-management commits (149c0be, 5bfa8b7, e15ecee, 802c073, 65c8954).

```text
persistence.md#repositories-and-queries: Complex dynamic queries go in a custom repository fragment (Criteria API or `JdbcClient`). (review)
architecture.md#naming: Class-name suffixes are MUST. (auto: ArchUnit, which also uses them to identify layers)
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
user/internal/repository/AdminUserListQuery.java:23  public class AdminUserListQuery {
AdminUserQueryService.java:8  import ...repository.AdminUserListQuery;
```

## Root cause
The query was written as a separate class to keep it away from the Spring Data interface. Neither the fragment pattern nor the naming rule was applied.

## Risks it brings
Low. Layer detection by suffix may miss this class: a future ArchUnit rule keyed on `*Repository` would not cover it, so a web class could call it unchecked. A reader looking for a User query also has two places to search.

## How we solved it
Not fixed yet. Proposed: rename to `AdminUserListRepository` + `AdminUserListRepositoryImpl` and make it a fragment of `UserRepository` (`interface UserRepository extends ..., AdminUserListRepository`). `AdminUserQueryService` then calls `users.list(...)`. `AdminUserListIT` and the ArchUnit tests guard the change.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/repository/AdminUserListQuery.java
@Repository
public class AdminUserListQuery { ... }
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
Every new data-access class in `internal.repository` is a `*Repository` fragment. A review step checks the suffix on every class added there.

## Verification
Pending the fix. Found by reading the code at HEAD `3e7753f`; no test fails today.
