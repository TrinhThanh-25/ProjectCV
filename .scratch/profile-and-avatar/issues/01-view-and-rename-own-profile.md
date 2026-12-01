# 01: View and rename own Profile

**What to build:** a signed-in User reads their Profile and changes their display name. The Profile response already has its final shape, so later tickets only fill in `avatar` and `pendingEmail`. Covers stories 1–3 (P1).

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (API contract)

- [ ] `GET /api/v1/me` returns 200 `{ id, email, emailVerified, pendingEmail, displayName, avatar, roles, createdAt }`. `pendingEmail` and `avatar` are null until tickets 02 and 03 fill them.
- [ ] `PUT /api/v1/me` takes `{ displayName }`. The name is trimmed and must be 1 to 100 characters, the same rule as registration. It returns 200 with the Profile.
- [ ] Both endpoints need an access token and act only on the caller.
- [ ] The write is last-write-wins: no `If-Match` and no `CONCURRENT_MODIFICATION`.
- [ ] No event is published yet. `UserDisplayNameChangedEvent` comes in ticket 10.
- [ ] The committed OpenAPI spec is regenerated.
- [ ] Tests (HTTP seam):
  - a newly registered User's Profile has the registration's display name, `avatar: null` and `pendingEmail: null`;
  - a rename shows in the next `GET`;
  - a blank name, a whitespace-only name and a 101-character name each return 400 `VALIDATION_FAILED`, and a 100-character name passes;
  - each endpoint returns 401 without a token.
