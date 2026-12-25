# Architecture standards

Rationale:
- [ADR-0001](../adr/0001-modular-monolith-with-spring-modulith.md): modular monolith
- [ADR-0002](../adr/0002-hybrid-module-communication.md): module communication
- [ADR-0012](../adr/0012-layered-module-internals.md): layered internals
- [ADR-0013](../adr/0013-platform-module-for-cross-cutting-infrastructure.md), [ADR-0014](../adr/0014-storefront-read-model.md), [ADR-0015](../adr/0015-demo-seeder-module.md): `platform`, `storefront` and `demo` modules
- [ADR-0037](../adr/0037-module-edges-declared-in-code.md): module edges declared in code. Edge history: [ADR-0022](../adr/0022-edges-from-the-module-table-recheck.md), [ADR-0025](../adr/0025-user-depends-on-platform.md), [ADR-0033](../adr/0033-media-depends-on-platform-for-rate-limits.md)
- [ADR-0039](../adr/0039-dto-mapping-by-record-factories.md): no `mapper` layer

## Modules

One deployable Spring Boot application in one Maven module. Every top-level package under the root package `com.trinhthanh.marketplace` is a Spring Modulith application module.

A **planned** module is not built yet. Its row, including its edges, is design intent, not a rule ([ADR-0036](../adr/0036-documentation-governance.md)). The commit that creates the module confirms or changes it.

