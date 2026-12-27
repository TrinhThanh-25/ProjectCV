# 02: Buy-now quote

**What to build:** `GET /api/v1/me/checkouts/buy-now-quote` answers what a buy-now checkout with the same parameters would cost: the line, the discounts, the shipping fee and the payable total. It flags an item short of Stock or a voucher that doesn't qualify instead of refusing, and lists the Shop's vouchers and the Buyer's wallet with their savings. It refuses only when there is nothing to quote.

Covers stories 12–15 (P2).

**Blocked by:** 01 (Buy-now checkout: `CartApi.buyNow`, `requireOfScope`, `ORDER_OWN_PRODUCT`).

**Status:** ready-for-agent

Spec: [Buy now](../spec.md) (Quote endpoint, `CartApi.buyNow`)

- [ ] **Endpoint:** `GET /api/v1/me/checkouts/buy-now-quote` in `CheckoutController`. The query parameters are `variantId` and `quantity` (≥ 1), both required, and the optional `shopVoucherId` and `platformVoucherId`. Signed-in only: no email gate, no rate limit, no key.
- [ ] **Service:** a read-only transaction that calls `CartApi.buyNow`, refuses `ownShop` with 422 `ORDER_OWN_PRODUCT`, refuses an unknown Variant, or one whose Product or Shop isn't visible, with 422 `ORDER_ITEMS_UNAVAILABLE` and no Product data (the spec's refusal order), and adds the shipping fee from `ShippingFee`.
- [ ] **Response:** the fields the spec lists. When the item can't be bought, the merchandise, both discounts and the payable total are 0.
- [ ] **Documents:** architecture.md's `order` row gains the quote endpoint.
- [ ] **OpenAPI:** the committed spec is regenerated.

**Contended writes:** none: the endpoint only reads.

| Requirement | Test |
|---|---|
| Story 12, NFR 4 | `BuyNowQuoteIT.amountsMatchTheCheckout` (with both vouchers) |
| Story 13 | `BuyNowQuoteIT.outOfStockIsFlagged`, `BuyNowQuoteIT.ineligibleVoucherIsFlagged` |
| Story 14 | `BuyNowQuoteIT.listsShopVouchersAndWallet` |
| Story 15 | `BuyNowQuoteIT.ownShopIs422`, `BuyNowQuoteIT.unknownVariantIs422`, `BuyNowQuoteIT.unknownVariantWithShopVoucherIs422`, `BuyNowQuoteIT.wrongScopeVoucherIs404` |
| Story 15, NFR 1 | `BuyNowQuoteIT.hiddenProductRevealsNothing`, `BuyNowQuoteIT.inactiveShopRevealsNothing` |
| NFR 1 | `SecuredEndpointsIT` (automatic); `BuyNowQuoteIT.unverifiedEmailMayQuote` |
| NFR 2 | `BuyNowQuoteIT.wrongScopeVoucherIs404` |
| NFR 3 | `BuyNowQuoteIT.quantityBelowOneIs400` |
| NFR 7 / Required test: heavy read endpoint | `BuyNowQuoteIT.queryCountIsFixed` (`QueryCounter`, a Shop with several vouchers and a full wallet) |
| Required test: secured endpoint | `SecuredEndpointsIT` (automatic) |
