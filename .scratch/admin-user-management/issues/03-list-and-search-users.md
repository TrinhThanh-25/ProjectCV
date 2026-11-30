# 03: List and search Users

**What to build:** An Admin lists Users in offset pages. They can search by part of the email or display name, and filter by role, Account status and email verification.

**Blocked by:** 01 (Suspend and reinstate a User)

**Status:** done

Spec: [Admin user management](../spec.md), stories 20–23, decision 10.

- [x] An expand-only migration creates:
  - the `pg_trgm` extension;
  - GIN trigram indexes on the email and on `lower(display_name)`;
  - an index on `created_at`.
- [x] `GET /api/v1/admin/users`, `ADMIN` only:
  - `q`, optional, 1–100 characters after trimming, matches part of the email or display name, ignoring case;
  - `role`, `status` and `emailVerified` are optional filters combined with AND;
  - `sort` is `createdAt,desc` by default, or `createdAt,asc`, `email,asc` or `email,desc`. Anything else is 400. Ties break on the ID;
  - `page` and `size` per api.md: size 20 by default, at most 100;
  - each row is `id`, `email`, `displayName`, `roles`, `status`, `emailVerified`, `createdAt`;
  - the response is `content` plus `page { number, size, totalElements, totalPages }`.
- [x] The query reads a projection or uses `JdbcClient`, not entities (persistence.md).
- [x] The committed OpenAPI spec is regenerated.
- [x] Tests, each registering Users with a unique marker and searching for it:
  - `q` on part of the email and on part of the display name, in a different case;
  - each filter alone and combined;
  - each sort, and the tie-break;
  - the page metadata and the last page;
  - a bad `sort`, a `size` over 100 and a too-long `q` each give 400 `VALIDATION_FAILED`;
  - `BUYER`, `SELLER` and anonymous callers are refused.

## Requirements → tests

| Requirement | Test |
|---|---|
| List, search, filter, sort, paging | `AdminUserListIT.searchByEmailAndDisplayName`, `.filters`, `.sorts`, `.paging`, `.validation` |
| Required test: heavy read, N+1 guard | `AdminUserListIT.queryCountDoesNotGrowWithRows` |
| Required test: role checks | `AdminUserListIT.accessControl` |
| Paginated endpoint: size limit and sort whitelist | `AdminUserListIT.validation`, `.sorts` |

**Contended writes:** none. A read.
