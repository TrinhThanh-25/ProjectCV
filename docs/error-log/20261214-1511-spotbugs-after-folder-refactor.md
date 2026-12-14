# 20261214-1511 — SpotBugs failed after the folder refactor: a stale exclusion and newly public role lists

- **Date/time found:** 2026-12-14 15:05 (+07:00)
- **Date/time resolved:** 2026-12-14 15:11 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** platform, identity / package layout refactor
- **Related issue / spec:** none (refactor asked for in chat; [the named-interface folders ADR](../adr/draft-public-types-in-named-interface-folders.md))
- **Related commits:**
  - Introduced by: `bfd8fcb` refactor: move module public types and web classes into kind folders (caught before commit)
  - Fixed by: `bfd8fcb` refactor: move module public types and web classes into kind folders
- **Related branch / PR:** `feat/profile-and-avatar`

## What occurred
`./mvnw verify` passed every test, then `spotbugs:check` failed with 5 bugs.

```text
[ERROR] Medium: ...web.admin.response.AdminUserDetailResponse.roles() may expose internal representation by returning AdminUserDetailResponse.roles  EI_EXPOSE_REP
[ERROR] Medium: new ...web.admin.response.AdminUserDetailResponse(...) may expose internal representation by storing an externally mutable object into AdminUserDetailResponse.roles  EI_EXPOSE_REP2
[ERROR] Medium: ...web.admin.response.AdminUserResponse.roles() may expose internal representation ...  EI_EXPOSE_REP
[ERROR] Medium: new ...web.admin.response.AdminUserResponse(...) may expose internal representation ...  EI_EXPOSE_REP2
[ERROR] Low: Method lists Exception in its throws clause, but it could be more specific. [com.trinhthanh.marketplace.platform.api.SecurityChainApi]  THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION
[ERROR] Failed to execute goal com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check (default) on project marketplace: failed with 5 bugs and 0 errors
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw verify` (all `*Test` and `*IT` green; SpotBugs check failed)
- **Stack trace:** see above
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
Two things went wrong in the same move:
- `spotbugs-exclude.xml` matches classes by regex (`platform\.SecurityChainApi`). The rename script rewrote plain fully-qualified names but not their regex-escaped form, so the exclusion no longer matched `platform.api.SecurityChainApi`.
- Splitting `web.admin` into `controller`, `request` and `response` made the response records `public`, because the controller now lives in another package. SpotBugs checks only public types for EI_EXPOSE_REP, so the `roles` list, which it had ignored while the records were package-private, was now flagged.

## Risks it brings
Low. The build fails, so nothing ships. A caller could mutate a response's role list after building it, but the records are serialised at once.

## How we solved it
- Fixed the regex in `spotbugs-exclude.xml` to `platform\.api\.SecurityChainApi`.
- Gave both admin responses the compact constructor `roles = List.copyOf(roles);`, the pattern `MeResponse` already uses. We did not add an exclusion, because the copy is the real fix.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/identity/internal/web/admin/AdminUserResponse.java
record AdminUserResponse(UUID id, String email, String displayName, List<Role> roles, String status,
        boolean emailVerified, Instant createdAt) {
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/identity/internal/web/admin/response/AdminUserResponse.java
public record AdminUserResponse(UUID id, String email, String displayName, List<Role> roles, String status,
        boolean emailVerified, Instant createdAt) {

    public AdminUserResponse {
        roles = List.copyOf(roles);
    }
```

## Prevention / lessons
When a refactor moves classes, also search `spotbugs-exclude.xml` for the regex-escaped old names (`identity\.`, `platform\.`). The same lesson as [20261205-1020](20261205-1020-spotbugs-exclusions-name-moved-classes.md). Making a record public is a change in its own right: give each collection component a defensive copy.

## Verification
`./mvnw -DskipTests -DskipITs verify`: no SpotBugs findings. Then the full `./mvnw verify`.
