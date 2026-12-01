# 02: Set, replace and remove the Avatar

**What to build:** a User makes one of their own confirmed Images their Avatar, swaps it for another, or removes it. The Profile embeds the Avatar with its three public URLs. Any Image the User may not use is refused the same way. This is `MediaApi.requireUsable`'s first real caller, and it adds the `user → media` edge. Covers stories 4–7 (P1).

**Blocked by:** 01

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Modules, Schema, API contract)

- [ ] Prefactor: a `testsupport` helper that uploads a small generated JPEG through `media`'s slot request, PUTs it to MinIO and Confirms it, returning the Image ID. Existing media ITs may adopt it, but don't have to.
- [ ] A new `user` migration (expand only) adds `identity.users.avatar_image_id uuid NULL`, a plain UUID with no cross-schema foreign key.
- [ ] `PUT /api/v1/me/avatar { imageId }` calls `MediaApi.requireUsable({imageId}, caller)`. On success it stores the ID and returns 200 with the Profile. `MEDIA_IMAGE_NOT_USABLE` (422) passes through unchanged, and the Avatar stays as it was.
- [ ] `DELETE /api/v1/me/avatar` clears it and returns 204, also when there is no Avatar.
- [ ] The Profile's `avatar` is built with `shared`'s `ImageUrls` and `ImageResponse`, never by calling `media`.
- [ ] A replaced or removed Image is never deleted.
- [ ] The Modulith verification and module-table tests accept `user → media`.
- [ ] The committed OpenAPI spec is regenerated.
- [ ] Tests (HTTP seam, Images uploaded through `media`):
  - setting an Avatar returns `avatar.urls` equal to `ImageUrls.of(id)`, and each URL is readable from MinIO;
  - replacing it with a second Image, then deleting it, leaves `avatar: null`, and a second `DELETE` also returns 204;
  - another User's confirmed Image, an own `PENDING` Image and a random UUID each return 422 `MEDIA_IMAGE_NOT_USABLE`, and the Avatar is unchanged;
  - a missing `imageId` returns 400 `VALIDATION_FAILED`.
