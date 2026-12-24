# 09: Order emails

**What to build:**
- When an Order starts awaiting confirmation, the Buyer gets an order-placed email and the Shop owner gets a new-order email.
- When it ships, the Buyer gets an email with the carrier and tracking number.
- When one side cancels, the other side gets an email with the reason.

Covers stories 32–35 (P2).

**Blocked by:** 05 (Seller confirm and ship) and 07 (Buyer and Seller cancel).

**Status:** ready-for-agent

Spec: [Order lifecycle](../spec.md) (Events, Modules and edges: `notification`)

- [ ] **Events in `order::event`,** each published only when its transition changed a row (or at checkout):
  - `OrderAwaitingConfirmationEvent(orderId, checkoutId, buyerId, shopId, shopOwnerId, shopName, payable)`, from checkout, per COD Order.
  - `OrderShippedEvent(orderId, buyerId, shopName, carrierName, trackingNumber)`.
  - `OrderCancelledEvent(orderId, buyerId, shopOwnerId, shopName, cancelledBy, reason)`.
  - The Shop owner comes from `ShopApi.shops`.
- [ ] **`notification` listeners** for the three events, each looking up the recipient in its recipient directory by `UserId` and sending through the existing templating and mail port:
  - placed → the Buyer;
  - new order → the Shop owner;
  - shipped → the Buyer;
  - cancelled → the side that didn't cancel.
  - Delivery runs after commit, and a repeated delivery behaves like the other `notification` listeners.
- [ ] **Templates:** four emails. No recipient address line in the Seller email beyond what the Order detail shows the Seller; no note text.
- [ ] **Documents:** `architecture.md`'s `notification` row gains `order::event`, and its "no reader" note on the recipient directory goes.

**Contended writes:** none.

| Requirement | Test |
|---|---|
| Story 32 | `OrderEmailIT.buyerGetsOrderPlaced` (`RecordingMailSender`, Awaitility) |
| Story 33 | `OrderEmailIT.shopOwnerGetsNewOrder` |
| Story 34 | `OrderEmailIT.buyerGetsShippedWithTracking` |
| Story 35 | `OrderEmailIT.sellerCancelEmailsBuyer`, `OrderEmailIT.buyerCancelEmailsShopOwner` |
| Required test: event listener | `OrderEmailIT.repeatedEventBehavesLikeOtherListeners` |