| Module | Status | Owns | Depends only on |
|---|---|---|---|
| `shared` | built | Money, `TypedId`, base exceptions, paging types, `Slugs` (a text utility), `UuidV7` (primary keys for rows a native statement writes), `Clock`, `ImageUrls`, the `@Idempotent` marker for endpoints that accept an `Idempotency-Key` (the filter that acts on it is in `platform`), and the image response record (public Image URLs built from the ID and `marketplace.images.public-base-url`, [ADR-0030](../adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md)). No business logic. | nothing |
| `platform` | built | Request pipeline and app-wide infrastructure: the management, docs and deny-all `SecurityFilterChain`s, `SecurityChainApi`, rate limiting, the `ImageUrls` bean and its `marketplace.images.public-base-url` property ([ADR-0030](../adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md)), the idempotency store (`IdempotencyApi`), global Problem Details advice, CORS, ShedLock and event publication tables | `shared` |
| `identity` | built | Accounts, credentials, roles, profile, email verification, password reset, authentication (login, refresh tokens and the Sessions list, Google-linked identities, lockout) and its `/api/v1/auth/**` and audience filter chains, the access token (issue and verify), `UserId`, `SessionId`, `Role`, `CurrentUserApi`, `IdentityApi` (whether an email is verified, for checkout: no caller until `order` is built, kept for the same reason as `AddressApi`), admin user management and account status | `shared`; `platform::api` for rate limits and the API security chain ([ADR-0025](../adr/0025-user-depends-on-platform.md), [the identity-module ADR](../adr/draft-identity-owns-accounts-and-the-access-token.md)). It stores the Profile (display name and Avatar) on `users`, but the Profile endpoints live in `user`, which writes through `ProfileApi` (named interface `identity::profile`, `user` only). Any module may read it through `ProfileReadApi` (named interface `identity::profile-read`). `identity` never depends on `media`: `media` already depends on `identity`, so the reverse edge would be a cycle ([the Profile placement ADR](../adr/draft-profile-stored-in-identity-managed-by-user.md)) |
| `user` | built | The User's saved Addresses and the Address lookup for checkout (`AddressApi`, no caller until `order` is built; kept because its shape is decided and re-adding it costs more than keeping it). The Profile endpoints (display name and Avatar), which write through `identity`'s `ProfileApi` and check an Avatar Image through `media` ([the Profile placement ADR](../adr/draft-profile-stored-in-identity-managed-by-user.md)). | `shared`, `identity::api` (`UserLockApi`, `CurrentUserApi`), `identity::id` (`UserId`), `identity::profile` (`ProfileApi`), `identity::profile-read` (`ProfileReadApi`, `ProfileView`), and `media::api` (`MediaApi`, to check an Avatar Image) |
| `media` | built | Image upload/storage (S3), image metadata | `shared`; `platform::api` for rate limits ([ADR-0033](../adr/0033-media-depends-on-platform-for-rate-limits.md)); `identity::api` for the caller and `identity::id` for the owner's `UserId` |
| `notification` | built | Transactional emails, and its own recipient directory projected from `identity` and `shop` events (read by the `order` emails; the `payment` emails are planned) | `shared`; events only from `identity`, declared as the named interface `identity::event`, plus `identity::id` for the `UserId` they carry (registration, verification, reset, Email change and display name events), and the Order emails from `order::event` (`OrderPlacedEvent`, `OrderShippedEvent`, `OrderCancelledEvent`). Planned: from `shop`, `payment` |
| `shop` | built | Seller shops: profile, owner (the sole member), status (`ACTIVE`/`INACTIVE`, admin suspension planned), logo/banner. `ShopChangedEvent` (`shop::event`), a snapshot published on create, edit, deactivate and reactivate. Reads the caller through `identity::api` and `identity::id`, and checks logo and banner Images through `media::api`. Answers `catalog`'s question which Shop the caller owns (`shop::api`, with its ID in `shop::id`), `cart`'s question about a batch of Shops (`ShopApi.shops`: owner, name, Slug, whether active) and `promotion`'s question which Shop a Slug names (`ShopApi.publicShop`: only an `ACTIVE` Shop, the Shop page's rule). | `shared`, `media::api`, `identity::api`, `identity::id`, `platform::api` for the idempotency key ([ADR](../adr/draft-shop-depends-on-platform-for-idempotency.md)) |
| `catalog` | built | The platform's Category tree and its public read (`GET /api/v1/categories`), and Sellers' Products (create, edit, read, list filtered by status and name; publish, hide and archive, with the first publication time) with their Images. Reads the caller through `identity::api` and `identity::id`, the caller's Shop through `shop::api` and `shop::id`, and checks Images through `media::api`. Options, Variants with prices and SKUs, and Seller stock edits (through `inventory::api`). Every product belongs to a shop. `ProductChangedEvent` (`catalog::event`), a snapshot published after every Product, Option, Variant and Image write, carries the Category's ancestor path ([the snapshots ADR](../adr/draft-projection-events-are-versioned-snapshots.md)). Answers `cart`'s question about a batch of Variants (`catalog::api`: `CatalogApi.cartVariants`) and `engagement`'s about a batch of Products (`CatalogApi.wishlistProducts`). Seller stock edits go through it ([ADR-0016](../adr/0016-catalog-calls-inventory-for-seller-stock.md)). | `shared`, `media::api`, `identity::api`, `identity::id`, `shop::api`, `shop::id`, `inventory::api`, `platform::api` for the idempotency key ([ADR](../adr/draft-catalog-depends-on-platform-for-idempotency.md)) |
| `inventory` | built | Stock per Variant (`available`, `reserved`) and the Seller's On-hand quantity, through `InventoryApi` (`inventory::api`: create, set on-hand, read on-hand, read available (`InventoryApi.available`, for `cart` and `engagement`), delete, `reserve`, which holds a Checkout's Stock as one `ACTIVE` Reservation per Order and Variant, and `commit`, which takes an Order's `ACTIVE` Reservations out of Stock at Shipping, `release`, which gives an Order's `ACTIVE` Reservations back at Cancellation, all three for `order`). Serves no endpoint ([ADR-0016](../adr/0016-catalog-calls-inventory-for-seller-stock.md)). `StockChangedEvent` (`inventory::event`), a snapshot of a Variant's available quantity published on create, set On-hand, reserve, commit and release ([the snapshots ADR](../adr/draft-projection-events-are-versioned-snapshots.md)). | `shared` |
| `promotion` | built | Vouchers. So far Platform vouchers an Admin issues, global or code-only (`/api/v1/admin/platform-vouchers/**`: create with an optional `Idempotency-Key`, offset list newest first with `usedCount` and a status derived from the `Clock`, detail, full `PUT` edit, deactivate), and the same five endpoints for a Seller's own Shop vouchers (`/api/v1/seller/vouchers/**`, the Shop resolved through `shop::api` from the principal), and the public keyset lists of global Platform vouchers and of a Shop's vouchers (`GET /api/v1/vouchers`, `GET /api/v1/shops/{slug}/vouchers`, the Shop through `ShopApi.publicShop`). Also the voucher wallet and Claims, the discount calculation, and Redemptions (`voucher_redemptions`, taken inside checkout's transaction through `PromotionApi.redeem`, with `splitPlatformDiscount` for the Platform discount share). Planned: release on Cancellation and Checkout expiry. Publishes no event. Answers `cart` through `PromotionApi` (`promotion::api`): `quote`, what a basket's applied vouchers and the Buyer's wallet would save, `checkApplicable`, the check an apply runs, and `requireOfScope`, its scope half (404 `PROMOTION_VOUCHER_NOT_FOUND`), which buy now runs on the voucher IDs of its request; all are reads that take no lock. | `shared`; `platform::api` for the idempotency key and, later, Claim rate limits; `shop::api` and `shop::id` for the Seller's Shop; `identity::api` and `identity::id` for the caller |
| `cart` | built | The Buyer's Cart: Cart items (a Variant with a quantity and a selection), shown grouped by Shop with current prices and whether each item can still be bought; add, view, change quantity, remove and select (`/api/v1/me/cart/**`). Reads Variants through `catalog::api` (`CatalogApi.cartVariants`), what is available through `inventory::api` (`InventoryApi.available`) and Shops through `shop::api` (`ShopApi.shops`), at request time and never from `storefront`. Locks the caller's User row before every write. Stores the applied vouchers (`carts`: the Platform voucher; `cart_shop_vouchers`: one Shop voucher per Shop) and applies, replaces and removes them (`PUT`/`DELETE /api/v1/me/cart/platform-voucher` and `/shops/{shopId}/voucher`), asking `promotion::api` to check each apply and to quote what the applied vouchers and the Buyer's wallet save on the selected items. Answers checkout through `CartApi` (`cart::api`): the selected items with each one's unavailable reason and the applied vouchers with their quote, computed by the code that builds `GET /api/v1/me/cart`, under the User row lock, and their removal together with the used vouchers, both inside `order`'s transaction. `CartApi.buyNow` answers a buy now the same way for one Variant sent in the request: the item, its unavailable reason (the Cart's own rule), the own-Shop flag and the vouchers' quote, with no lock and no write and no Cart row read. | `shared`; `identity::api` (`UserLockApi`, `CurrentUserApi`) and `identity::id` (`UserId`); `catalog::api` for the Variants' names, prices and Images; `inventory::api` for what is available; `shop::api` and `shop::id` for the Shops' names and whether they are active; `promotion::api` for the quote and the apply check |
| `order` | built | Checkout orchestration, Checkouts and per-Shop Orders with copies of the Address and items, and the shipping fee (`marketplace.order.shipping-fee`). So far COD checkout (`POST /api/v1/me/checkouts`, required `Idempotency-Key`, rate-limited per User), in one local transaction ([ADR-0007](../adr/0007-single-local-transaction-for-checkout.md)). Seller Order confirmation and Shipping (`POST /api/v1/seller/orders/{id}/confirm` and `/ship`, optional `Idempotency-Key`), the Buyer's confirm receipt (`POST /api/v1/me/orders/{id}/confirm-receipt`), and Buyer and Seller cancellation (`POST /api/v1/me/orders/{id}/cancel`, `/api/v1/seller/orders/{id}/cancel`), each one status-guarded UPDATE. The hourly auto-completion job (`marketplace.order.auto-complete-after`, default `P7D`) completes Shipped Orders through the same transition, at most 100 per run. A checkout request may carry a `buyNow` object (one Variant, a quantity, optionally a Shop voucher and a Platform voucher) in place of the selected Cart items: it reads `CartApi.buyNow`, refuses the Buyer's own Shop with 422 `ORDER_OWN_PRODUCT`, never calls `CartApi.remove`, and shares every other step. `GET /api/v1/me/checkouts/buy-now-quote` prices the same purchase in a read-only transaction through the same `CartApi.buyNow` (no email gate, no rate limit, no key), flags a short Stock or a voucher that doesn't qualify, and refuses only when there is nothing to quote. Publishes `OrderPlacedEvent`, `OrderShippedEvent` and `OrderCancelledEvent` (`order::event`, for the Order emails) and `OrderCompletedEvent` (`buyerId`, `completedAt` and each item's `orderItemId`, `productName`, `optionValues` and `imageId` were added for `review`'s listener). It resolves the seller's shop through `shop` ([ADR-0017](../adr/0017-order-calls-shop-for-seller-orders.md)); cancellation and completion call `PaymentApi` synchronously to void or collect, because `payment` can't listen to `order`. | `shared`; `cart::api` for the selected items and their removal (`cart` can't listen to `order`, which depends on it); `inventory::api` to reserve Stock; `user::api` and `user::id` to copy the Address; `payment::api` to create the Payment; `identity::api`, `identity::id` and `identity::exception` for the caller and the Email verification gate (`IdentityApi`, `IDENTITY_EMAIL_NOT_VERIFIED`); `shop::api` and `shop::id` for the Seller's Shop (ADR-0017); `platform::api` for idempotency and rate limits. `promotion::api` and `promotion::exception` to redeem the vouchers and split the Platform discount. Planned: `catalog` (no caller yet) |
| `payment` | built | Payments, one per Checkout with one line per Order, through `PaymentApi` (`payment::api`: create, collect an Order's COD line, and each Order's method and line status). COD only. Serves no endpoint. Planned: payment attempts and refunds, the `PaymentProvider` port and the MoMo adapter, and the payment succeeded and refunded events (`momo-payment`). | `shared`, because `order` calls it inside its own transaction and it needs nothing else. Planned: `platform` |
| `review` | built | Reviewable Order items and the Pending reviews list (`GET /api/v1/me/pending-reviews`), recorded from `OrderCompletedEvent` with the Review window (`marketplace.review.window`, default `P30D`). Reviews (`POST /api/v1/me/reviews`: rating, comment, up to 10 photos, a reviewer name and Avatar snapshot) with the Product's rating totals, published as `ProductRatingChangedEvent` (`review::event`). Planned: edit, idempotent review creation, admin hiding of reviews | `shared`; `order::event` for the listener (it reads no `order` table and calls no `order` API); `identity::api` and `identity::id` for the caller; `identity::profile-read` (`ProfileReadApi`, the reviewer snapshot); `media::api` and `media::exception` for the photos; `platform::api`, unused until idempotent review creation |
| `engagement` | built | What a Buyer keeps for later: the Wishlist, Products saved with their current name, Image, price range and Shop, and whether each can still be bought (`purchasable`, `unavailableReason`); save, remove, check and list (`/api/v1/me/wishlist/**`), and the Shops a Buyer follows (follow, unfollow, check and list, `/api/v1/me/followed-shops/**`; the list reads `shops` through a read-only join owned by `shop`). Reads Products through `catalog::api` (`CatalogApi.wishlistProducts`), what is available through `inventory::api` (`InventoryApi.available`) and Shops through `shop::api` (`ShopApi.shops`), at request time and never from `storefront`. `FollowChangedEvent` (`engagement::event`), a snapshot of a Follow published on every change of its status, never for a no-op ([the snapshots ADR](../adr/draft-projection-events-are-versioned-snapshots.md)). Planned: the own-Shop rule. | `shared`; `identity::api` (`CurrentUserApi`) and `identity::id` (`UserId`) for the caller; `catalog::api` for the saved Products' details; `shop::api` and `shop::id` for the Shops' names and whether they are active (and for whether a Shop can be followed); `inventory::api` for what is available |
| `recommendation` | planned | Recommendations, returned as product IDs (cards come from `storefront`) | events only, from `order`, `catalog`, `review`, `engagement` |
| `storefront` | built | Buyer browse reads from event-fed projections of its own: so far the Product page (`GET /api/v1/products/{slug}`) with each Variant's available quantity and the Shop page (`GET /api/v1/shops/{slug}`), fed by `catalog::event`, `shop::event` and `inventory::event`, the Follower count on the Shop page, fed by `engagement::event`, and ratings, fed by `review::event`: the Product rating and review count on the Product page and card, and the Shop rating and review count on the Shop page (summed over its Product rows). A Product is visible to buyers when it and its Shop are `ACTIVE`. Planned: the Product list, the followed-shops feed, product cards by IDs, and their statistics. A Shop is visible when it is active with at least one active product. | `shared`; events only, `catalog::event`, `shop::event`, `inventory::event` and `engagement::event`; `identity::id` for the `UserId` the Follow event carries. `review::event` for `ProductRatingChangedEvent`. Planned: from `order` |
| `demo` | planned | Demo data seeding through other modules' public APIs, under the seeder profile only. | any business module's `*Api` |

