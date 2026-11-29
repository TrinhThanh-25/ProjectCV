# Decide the implementation order

Type: grilling
Status: resolved
Blocked by: 06
Map: [Backend rebuild](../map.md)

## Question

Once bootstrap is done, in what order are the modules and features built? What is the first vertical slice? Where do these milestones fall: the core buyer flow, the demo seeder milestone (synthetic data and the local-only performance dataset loader), and the first production deploy milestone?

The first production deploy milestone covers the Dockerfile, ECR push, the deploy workflow and Caddy. It also settles open decisions 5 (Caddy limits), 7 (CORS allowlist) and 8 (production email).

The order must respect the acyclic module graph in `architecture.md`, with each module born with its first feature. It must also respect where the deferred `platform` pieces land: the idempotency store comes with the first idempotent feature, and Bucket4j with auth.

Inputs:
- the Answer of [Define the project bootstrap requirements](06-define-bootstrap-requirements.md) (the starting point);
- the module table and ADR-0013 to ADR-0022;
- the disposition answers of tickets 07–12;
- the classification in ticket 02.

## Answer

Resolved with the user (2026-11-29), grilled over two rounds. Every recommendation was accepted, and the user confirmed the assembled order.

### Order after bootstrap

Each module is born with its first feature (marked *born*). Every step depends only on modules born earlier, so the graph stays acyclic.

**Core buyer flow**

1. **Accounts and auth.** `user` is born: register, login, refresh, logout, the sessions list, lockout, and Bucket4j with the auth values. Settles open item 1 (User table name). Registration publishes the verification event from day one.
2. **Email verification and password reset.** `notification` is born with its recipient directory, plus Mailpit.
3. **Admin user management and account status** (`user`).
4. **Media upload.** `media` is born, with MinIO. Settles open item 6 (public image delivery) before any response embeds an image URL.
5. **Profile with avatar.** Adds the `user → media` edge.
6. **Seller registration, shop creation and profile, admin shop suspend and reinstate.** `shop` is born. Settles open items 4 and 9.
7. **Catalog and stock.** `catalog` and `inventory` are born: the category tree migration (ADR-0018), and seller product, variant, option, image and stock management (ADR-0016).
8. **Storefront browse.** `storefront` is born: product list, product detail, shop page, category tree reads.
9. **Cart.** `cart` is born, without vouchers.
10. **Addresses** (`user`).
11. **Checkout with COD.** `order` and `payment` are born, along with the idempotency store in `platform`. Includes checkout's Bucket4j values, the order-placed and new-order emails, and read-only admin orders.
12. **Seller confirm and ship, auto-completion,** plus the shipped email.
13. **Buyer and seller cancel,** plus the cancelled email.

**Demo seeder milestone.** `demo` is born: synthetic data and the local-only performance dataset loader. Settles open item 10.

**First production deploy milestone.** The Dockerfile, ECR push, the deploy workflow and Caddy. Settles open items 5 (Caddy limits), 7 (CORS allowlist) and 8 (production email).

**After deploy**

14. **MoMo.** Payment, refunds including partial ones, and retry until expiry, plus the refunded email.
15. **Vouchers.** `promotion` is born: the voucher wallet and claims, applying vouchers in cart and checkout, and admin platform and seller shop voucher management.
16. **Reviews.** `review` is born: public reads, my and pending reviews, idempotent creation with its Bucket4j values, and admin hiding.
17. **Wishlist and follows.** `engagement` is born.
18. **Recommendations and the followed-shops feed.** `recommendation` is born, and `storefront` gains the feed.
19. **Google sign-in**, then **buy now**, then **keyword search**.

### Decisions

- **First vertical slice:** accounts and auth. Every later feature needs a signed-in `CurrentUser` with roles.
- **Email:** verification and reset are the second feature, so auth stays small. Each order email ships with the order feature that triggers it.
- **Core buyer flow:** ends after cancellation. MoMo and vouchers come after it.
- **Media:** comes before shops and products, so images are in their contracts from the first version.
- **Admin tools:** each ships with its module's feature, not as a batch.
- **Smaller features:**
  - The core path has only what checkout or a believable demo needs (addresses, profile with avatar, and the sessions list in auth).
  - Google sign-in, buy now and keyword search come after deploy.
- **Production deploy:** right after the demo seeder. The first deploy has data and the full core flow. MoMo comes next because its webhook needs a public URL.

No ADR: the order is reversible. No glossary change.
