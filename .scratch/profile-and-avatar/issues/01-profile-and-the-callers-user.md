# 01: Profile and the caller's User

**What to build:** a signed-in User reads their Profile and changes their display name through `user`, which reaches the `users` row through the new `ProfileApi` on `identity`. `identity` also serves the caller's User view at `GET /api/v1/me`. Both responses have their final shape, so later tickets only fill in `avatar` and `pendingEmail`. Covers stories 1–4 (P1).

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Modules, API contract)

- [ ] `identity` gains `ProfileApi` in its root package, annotated `@NamedInterface("profile")`, with `profileOf(UserId)` returning a `ProfileView(displayName, @Nullable UUID avatarImageId)` and `rename(UserId, String)`. (`changeAvatar` comes in ticket 02.) Javadoc on the interface says only `user` may call it.
- [ ] `user/package-info.java` adds `identity::profile` to `allowedDependencies` (ADR-0037). architecture.md's `user` row and edge list are updated in the same change.
- [ ] `IdentityBoundariesTest` gains a rule that no class outside `identity` and `user` depends on `ProfileApi`, plus a deliberate-violation test that shows the rule fails (like `rootPackageRuleBites`).
- [ ] `GET /api/v1/me/profile` (in `user`) returns 200 `{ displayName, avatar }`. `avatar` is null until ticket 02.
- [ ] `PUT /api/v1/me/profile` (in `user`) takes `{ displayName }`. The name is trimmed and must be 1 to 100 characters, the same rule as registration. It returns 200 with the Profile.
- [ ] `GET /api/v1/me` (in `identity`) returns 200 `{ id, email, emailVerified, pendingEmail, roles, createdAt }`. `pendingEmail` is null until ticket 03.
- [ ] Every endpoint needs an access token and acts only on the caller.
- [ ] The rename is last-write-wins: no `If-Match` and no `CONCURRENT_MODIFICATION`.
- [ ] No event is published yet. `UserDisplayNameChangedEvent` comes in ticket 05.
- [ ] The committed OpenAPI spec is regenerated.
- [ ] Tests (HTTP seam):
  - a newly registered User's Profile has the registration's display name and `avatar: null`;
  - a rename shows in the next `GET`;
  - a blank name, a whitespace-only name and a 101-character name each return 400 `VALIDATION_FAILED`, and a 100-character name passes;
  - `GET /api/v1/me` for a new User shows the email, `emailVerified: false`, `pendingEmail: null` and `roles: [BUYER]`, and after Email verification `emailVerified: true`;
  - each endpoint returns 401 without a token.

## Requirements → tests

The test names are planned: none of these tests exists yet, because the feature is not built.

| Requirement | Test |
|---|---|
| Story 1 | `ProfileIT.newUserProfileHasRegistrationNameAndNoAvatar` (to be written) |
| Story 2 | `ProfileIT.renameShowsInNextGet` (to be written) |
| Story 3 | `ProfileIT.blankWhitespaceAndOver100NamesAreRefused`, and the 100-character boundary (to be written) |
| Story 4 | `MeIT.newUserViewShowsEmailVerificationAndRoles` (to be written) |
| NFR Security: every endpoint needs a token | `SecuredEndpointsIT` (existing, covers every non-public endpoint), plus `ProfileIT.noTokenReturns401` and `MeIT.noTokenReturns401` (to be written) |
| NFR Security: only `user` calls `ProfileApi` | `IdentityBoundariesTest.onlyUserCallsProfileApi` and `IdentityBoundariesTest.profileApiRuleBites` (to be written) |
| NFR Concurrency: last-write-wins, no `If-Match` | none, by the spec's decision |
| NFR Performance / Required test: heavy read, N+1 guard (the User view reads `users`, `user_roles` and, from ticket 03, `email_change_codes`) | `MeIT.queryCountIsConstant` and `ProfileIT.queryCountIsConstant` with `QueryCounter` (to be written) |
| Architecture: the `user → identity::profile` edge is declared | `ModularityTest` (existing) |

**Contended writes:** none. The rename is last-write-wins by decision (spec, Non-Functional Requirements → Concurrency), so it has no race test.
