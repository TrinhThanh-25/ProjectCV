# ADR-0022: Edges added and removed by the module table re-check

- Status: Accepted
- Date: 2026-11-29
- Amended: 2026-12-04, see the note below
- Amended by: [ADR-0037](0037-module-edges-declared-in-code.md) (edges are declared in code; this ADR stays as the record of the edges it added)
- Amended by: draft ADR "Identity owns accounts and the access token" (`review` reads the reviewer name from `identity`, not from a `UserApi` of `user`, and the avatar edge from `identity` to `media` is dropped: the avatar belongs to `user` later)

## Context
After the feature dispositions (backend-rebuild tickets 07–12), the module table was checked against every retained feature. Several features need data or checks that their owning module couldn't reach. Modulith doesn't let a module reach another module's API through a third one, and it counts an event listener as a dependency.

## Decision
- **`promotion → shop`:** sellers manage their own Shop's vouchers. `promotion` calls `ShopApi` to resolve the caller's Shop, like `order` does (ADR-0017).
- **`cart → shop`:** the cart is grouped by shop and flags items from inactive shops. `cart` reads shop names and statuses from `ShopApi`.
- **`engagement → inventory`:** the wishlist `purchasable` flag includes `OUT_OF_STOCK`. `engagement` reads availability from `InventoryApi`.
- **`user → media`:** the profile avatar must be the caller's own confirmed image, and responses embed its URL.
- **`review → platform`:** review creation is idempotent and uses the idempotency store (ADR-0013).
- **`review → user`:** `review` stores a snapshot of the reviewer's display name and avatar, read from `UserApi` when the review is written or edited.
- **Removed `engagement → user`:** unused. Wishlist and follows key on the caller's ID from `CurrentUser`.
- The graph stays acyclic: `shop`, `user`, `media`, `inventory` and `platform` depend on nothing above them.

Related constraints recorded without new edges:
- `payment` can't listen to `order` (cycle), so `order` calls `PaymentApi` to refund on cancellation and to collect COD on completion.
- `storefront` and `notification` can't call `media`, so image URLs must be derivable from the image ID and configuration (open decision 6; signed URLs ruled out for public images).
- `recommendation` returns product IDs, and `storefront` serves the cards by ID, so no module depends on `storefront` (ADR-0014 unchanged).

## Rejected alternatives
- **Re-export shop or stock data through `catalog`'s API:** leaks other modules' responsibilities into `catalog` (as in ADR-0017).
- **Shop ID or display name as JWT claims:** changes ADR-0006 and goes stale mid-session.
- **Reviewer snapshot kept current from `user` events:** still an edge `review → user`, plus a listener, for little gain.
- **Drop `OUT_OF_STOCK` from the wishlist:** removes a feature ticket 11 kept.

## Note (2026-12-04)
"Open decision 6" is [OD-06](../standards/open-decisions.md), since decided by [ADR-0030](0030-public-images-through-cloudfront-with-urls-derived-in-shared.md).