- Every module MAY depend on `shared`. *(auto: `ModularityTest`)*
- The module dependency graph is acyclic. *(auto: `ModularityTest`)*
- `shared` is declared `@ApplicationModule(type = OPEN)`, so every sub-package of the kernel is reachable without named interfaces. *(config: `shared/package-info.java`)*
- A module's edges are declared with `@ApplicationModule(allowedDependencies = …)` in its `package-info.java`, and the table mirrors them ([ADR-0037](../adr/0037-module-edges-declared-in-code.md)). *(auto: `ModularityTest`)*
- Adding a module or an edge changes the declaration and the row in the same commit as the code, with a one-line reason for the edge. *(review)*

## Module structure

- A module's **public API** lives in sub-packages of its root, one per kind, each declared a named interface named after the folder in its `package-info.java` ([the named-interface folders ADR](../adr/draft-public-types-in-named-interface-folders.md)). *(auto: `ModularityTest`, which rejects access to another module's undeclared packages)*

| Public folder | Contents | Named interface |
|---|---|---|
| `api` | `*Api` interfaces and the records and enums they take or return | `<module>::api` |
| `event` | Event records | `<module>::event` |
| `id` | Typed IDs: records implementing `TypedId` | `<module>::id` |
| `exception` | The module's `*ErrorCode` enum | `<module>::exception` |
| `profile` | `identity` only: `ProfileApi` (the writes), apart from `api` because only `user` may depend on it | `identity::profile` |
| `profile-read` | `identity` only: `ProfileReadApi` and `ProfileView`, the read side of the Profile, open to every module | `identity::profile-read` |

