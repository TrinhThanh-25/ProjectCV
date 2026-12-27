# 0030 — Ticket 04's commit shipped the user detail endpoint without regenerating the OpenAPI spec

- **Date/time found:** 2026-12-01 17:52 (+07:00)
- **Date/time resolved:** 2026-12-01 17:52 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / admin user detail
- **Related issue / spec:** `.scratch/admin-user-management/issues/04-user-detail.md`
- **Related commits:**
  - Introduced by: `802c073` feat(user): show one User's detail to an Admin
  - Fixed by: `2f9a2b3` feat(media): confirm an Image and serve its public URLs (incidentally)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found that ticket 04 requires that "The committed OpenAPI spec is regenerated." Commit `802c073` added `GET /api/v1/admin/users/{id}` but did not touch `docs/api/openapi.yaml`, so `OpenApiDriftIT` fails at that commit. The path arrived in the unrelated media commit `2f9a2b3`. Found by the `code-review` skill's review of the admin-user-management commits (149c0be, 5bfa8b7, e15ecee, 802c073, 65c8954).

```text
git show --stat 802c073 | grep openapi   -> (nothing)
git show --stat 2f9a2b3 | grep openapi   -> docs/api/openapi.yaml | 94 +++
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
docs/api/openapi.yaml:75 holds /api/v1/admin/users/{id} at HEAD, added in 2f9a2b3.
```

## Root cause
The drift test was not run (or its regeneration not staged) before committing ticket 04. The next commit's regeneration picked up the leftover change.

## Risks it brings
Low. HEAD is correct. But `802c073` is a red commit, which breaks `git bisect`, and the API change is credited to the wrong module's commit.

## How we solved it
HEAD is already correct, so nothing to change in code. History is left as it is because the commits are already on the branch. Logged so the cause is recorded.

## Code before
```java
// commit 802c073: docs/api/openapi.yaml unchanged
```

## Code after
```java
// commit 2f9a2b3: docs/api/openapi.yaml gains /api/v1/admin/users/{id}
```

## Prevention / lessons
Run `./mvnw -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify` and stage `docs/api/openapi.yaml` in the same commit as any controller change. Run `verify` before each commit, not only at the end of the session.

## Verification
`git show --stat` on both commits, as quoted above.
