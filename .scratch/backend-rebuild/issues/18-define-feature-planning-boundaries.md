# Define the feature-level planning boundaries

Type: grilling
Status: resolved
Blocked by: 17
Map: [Backend rebuild](../map.md)

## Question

For each step and milestone in the implementation order ([Decide the implementation order](17-decide-implementation-order.md)), what does one `.scratch/<feature>/` cover, and which open decisions and business rules must that feature settle before it is built?

Inputs:
- the order and step contents in ticket 17's Answer;
- the feature-owned open decisions in [Classify the open engineering decisions](02-classify-open-engineering-decisions.md);
- the business-rule specs the map lists as out of scope (voucher scopes, order state machine, review eligibility, recommendation algorithm, shop status lifecycle), which need a feature to own each one;
- the "left to the spec" items in the disposition answers of tickets 07–12.

## Answer

Resolved with the user (2026-11-29), grilled over two rounds. Every recommendation was accepted.

### Shape of a feature

- **Boundaries:** one `.scratch/<feature>/` folder (a `spec.md` plus its `issues/`) per step of [the implementation order](17-decide-implementation-order.md), and one per milestone. The exception is steps 11–13 (checkout, confirm/ship/auto-complete, cancel), which share one `order-lifecycle` folder. Its single spec is built through its issues in step order, so the order state machine is designed whole.
- **Timing:** just in time. A feature goes through grill-with-docs while the step before it is being built, so planning stays one step ahead.
- **Rules that span the deploy gap:**
  - The `order-lifecycle` spec designs the whole order state machine, including MoMo's payment-pending, payment-expired and refunded states. `momo-payment` then implements transitions that are already designed.
  - The platform voucher's share on cancel is a voucher scoping rule. `vouchers` decides it and extends cancel.
- **Every feature** names its own domain error codes (ticket 13).

### Feature folders and what each must settle before it is built

| Step | Folder | Must settle |
|---|---|---|
| 1 | `accounts-and-auth` | open item 1 (User table name); auth Bucket4j values (login, register, reset, refresh) |
| 2 | `email-verification-and-reset` | the shape of the `notification` recipient directory; templating in the app with sending behind SMTP or a port (item 8 condition) |
| 3 | `admin-user-management` | account status values |
| 4 | `media-upload` | open item 6 (public image delivery); whether an upload records its purpose |
| 5 | `profile-and-avatar` | nothing beyond its contract |
| 6 | `seller-shop` | open items 4 and 9; **shop status lifecycle** |
| 7 | `catalog-and-stock` | product draft and publish rules |
| 8 | `storefront-browse` | details of shop visibility (live once it has an active product) |
| 9 | `cart` | add-item semantics (whether add sets the total); change-variant merge rules |
| 10 | `addresses` | default address rules |
| 11–13 | `order-lifecycle` | **order state machine**, including MoMo's states; order history filters; auto-completion N; checkout Bucket4j values |
| milestone | `demo-seeder` | open item 10 (seeder profile); how fast the performance dataset loader must be |
| milestone | `production-deploy` | open items 5 (Caddy limits), 7 (CORS allowlist), 8 (production email provider) |
| 14 | `momo-payment` | nothing new: it implements the designed states |
| 15 | `vouchers` | **voucher scopes**; the platform voucher's share on cancel (extends `order-lifecycle`) |
| 16 | `reviews` | **review eligibility window** (delivered or completed); review-creation Bucket4j values |
| 17 | `wishlist-and-follows` | nothing beyond its contract |
| 18 | `recommendations-and-feed` | **recommendation algorithm** |
| 19 | `google-sign-in` | linking to an existing account with the same email |
| 19 | `buy-now` | nothing beyond its contract |
| 19 | `keyword-search` | nothing beyond its contract |

Every engineering item in `open-decisions.md`, all five business-rule specs (item 12), and every "left to the spec" item in tickets 07–12 now has exactly one owner.

No ADR: the boundaries are planning choices and reversible. No glossary change.