- A module's root package holds only `package-info.java`. *(auto: `ArchitectureRulesTest.publicTypesLiveInTheirNamedInterface`)*
- Each public type sits in the folder for its kind. *(auto: `ArchitectureRulesTest.publicTypesLiveInTheirNamedInterface`)*
- `allowedDependencies` names the named interfaces a module uses (`identity::api`), never a bare module name. *(auto: `ModularityTest`)*
- Everything else lives in the module's `internal` package, organised as layers. *(review)*

| Package under `internal` | Contents | May depend on |
|---|---|---|
| `web.buyer`, `web.seller`, `web.admin` | One package per audience the module serves, each split into `controller` (controllers and their helpers), `request` (request DTO records, query-parameter records and their helpers) and `response` (response DTO records) | `service` |
| `service` | `*Service` and `*QueryService` (transaction boundary), writers, and the records they return | `entity`, `repository`, `integration`, other modules' public API |
| `entity` | JPA entities: the module's domain model, with the enums they map in `entity.enums` | nothing else |
| `repository` | Spring Data repositories and custom repository fragments | `entity` |
| `integration` | Clients and adapters for external systems (S3, MoMo, email, …), with their exceptions in `integration.exception` | nothing else |
| `config` | `@Configuration` classes, with the `@ConfigurationProperties` records in `config.properties` | any package of its own module |

