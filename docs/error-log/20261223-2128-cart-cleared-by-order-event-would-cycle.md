# transactions.md clears the Cart through an `order` event, which would make a module cycle

- **Date/time found:** 2026-12-23 21:28 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** order / order-lifecycle
- **Found by:** grill-with-docs for `order-lifecycle`, checked against the module table in `architecture.md`
- **Fixed by:** `6727cdb` docs: plan order-lifecycle with its spec, tickets and ADR

## What
`docs/standards/transactions.md` (Checkout) listed "clearing the cart" among the work that runs after commit through events. `cart` would then have to listen to an `order` event, but `architecture.md` already gives `order` a dependency on `cart`, and `cart` depends only on `catalog`, `inventory`, `promotion` and `shop`. The listener would add the edge `cart → order` and make a cycle that Spring Modulith's verification rejects. The same line also had checkout start the MoMo payment through an event, while `concurrency.md` lists payment initiation as its own idempotent endpoint.

## Root cause
The checkout rule was written from ADR-0007's "after-commit work runs through events" before the module edges were re-checked (ADR-0022), and nobody compared it with the direction of the `order → cart` edge.

## Fix
`order` removes the checked-out items through a new `CartApi` call inside the checkout transaction, which also stops a Cart from being checked out twice under different keys. `transactions.md` now says so, and names MoMo payment initiation as a separate Buyer endpoint. The `order-lifecycle` checkout ticket will guard it with an integration test that the Cart is emptied in the same commit, and `ModularityTest` guards the graph.

## Lesson
When a standard says work runs "through events", check which module would listen and that the edge points the right way in the module table.
