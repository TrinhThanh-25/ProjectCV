# 0028 — The Admin user list has no N+1 guard that asserts its query count

- **Date/time found:** 2026-12-01 17:52 (+07:00)
- **Date/time resolved:** 2026-12-04 15:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / admin user list
- **Related issue / spec:** `.scratch/admin-user-management/issues/03-list-and-search-users.md`
- **Related commits:**
  - Introduced by: `e15ecee` feat(user): list and search Users for an Admin
  - Fixed by: not committed yet (fix on feat/accounts-and-auth, 2026-12-04)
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
Added `QueryCounter` to the test support: `TestInfrastructure` wraps the application `DataSource` (a `DelegatingDataSource` whose connections are counting proxies), and `QueryCounter.count(work)` returns how many statements were prepared on the current thread only, so background threads never leak in. `AdminUserListIT.queryCountDoesNotGrowWithRows` arranges 20 Users with three roles each and asserts that a page of 1 and a page of 20 both run exactly 2 statements (the count and the page). The helper is reusable for the next heavy read endpoint.

## Code before
```java
// file: src/test/java/com/trinhthanh/marketplace/user/internal/web/admin/AdminUserListIT.java
// no query-count test
```

## Code after
// file: src/test/java/com/trinhthanh/marketplace/user/internal/web/admin/AdminUserListIT.java
int forOne = QueryCounter.count(() -> assertThat(emails(admin, "q=" + marker + "&size=1")).hasSize(1));
int forTwenty = QueryCounter.count(() -> assertThat(emails(admin, "q=" + marker + "&size=20")).hasSize(20));
assertThat(forTwenty).isEqualTo(forOne).isEqualTo(2);

## Prevention / lessons
Any paginated or search endpoint counts as heavy, and the N+1 guard is part of its Done list.

## Verification
`./mvnw -Dtest=ArchitectureRulesTest -Dit.test=AdminUserListIT,AdminUserDetailIT verify`: 25 architecture tests and 14 ITs green. Full gate: `./mvnw verify` BUILD SUCCESS (222 unit, 316 integration, 0 failures), run in a clean worktree of HEAD `10c276a` plus only this fix, because other sessions were writing to the shared `target/` at the time.