- Each package depends only on the packages in its row, plus `shared`. *(auto: `ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure`)*
- `@Configuration` classes live in `internal.config`. *(auto: `ArchitectureRulesTest.configurationOnlyInConfigPackages`)*
- Signed-out and public endpoints (`/api/v1/auth/**`, public reads) go in `web.buyer`. *(review)*
- Controllers live in `web.<audience>.controller`, `*Request` records in `web.<audience>.request` and `*Response` records in `web.<audience>.response`. *(auto: `ArchitectureRulesTest.webClassesLiveInTheirFolder`)*
- An enum a JPA entity maps lives in `entity.enums`, and an exception an integration adapter throws lives in `integration.exception`. *(review)*
- A service reads configuration through a value record that its `config` class builds, since `service` can't depend on `config`. *(auto: `ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure`)*
- A module MAY have one more package under `internal` when the code is a separate technical concern that no row above fits and several classes share it, such as `identity.internal.security` (the access token, its converter and the current-caller adapter). It depends only on its own module's packages and on `shared`, and nothing under `internal` outside the module reaches it. *(review)*
- `service` MAY have feature sub-packages (`service.session`). Use them when the package passes about 15 files. *(review)*
- A feature sub-package SHOULD depend only on the `service` root, which holds the code several features share (the User-row lock, token generation). *(review)*
- Not yet on the `service` root: `identity.internal.service`'s feature sub-packages still import each other. Their re-layout waits until the credential-change rule next changes. *(review)*
- A typed ID belongs to the module that owns the concept (`identity.id.UserId`, `user.id.AddressId`). A module that needs it takes it from the owner's `id` named interface. `TypedId` alone lives in `shared`. *(review)*
- JPA entities are the domain model of their module and never leave it. *(auto: `ArchitectureRulesTest` rules 8, 10)*

## Cross-module communication

