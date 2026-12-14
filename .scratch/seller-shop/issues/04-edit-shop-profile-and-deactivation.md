# 04: Edit the Shop profile, logo, banner and status

**What to build:** a Seller keeps their Shop up to date. They replace its name, description and address line, keeping the slug. They set or clear the logo and banner from their own confirmed Images. They deactivate the Shop and reactivate it later (Shop deactivation). Covers stories 16–21 (P1) and 22–25 (P2). The P1 stories are built and tested first.

**Blocked by:** 03

**Status:** ready-for-agent

Spec: [Seller shop](../spec.md) (Shop rules, API contract)

- [ ] `PUT /api/v1/seller/shop` is a full replace of `{ name, description, addressLine, logoImageId, bannerImageId }`, with the same validation as create. An omitted or `null` optional field clears it. It returns 200 with the Shop, or 404 `SHOP_NOT_FOUND`.
- [ ] A rename never changes the slug. A name another Shop uses in any case returns 409 `SHOP_NAME_TAKEN`, and the profile is unchanged.
- [ ] The logo and banner are checked with `MediaApi.requireUsable` in the same transaction as the write. `MEDIA_IMAGE_NOT_USABLE` passes through unchanged, so the response never says which ID failed or why. Replacing or clearing an Image never deletes it.
- [ ] Shop deactivation is a state transition, so it is two `POST` actions (api.md, URL space): `POST /api/v1/seller/shop/deactivate` sets `INACTIVE`, and `POST /api/v1/seller/shop/reactivate` sets `ACTIVE`. Each returns 200 with the Shop, or 404 `SHOP_NOT_FOUND`. Repeating one returns 200 unchanged. A status change logs the Shop's ID and the owner's ID at INFO.
- [ ] A deactivated Shop can still be read and edited.
- [ ] Profile and status writes are last-write-wins: no `If-Match` and no `CONCURRENT_MODIFICATION`.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** a rename to a taken name (`lower(name)`)

| Requirement | Test |
|---|---|
| Stories 16, 17 | `ShopProfileIT.replacesProfileAndKeepsSlug` |
| Story 18 | `ShopProfileIT.renameToTakenNameIsRefused` |
| Stories 19, 20 | `ShopProfileIT.setsAndClearsLogoAndBanner` |
| Story 21 | `ShopProfileIT.unusableImageIs422` (another User's, `PENDING`, unknown) |
| Stories 22, 23 | `ShopStatusIT.deactivatesAndReactivates` |
| Story 24 | `ShopStatusIT.sameStatusIsHarmless` |
| Story 25 | `ShopStatusIT.inactiveShopCanBeEdited` |
| Story 22–25: no Shop yet | `ShopStatusIT.noShopIs404` |
| NFR: Images never deleted | `ShopProfileIT.setsAndClearsLogoAndBanner` |
| NFR: unique name under concurrency (renames) | `ShopNameRaceIT.concurrentRenames` |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
| Required test: contended write path | `ShopNameRaceIT.concurrentRenames` |
