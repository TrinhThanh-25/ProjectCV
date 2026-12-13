# 02: Set, replace and remove the Avatar

**What to build:** a User sets one of their own confirmed Images as their Avatar, replaces it, or removes it. `user` checks the Image through `media` and stores it through `ProfileApi`, and the Profile returns it as the shared image response. Covers stories 5–8 (P1).

**Blocked by:** 01

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Modules, Schema, API contract)

- [ ] Prefactor: a `testsupport` helper that uploads a small generated JPEG through `media`'s slot request, PUTs it to MinIO and Confirms it, returning the Image ID. Existing media ITs may adopt it, but don't have to.
- [ ] A new `identity` migration (expand only) adds `users.avatar_image_id uuid NULL` and the index `ix_users_avatar_image_id`. No foreign key to `images` (spec, Schema).
- [ ] `ProfileApi` gains `changeAvatar(UserId, @Nullable UUID imageId)`. Its Javadoc says the caller has already checked the Image with `MediaApi.requireUsable`.
- [ ] `PUT /api/v1/me/profile/avatar { imageId }` (in `user`), in one transaction, calls `MediaApi.requireUsable(Set.of(imageId), caller)` and then `ProfileApi.changeAvatar`. It returns 200 with the Profile. `MEDIA_IMAGE_NOT_USABLE` (422) passes through unchanged, and the Avatar stays as it was.
- [ ] `DELETE /api/v1/me/profile/avatar` calls `changeAvatar(caller, null)` and returns 204, also when there is no Avatar.
- [ ] The Profile's `avatar` is built with `shared`'s `ImageUrls` and `ImageResponse`, never by calling `media`.
- [ ] A replaced or removed Image is never deleted.
- [ ] The `user → media` edge is declared in the same change (ADR-0037): `media` is added to `allowedDependencies` in `user/package-info.java`, and architecture.md's `user` row and edge list show it. `ModularityTest` and `ArchitectureRulesTest` pass with it.
- [ ] The committed OpenAPI spec is regenerated.
- [ ] Tests (HTTP seam, Images uploaded through `media`):
  - setting an Avatar returns `avatar.urls` equal to `ImageUrls.of(id)`, and each URL is readable from MinIO;
  - replacing it with a second Image, then deleting it, leaves `avatar: null`, and a second `DELETE` also returns 204;
  - another User's confirmed Image, an own `PENDING` Image and a random UUID each return 422 `MEDIA_IMAGE_NOT_USABLE`, and the Avatar is unchanged;
  - a missing `imageId` returns 400 `VALIDATION_FAILED`.

## Requirements → tests

The test names are planned: none of these tests exists yet, because the feature is not built.

| Requirement | Test |
|---|---|
| Stories 5, 6, 7 | `AvatarIT.setReplaceAndRemove` (to be written) |
| Story 8 | `AvatarIT.unusableImagesAreRefusedTheSameWay` (to be written) |
| NFR Security: one code for every refused Image | `AvatarIT.unusableImagesAreRefusedTheSameWay` |
| NFR Retention: a replaced Image is never deleted | `AvatarIT.replacedImageStaysConfirmed` (to be written) |
| Schema: `ix_users_avatar_image_id` exists | `AvatarIT.avatarImageIdIsIndexed` reading `pg_indexes` through `IdentityDb` (to be written) |
| Architecture: the `user → media` edge is declared | `ModularityTest` and `ArchitectureRulesTest` (existing) |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` (existing) |

**Contended writes:** none. Setting and removing an Avatar are last-write-wins and naturally idempotent (spec, API contract).
