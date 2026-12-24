# 03: Follows

**What to build:** a Buyer follows an active Shop, unfollows it, checks whether they follow it, and lists their followed Shops newest-followed first. Unfollowing keeps the row as `UNFOLLOWED`. A deactivated Shop drops out of the list and comes back when reactivated.

Covers stories 11–18 (P1).

**Blocked by:** 02 (Wishlist), which creates `engagement`

**Status:** ready-for-agent

Spec: [Wishlist and follows](../spec.md) (Follow rules, API, Error codes, Schema), [Follows kept as a status (draft ADR)](../../../docs/adr/draft-follows-kept-as-a-status-for-ordered-snapshots.md)

- [ ] **Migration** `db/migration/engagement`: `shop_follows` with `status` (`FOLLOWING`/`UNFOLLOWED`), `followed_at`, the aggregate-root columns, its unique key, list index and two foreign keys without cascade.
- [ ] **`PUT /api/v1/me/followed-shops/{shopId}`:** 204.
  - A `FOLLOWING` row answers 204 with nothing written.
  - Otherwise the Shop must exist and be active (`ShopApi.shops`), else 404 `ENGAGEMENT_SHOP_NOT_FOUND`.
  - Then one guarded upsert: insert at version 0, or set `FOLLOWING`, `version + 1` and `followed_at` only `WHERE status <> 'FOLLOWING'`.
  - Times from the `Clock`. The native statement sets `updated_at`/`updated_by` itself.
- [ ] **`DELETE /api/v1/me/followed-shops/{shopId}`:** 204. One guarded update sets `UNFOLLOWED`, `version + 1` only `WHERE status = 'FOLLOWING'`.
- [ ] **`GET /api/v1/me/followed-shops/{shopId}`:** `{following}`, whatever the Shop's status. An unknown ID → `false`.
- [ ] **`GET /api/v1/me/followed-shops?cursor&size`:** `KeysetPage<FollowedShop>` of `FOLLOWING` rows by `followed_at` desc, Shop ID desc.
  - A read-only join to `shops` with `status = 'ACTIVE'` also selects name, Slug and logo.
  - The query's Javadoc names `shop` as the join's owner.
- [ ] **Documents:** persistence.md ownership map gains `shop_follows`, and the business-status list gains Follow `FOLLOWING`/`UNFOLLOWED`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** follow and unfollow of one Shop (status condition): `FollowRaceIT`. The event assertions join in ticket 04.

| Requirement | Test |
|---|---|
| Story 11 | `FollowIT.followsShop` |
| Story 12 | `FollowIT.followingAgainChangesNothing` (`followedAt` unchanged) |
| Story 13 / NFR 2 | `FollowIT.inactiveAndUnknownShopAnswerTheSame404` (compares the bodies) |
| Story 14 / NFR 11 | `FollowIT.unfollowKeepsRowAsUnfollowed`, `FollowIT.unfollowingAbsentIs204` |
| Story 15 | `FollowedShopListIT.listsNewestFollowedFirstWithFields`, `FollowedShopListIT.refollowMovesFirst`, `FollowedShopListIT.pagesWithCursor` |
| Story 16 | `FollowedShopListIT.inactiveShopDropsOutAndComesBack` |
| Story 17 | `FollowedShopListIT.emptyForNewUser` |
| Story 18 / NFR 3 | `FollowCheckIT.followingTrueThenFalse`, `FollowCheckIT.unknownIdIsFalse` |
| NFR 4 | `FollowedShopListIT.listsNewestFollowedFirstWithFields` asserts the exact field set |
| NFR 6 / Required test: paginated endpoint | `FollowedShopListIT.sizeAbove100Is400`, `FollowedShopListIT.tamperedCursorIs400` |
| NFR 7 / Required test: contended write | `FollowRaceIT.parallelFollowsLeaveOneFollowingRow` |
| NFR 10 / Required test: heavy read endpoint | `FollowedShopListIT.queryCountIsFixed` (`QueryCounter`) |
| NFR 1 / Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
