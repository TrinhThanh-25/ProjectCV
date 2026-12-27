# 05: Own Shop, own Products, reason precedence

**What to build:** the P2 rules. A Seller can't follow their own Shop, but can save their own Products. When several reasons apply to a Wishlist item, the one the Buyer can't fix comes first.

Covers stories 21–23 (P2).

**Blocked by:** 04 (Follower count), since story 21 checks the Follower count is unchanged

**Status:** ready-for-agent

Spec: [Wishlist and follows](../spec.md) (Wishlist rules, Follow rules, Error codes)

- [ ] **Own Shop:** follow checks the Shop's owner from `ShopApi.shops` after the active check. The caller's own Shop → 422 `ENGAGEMENT_OWN_SHOP`, nothing written, no event.
- [ ] **Own Products:** saving checks no owner. A test pins it.
- [ ] **Precedence:** `PRODUCT_UNAVAILABLE` before `SHOP_UNAVAILABLE` before `OUT_OF_STOCK`. A test pins it.
- [ ] **OpenAPI:** the committed spec is regenerated (the new code).

**Contended writes:** none.

| Requirement | Test |
|---|---|
| Story 21 | `FollowIT.ownShopIs422` (Follower count unchanged) |
| Story 22 | `WishlistAddIT.sellerSavesOwnProduct` |
| Story 23 | `WishlistAvailabilityIT.hiddenBeatsOutOfStock`, `WishlistAvailabilityIT.inactiveShopBeatsOutOfStock` |
