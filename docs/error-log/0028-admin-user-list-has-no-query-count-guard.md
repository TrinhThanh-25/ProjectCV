# 0028 — The Admin user list has no N+1 guard that asserts its query count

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
The Standards review found that `GET /api/v1/admin/users` is a filtered, paginated search that loads roles per row, but `AdminUserListIT` has no test asserting how many statements it runs. Today the code issues 2 statements by construction, but nothing pins that number. Found by the `code-review` skill's review of the admin-user-management commits (149c0be, 5bfa8b7, e15ecee, 802c073, 65c8954).

```text
testing.md#required-tests: Heavy read endpoint: an N+1 guard asserting the query count.
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
AdminUserListIT: has size-limit and sort-whitelist tests (lines 193-213) and no statement-count assertion.
```

## Root cause
The list was not treated as a "heavy" read when its required tests were chosen.

## Risks it brings
Low now. A later change, such as loading roles lazily per row, would turn one page into 1 + N queries, up to page size 100, and no test would notice.

## How we solved it
Not fixed yet. Proposed: add an `AdminUserListIT` case that arranges a full page of Users with several roles each, counts statements (for example with Hibernate statistics or a datasource proxy), and asserts the count is constant regardless of page size.

## Code before
```java
// file: src/test/java/com/trinhthanh/marketplace/user/internal/web/admin/AdminUserListIT.java
// no query-count test
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
Any paginated or search endpoint counts as heavy, and the N+1 guard is part of its Done list.

## Verification
Pending the fix. Found by reading the code at HEAD `3e7753f`; no test fails today.
