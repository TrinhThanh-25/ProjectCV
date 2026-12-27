# 02: Checkout hardening

**What to build:** checkout becomes safe to retry and hard to abuse.
- It requires an `Idempotency-Key`, and a retry with the same key answers the first Checkout without running again.
- It allows 10 checkouts per minute per User, then 429.
- The public Product page's available quantity follows the Reservations a checkout makes.

Covers story 10 (P1), plus NFR 4, NFR 9 (checkout) and NFR 10 (projection).

**Blocked by:** 01 (COD checkout).

**Status:** done

Spec: [Order lifecycle](../spec.md) (Checkout flow step 1, Non-Functional Requirements 4, 9 and 10)

- [x] **Idempotency:** checkout takes an `IdempotentRequest` parameter, and its writer calls `IdempotencyApi.execute` inside its transaction (the writer path: `@Idempotent` only supports an optional key). A missing, blank or malformed key → 400 `VALIDATION_FAILED` with the header's `errors[]` entry. The same key with a different body → 422 `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH`.
- [x] **Existing tests:** ticket 01's checkout tests and `OrderSupport` send a key from now on (adding the header, nothing weakened).
- [x] **Rate limit:**
  - A Bucket4j per-account limit named for checkout, 10 per minute, in `marketplace.rate-limit`, checked before the idempotency key.
  - A hit → 429 `RATE_LIMITED` with `Retry-After`.
- [x] **Documents:**
  - security.md's abuse-protection table gains the checkout limit.
  - `open-decisions.md` OD-05 keeps only review creation and the Caddy limits.
- [x] **OpenAPI:** the committed spec is regenerated (required `Idempotency-Key` header, format `uuid`).

**Contended writes:** none new. The key claim is `platform`'s `ON CONFLICT DO NOTHING`, already covered by `IdempotencyRaceIT`.

| Requirement | Test |
|---|---|
| Story 10 / NFR 9 / Required test: idempotent endpoint replay | `CheckoutIdempotencyIT.retryReplaysTheSameCheckout` (one Checkout exists) |
| Story 10: missing key | `CheckoutIdempotencyIT.missingKeyIs400`, `CheckoutIdempotencyIT.malformedKeyIs400`, `CheckoutIdempotencyIT.blankKeyIs400` |
| Same key, different body | `CheckoutIdempotencyIT.differentBodyIs422` |
| NFR 4 | `CheckoutRateLimitIT.eleventhCheckoutInAMinuteIs429` (with `Retry-After`) |
| NFR 10 (projection) | `CheckoutStockProjectionIT.productPageFollowsReservation` (Awaitility, at most 5 s) |
