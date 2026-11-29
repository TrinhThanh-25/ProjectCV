# Open decisions

These decisions have not been made yet. Before implementing anything that depends on one of them, stop and ask the user. Once an item is decided, move the answer into the standard that owns the topic and delete the item from this list.

## Naming
1. **User table name.** The `user` module's schema is `identity` and the Order table is `orders`. The User entity's table still needs a name, since `user` is a reserved word.

## API
4. **Seller registration endpoint.** Its path and request body, and whether it is idempotent when the user is already a `SELLER`.

## Security
5. **Rate limit values.** Bucket4j limits per endpoint and the Caddy per-IP limits.
6. **Public image delivery.** The bucket is private. Still to choose: public-read thumbnails or CloudFront. Constraint: an image URL must be derivable from the image ID and configuration without calling `media`, because `storefront` and `notification` are events-only. Signed URLs are ruled out for public images (ADR-0022).
7. **CORS allowlist.** The frontend origin(s).
8. **Production email provider.** Mailpit is local only. The `notification` module needs a production sender.
9. **Role changes and live access tokens.** After seller registration, how the caller's new `SELLER` role reaches their token: the response issues new tokens, or the client refreshes.

## Delivery
10. **Demo seeder profile.** Run it under `local`, or under a separate `demo` profile.

## Business rules (feature specs, not engineering standards)
12. To be specified under `.scratch/<feature>/`:
    - voucher scopes (platform vs shop)
    - the order status state machine
    - review eligibility window
    - the recommendation algorithm
    - shop status lifecycle now that seller registration needs no approval
