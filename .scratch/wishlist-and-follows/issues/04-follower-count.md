# 04: Follower count

**What to build:** each change of a Follow's status publishes `FollowChangedEvent`. `storefront` keeps a versioned projection of Follows and shows `followerCount` on the shop page.

Covers stories 19–20 (P1).

**Blocked by:** 03 (Follows)

**Status:** ready-for-agent

Spec: [Wishlist and follows](../spec.md) (Events and the projection, Schema), [versioned snapshots (draft ADR)](../../../docs/adr/draft-projection-events-are-versioned-snapshots.md), [Follows kept as a status (draft ADR)](../../../docs/adr/draft-follows-kept-as-a-status-for-ordered-snapshots.md)

- [ ] **`engagement::event`:** `FollowChangedEvent {userId (UserId), shopId (ShopId), following, version}`, published with `ApplicationEventPublisher` inside the write's transaction, only when the follow upsert or unfollow update changed a row.
- [ ] **Migration** `db/migration/storefront`: `storefront_shop_follows` (PK `(user_id, shop_id)`, `version`, `following`, timestamps) with a partial index on `shop_id WHERE following`. No foreign key.
- [ ] **Listener:** `storefront` upserts the row only if the snapshot's version is newer, in one statement. An ignored snapshot logs the IDs and both versions at DEBUG. `storefront`'s `package-info` gains `engagement::event` and `identity::id`.
- [ ] **Shop page:** `followerCount` is `count(*)` of the Shop's `following` rows, read when the page is served. 0 when there are none.
- [ ] **Documents:** architecture.md `storefront` row lists `engagement` among its built event sources. persistence.md ownership map gains `storefront → storefront_shop_follows`.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none new. The listener's upsert is guarded by version. `FollowRaceIT` gains the event and count assertions for 03's paths.

| Requirement | Test |
|---|---|
| Story 19 / NFR 9 | `FollowerCountIT.countsFollowsAndUnfollows` (Awaitility, ≤ 5 s) |
| Story 20 | `FollowerCountIT.newShopShowsZero` |
| NFR 7 | `FollowRaceIT.parallelFollowsPublishOneEvent`, `FollowRaceIT.racingFollowAndUnfollowCountMatchesFinalStatus` |
| NFR 9 / Required test: event listener | `FollowProjectionIT.repeatedSnapshotChangesNothing`, `FollowProjectionIT.olderSnapshotIsIgnored` (direct events) |
| NFR 10 | `FollowerCountIT.countsFollowsAndUnfollows` keeps the shop page's `QueryCounter` guard fixed |
