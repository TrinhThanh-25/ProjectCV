# ADR (draft): The Profile is stored in `identity` and managed by `user`

- Status: Accepted
- Date: 2026-12-13
- Related: [Identity owns accounts and the access token](draft-identity-owns-accounts-and-the-access-token.md), which kept the User whole and placed the avatar in `user` to avoid a cycle. Decided in `.scratch/profile-and-avatar` (Q3, Q6, Q8).
- Amended: 2026-12-25 (`profileOf` moved to the read-only `identity::profile-read`; see the Note)
- Amends: [ADR-0037](0037-module-edges-declared-in-code.md) (new edges below).

## Context
A Profile is a User's display name and Avatar (CONTEXT.md). The display name is already a column on `users`, which `identity` owns, and the identity refactor kept the User whole: no profile table. Setting an Avatar needs `MediaApi.requireUsable`, which checks that the Image is confirmed and the caller's own. `identity` can't call `media`, because `media` already depends on `identity` and the reverse edge would be a cycle. architecture.md therefore said the avatar belongs to `user` (`user → media → identity`), without saying where it is stored.

## Decision
- The Profile is **stored on the `users` row** in `identity`: `display_name` and a new `avatar_image_id uuid NULL`.
- The Profile endpoints (`/api/v1/me/profile`, `/api/v1/me/profile/avatar`) **live in `user`**. For an Avatar, `user` calls `MediaApi.requireUsable` first, then writes through `identity`.
- `identity` exposes **`ProfileApi`** (read the Profile, rename, change the Avatar) as its own named interface, `identity::profile`. Its `changeAvatar` trusts the caller to have checked the Image, so **only `user` may depend on it**: `user` alone lists `identity::profile` in `allowedDependencies`, and `ModularityTest` fails any other caller.
- `identity` builds the admin user detail's `avatar` from its own column with `shared`'s `ImageUrls`, so it needs no edge to `user` or `media`.
- New edges: `user → identity::profile` and `user → media`. Prohibited as before: `identity → user`, `identity → media`.

## Rejected alternatives
- **A table owned by `user` holding the Avatar:** it splits the User again, needs a cross-module `ON DELETE CASCADE` approval, and makes the admin user detail join `user`'s table from `identity`.
- **`identity` checking the Image with a read-only join on `images`:** no edge is needed, but `identity` would copy `media`'s "confirmed and own" rule, which then has two owners.
- **The three methods on the existing `IdentityApi`:** every module that depends on `identity` could store an unchecked Image ID.
- **Serving the display name from `identity` and the Avatar from `user`:** the client would assemble one Profile from two modules.

## Consequences
- architecture.md's `identity` row stores the Profile, and the `user` row manages it. The edges are added to `user/package-info.java` and the table by the tickets that first use them.
- A future field on the Profile follows the same path: a column on `users`, a `ProfileApi` method, and an endpoint in `user`.
- `ProfileApi.changeAvatar` is a trust boundary inside the monolith. The boundary test is what keeps it safe.

## Note (2026-12-25)
`ProfileApi.profileOf` and `ProfileView` moved to the read-only named interface `identity::profile-read` (`ProfileReadApi`), which any module may use: `review` stores the reviewer's display name and Avatar on a Review. Nothing is trusted on a read, so the boundary only had to protect the writes. `ProfileApi` keeps `rename` and `changeAvatar` and stays `user`-only.
