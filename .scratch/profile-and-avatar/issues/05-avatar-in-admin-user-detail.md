# 05: Avatar in the admin user detail

**What to build:** an Admin looking at one User sees that User's Avatar, so they can recognise the account. The admin user list stays unchanged. Covers story 8 (P2).

**Blocked by:** 02

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (API contract)

- [ ] `GET /api/v1/admin/users/{id}` gains `avatar`, either the `ImageResponse` shape or null.
- [ ] The admin user list has no `avatar`, and its query is unchanged.
- [ ] The committed OpenAPI spec is regenerated.
- [ ] Tests (HTTP seam): a User with an Avatar shows the same `avatar` in the admin detail as in their own Profile; a User without one shows `avatar: null`; the list response has no `avatar` field.
