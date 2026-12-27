# 0029 — persistence.md still names the user status `DISABLED`; the domain term is `SUSPENDED`

- **Date/time found:** 2026-12-01 17:52 (+07:00)
- **Date/time resolved:** 2026-12-04 15:50 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / account status (standards)
- **Related issue / spec:** `.scratch/admin-user-management/issues/01-suspend-and-reinstate.md`
- **Related commits:**
  - Introduced by: `149c0be` feat(user): suspend and reinstate a User (made the drift live)
  - Fixed by: not committed yet (fix on feat/accounts-and-auth, 2026-12-04)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Standards review found that `docs/standards/persistence.md:46` lists `user DISABLED` as the user's business status. CONTEXT.md, the migration and the code use `SUSPENDED`, and CONTEXT.md lists other terms to avoid. Found by the `code-review` skill's review of the admin-user-management commits (149c0be, 5bfa8b7, e15ecee, 802c073, 65c8954).

```text
persistence.md:46  - Use a business status where the domain has one: product ACTIVE/HIDDEN/ARCHIVED, shop SUSPENDED, user DISABLED. (review)
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
CONTEXT.md: Account status ACTIVE / SUSPENDED. The migration adds `status` checked to ACTIVE or SUSPENDED.
```

## Root cause
The standard predates the admin-user-management spec, which settled the term. Changing a standard needs an ADR (CLAUDE.md), so the standard was left as it was.

## Risks it brings
Low. A future agent that follows the standard (the standards win over code) could add a `DISABLED` value or name, and the domain vocabulary would split.

## How we solved it
Wrote [ADR-0034](../adr/0034-user-business-status-is-suspended.md), which settles the term, and changed persistence.md:46 to `user SUSPENDED` in the same change, as CLAUDE.md requires for a change to a standard.

## Code before
```java
// file: docs/standards/persistence.md:46
- ... shop `SUSPENDED`, user `DISABLED`. *(review)*
```

## Code after
// file: docs/standards/persistence.md:46
- ... shop `SUSPENDED`, user `SUSPENDED` ([ADR-0034](../adr/0034-user-business-status-is-suspended.md)). *(review)*

## Prevention / lessons
When a spec settles a domain term that a standard already names, update the standard (with its ADR) in the same feature.

## Verification
Read back: persistence.md:46 and CONTEXT.md agree on `SUSPENDED`. Full gate: `./mvnw verify` BUILD SUCCESS (222 unit, 316 integration, 0 failures), run in a clean worktree of HEAD `10c276a` plus only this fix, because other sessions were writing to the shared `target/` at the time.