- **Synchronous call** to another module's `*Api` interface when the caller needs an answer now. *(auto: `ModularityTest`, only the public API is reachable)*
- **Domain event** for side effects after a state change. *(review)*
- Publish with `ApplicationEventPublisher`. Handle with `@ApplicationModuleListener` (after commit, async, own transaction). *(review)*
- Events are durable through the Spring Modulith Event Publication Registry on Postgres, and completed publications are deleted ([ADR-0026](../adr/0026-email-secrets-travel-in-events.md)). *(config: `spring.modulith.events.completion-mode: delete`)*
- An event is an immutable record in the publisher's `event` package, named in the past tense with the `Event` suffix (`OrderPlacedEvent`). *(auto: `ArchitectureRulesTest.eventsAreRecords`; the name and tense: review)*
- An event carries IDs and essential values, never entities. *(auto: `ArchitectureRulesTest` rule 10)*
- Once an event record is merged into `main`, it changes only by adding fields, because a pending publication is stored as JSON and must still deserialize. A breaking change is a new event type. *(review)*
- Every listener is idempotent, because delivery is at-least-once. *(review)*
- No external message broker. *(review)*

## Layering rules

Rule N is checked by `ArchitectureRulesTest.ruleNN_…`, unless marked otherwise. Numbers are never reused. Rules 1–5, 13 and 16 find the web, service and repository layers by package. Rule 7 finds DTOs by the `Request` and `Response` suffix.

1. Controllers don't access repositories.
2. Controllers don't depend on JPA entities.
3. Services don't depend on controllers.
4. Repositories don't depend on services or controllers.
5. Entities don't depend on services, controllers or repositories.
6. Retired with the mapper layer ([ADR-0039](../adr/0039-dto-mapping-by-record-factories.md)).
7. DTOs don't depend on JPA entities.
8. JPA entities stay internal to their owning module.
9. Repositories stay internal to their owning module.
10. Public module APIs don't expose JPA entities or repositories.
11. No JPA relationship crosses modules. Reference another module's data by UUID only.
12. `shared` doesn't depend on business modules.
13. Controllers don't declare `@Transactional`. Where it goes: [transactions.md](transactions.md#boundaries).
14. Transaction management stays outside the web layer.
15. No field injection. Use constructor injection.
16. Services don't return `ResponseEntity`.
17. Only classes under `internal.repository` use low-level database APIs: `EntityManager`, `JdbcClient`, `JdbcTemplate`, `DataSource`, `java.sql`.
18. Only classes under `internal.integration` use external SDKs and external-system clients (the AWS SDK, libvips, an HTTP client for MoMo or mail).
    - `internal.config` MAY construct and configure these clients, but performs no business operation. *(review)*
    - An exception to rules 17 and 18 needs the user's approval and an ADR before it lands. *(review)*
19. Only `platform` and `identity` read `SecurityContextHolder`. Every other module reads the caller through `CurrentUserApi`.
20. Production code doesn't depend on testing libraries.

## Naming

| Suffix | Role | Check |
|---|---|---|
| `*Controller` | REST controller | `ArchitectureRulesTest.controllersAreSuffixedController` |
| `*Service` | Command use case (application service) | review |
| `*QueryService` | Read use case | review |
| `*Writer` | The transactional half of an orchestrator/writer pair ([transactions.md](transactions.md#no-slow-work-inside-a-transaction)) | review |
| `*View` | A record a service returns to its callers | review |
| `*Properties` | A `@ConfigurationProperties` class, in `config` | review |
| `*Repository` | Spring Data repository | `ArchitectureRulesTest.repositoriesAreSuffixedRepository` |
| `*Api` | Module public interface | review |
| `*Event` | Domain event, past tense | review |
| `*Request` / `*Response` | API DTO records | review |
| `*Exception` | Exception | review |

- A class takes the suffix of its role. Any other class in `service` is named for what it is, with no invented suffix. *(review)*
- Existing writers keep their names (`AccountService`, `ImageRecords`). The `*Writer` suffix applies to new ones. *(review)*

## Caching

- No cache by default. *(review)*
- A cache MAY be added where a measurement shows the uncached read is too slow, using Caffeine via `@Cacheable`. *(review)*
- Each cache is documented with its TTL and invalidation rule. *(review)*
- No Redis. *(review)*

## Planned

- `ArchitectureRulesTest` rule 6 and the `Mapper` layer are gone ([ADR-0039](../adr/0039-dto-mapping-by-record-factories.md)). The number is not reused.
