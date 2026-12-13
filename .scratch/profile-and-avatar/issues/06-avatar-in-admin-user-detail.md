# 06: Avatar in the admin user detail

**What to build:** an Admin sees a User's Avatar in the admin user detail, so they can recognise the account. `identity` reads its own `avatar_image_id` column and builds the URLs with `shared`'s `ImageUrls`, so no new edge is needed. Covers story 9 (P2).

**Blocked by:** 02

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (API contract; the Profile placement ADR)

- [ ] `GET /api/v1/admin/users/{id}` gains `avatar`, either the `ImageResponse` shape or null, built with `ImageUrls` and `ImageResponse` from `shared`.
- [ ] The admin user list has no `avatar`, and its query is unchanged.
- [ ] The committed OpenAPI spec is regenerated.
- [ ] Tests (HTTP seam): a User with an Avatar shows the same `avatar` in the admin detail as in their own Profile; a User without one shows `avatar: null`; the list response has no `avatar` field.

## Requirements → tests

The test names are planned: none of these tests exists yet, because the feature is not built.

| Requirement | Test |
|---|---|
| Story 9 | `AdminUserDetailIT.avatarMatchesTheUsersOwnProfile` and `AdminUserDetailIT.noAvatarIsNull` (extends the existing class; to be written) |
| Story 9, list unchanged | `AdminUserListIT.listHasNoAvatarField` (extends the existing class; to be written) |
| Required test: secured and role-checked endpoint, 401 and 403 | `SecuredEndpointsIT` and `AdminUserDetailIT` (existing) |
| NFR Performance / Required test: heavy read, N+1 guard | `AdminUserDetailIT` query-count test, if not yet present (to be written) |

**Contended writes:** none. The ticket adds one read field.
