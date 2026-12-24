# ADR (draft): Follows are kept as a status so their snapshots stay ordered

- Status: Accepted
- Date: 2026-12-23
- Applies: [Events that feed a projection are versioned snapshots](draft-projection-events-are-versioned-snapshots.md).
- Decided in: [wishlist-and-follows](../../.scratch/wishlist-and-follows/spec.md) grilling, Q8 and Q10.

## Context
`storefront` shows a Shop's Follower count (ADR-0014), and step 18's Followed-shops feed needs to know which Shops each Buyer follows. Both come from `engagement` by events, which arrive at least once and in no fixed order. The versioned-snapshot ADR orders them by a version that increases with every write to the row. A follow followed by an unfollow is two writes to one (User, Shop) pair, and if unfollowing deleted the row, the next follow would start a new row at version 0, behind the unfollow it must overtake. persistence.md forbids a generic soft-delete column but says to use a business status instead of deleting where the domain has one.

## Decision
- A Follow row is never deleted. `shop_follows.status` is `FOLLOWING` or `UNFOLLOWED`, a business status. Unfollowing and following again flip it, and each flip increments the row's `version`.
- After each flip, `engagement` publishes one snapshot per row: `FollowChangedEvent {userId, shopId, following, version}`. A no-op (following a Shop already followed, unfollowing one not followed) writes nothing and publishes nothing.
- `storefront` keeps a projection of these rows, applying a snapshot only if its version is newer, and counts `following` rows when a shop page is read.

## Rejected alternatives
- **Hard-delete on unfollow, with the version taken from a per-User counter:** a second row to lock on every follow, just to stand in for the one being deleted.
- **Hard-delete, ordered by time:** the versioned-snapshot ADR already rejects the clock (two writes in one millisecond tie).
- **One snapshot per Shop with a stored follower count:** a popular Shop's counter row becomes a lock hotspot, and the feed would still need per-Buyer events.

## Consequences
- `shop_follows` keeps one row for every (Buyer, Shop) pair that ever followed, bounded by Buyers × Shops.
- Every read of active Follows filters on `status = 'FOLLOWING'`.
- The Wishlist publishes no events, so its rows are hard-deleted. If `recommendations-and-feed` later needs wishlist events, it faces the same choice.
