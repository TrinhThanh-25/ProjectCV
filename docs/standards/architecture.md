# Architecture standards

Rationale:
- [ADR-0001](../adr/0001-modular-monolith-with-spring-modulith.md): modular monolith
- [ADR-0002](../adr/0002-hybrid-module-communication.md): module communication
- [ADR-0012](../adr/0012-layered-module-internals.md): layered internals
- [ADR-0013](../adr/0013-platform-module-for-cross-cutting-infrastructure.md), [ADR-0014](../adr/0014-storefront-read-model.md), [ADR-0015](../adr/0015-demo-seeder-module.md): `platform`, `storefront` and `demo` modules
- [ADR-0022](../adr/0022-edges-from-the-module-table-recheck.md): edges added and removed by the module table re-check
- [ADR-0025](../adr/0025-user-depends-on-platform.md): `user → platform`
- [ADR-0033](../adr/0033-media-depends-on-platform-for-rate-limits.md): `media → platform`

## Modules

One deployable Spring Boot application in one Maven module. Every top-level package under the root package `com.trinhthanh.marketplace` is a Spring Modulith application module.

| Module | Owns | MUST depend only on |
|---|---|---|
| `shared` | Money, ID types, base exceptions, paging types, `Clock`, `CurrentUser` interface, `ImageUrls` and the image response record (public Image URLs built from the ID and `media.public-base-url`, [ADR-0030](../adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md)). No business logic. | nothing |
| `platform` | Request pipeline and app-wide infrastructure: main `SecurityFilterChain`, `CurrentUser` implementation, rate limiting, idempotency store, global Problem Details advice, CORS, ShedLock and event publication tables | `shared` |
| `user` | Accounts, credentials, roles, profile (avatar through `media`), addresses, email verification, password reset, authentication (login, refresh-token families and the sessions list, Google-linked identities, lockout) and its `/api/v1/auth/**` filter chain, admin user management and account status | `shared`, `media`, `platform` ([ADR-0025](../adr/0025-user-depends-on-platform.md)) |
| `media` | Image upload/storage (S3), image metadata | `shared`, `platform` ([ADR-0033](../adr/0033-media-depends-on-platform-for-rate-limits.md)) |
| `shop` | Seller shops: profile, owner (the sole member), status including admin suspend and reinstate, logo/banner | `shared`, `media` |
| `catalog` | Categories (including the public read-only category tree), products, product status and first publication time, variants, options, prices. Every product belongs to a shop. Product events carry the category's ancestor path. Seller stock edits go through it ([ADR-0016](../adr/0016-catalog-calls-inventory-for-seller-stock.md)). | `shared`, `media`, `shop`, `inventory` |
| `inventory` | Stock per variant, reservations. Publishes an availability-changed event per Variant. Serves no endpoint ([ADR-0016](../adr/0016-catalog-calls-inventory-for-seller-stock.md)). | `shared` |
| `promotion` | Vouchers, redemption rules, usage counts, the voucher wallet and claims, admin platform voucher management and seller shop voucher management (caller's Shop resolved through `shop`) | `shared`, `shop` |
| `cart` | Carts and cart items, grouped by shop | `catalog`, `inventory`, `promotion`, `shop` |
| `order` | Checkout orchestration, checkouts, per-shop orders, order lifecycle including seller handling and cancellation, shipping fee. Resolves the seller's shop through `shop` ([ADR-0017](../adr/0017-order-calls-shop-for-seller-orders.md)). Cancellation and completion call `PaymentApi` synchronously to refund or collect, because `payment` can't listen to `order`. | `cart`, `catalog`, `inventory`, `promotion`, `payment`, `user`, `shop`, `platform` |
| `payment` | Payment records, payment attempts and refunds, `PaymentProvider` port, COD and MoMo adapters. Publishes payment succeeded and refunded events. | `shared`, `platform` |
| `review` | Reviews, ratings, review images, reviewer display snapshot (from `user` on write and edit), idempotent review creation, admin hiding of reviews | `catalog`, `media`, `order`, `user`, `platform` |
| `engagement` | Wishlisted products (with the `purchasable` flag), followed shops | `catalog`, `shop`, `inventory` |
| `recommendation` | Recommendations, returned as product IDs (cards come from `storefront`) | events only, from `order`, `catalog`, `review`, `engagement` |
| `notification` | Transactional emails, and its own recipient directory projected from `user` and `shop` events | events only, from `user`, `shop`, `order`, `payment` |
| `storefront` | Buyer browse reads (product list, product detail, shop page, followed-shops feed, product cards by IDs) with their statistics, from event-fed projections. Decides shop visibility to buyers: active with at least one active product. | events only, from `catalog`, `shop`, `order`, `review`, `engagement`, `inventory` |
| `demo` | Demo data seeding through other modules' public APIs, under the seeder profile only. No schema. | any business module's `*Api` |

- Every module MAY depend on `shared`. The module dependency graph MUST stay acyclic. *(auto: Modulith `ApplicationModules.verify()`)*
- `shared` is declared `@ApplicationModule(type = OPEN)`. Modulith treats a module's sub-packages as internal unless they are exposed, and `shared` is a kernel whose every sub-package (`money`, `id`, `error`, `paging`, `security`, `mapping`) is meant for all modules. OPEN exposes them without listing named interfaces, and adds no dependency edge. *(config)*
- Adding a module or a dependency edge MUST be recorded in a new ADR before the code lands. *(review)*

## Module structure

- A module's **public API** lives in the module's root package: `*Api` interfaces, the request/response records those interfaces use, and event records. *(auto: Modulith)*
- Everything else lives in the module's `internal` package, organised as layers. *(auto: Modulith for visibility; ArchUnit for layers)*

| Package under `internal` | Contents | May depend on |
|---|---|---|
| `web.buyer`, `web.seller`, `web.admin` | Controllers and request/response DTO records, one package per audience the module serves | `service`, `mapper` |
| `service` | `*Service` and `*QueryService` (transaction boundary) | `entity`, `repository`, `integration`, `mapper`, other modules' public API |
| `entity` | JPA entities: the module's domain model | nothing else |
| `repository` | Spring Data repositories and custom repository fragments | `entity` |
| `integration` | Clients and adapters for external systems (S3, MoMo, email, …) | nothing else |
| `mapper` | MapStruct mappers | `entity`, `web.*` DTOs |
| `config` | Spring `@Configuration` classes | any package of its own module |

- Each package may depend only on the packages in its row, plus `shared`. *(auto: ArchUnit layered architecture)*
- JPA entities are the domain model of their module and never leave it. *(auto: ArchUnit rules 8, 10)*

## Cross-module communication

- **Synchronous call** to another module's `*Api` interface when the caller needs an answer now (price validation, stock reservation at checkout, verified-purchase check). *(auto: Modulith, only public API is reachable)*
- **Domain event** for side effects after a state change (order placed → notify, payment succeeded → confirm orders, order delivered → allow review, anything → recommendation):
  - Publish with `ApplicationEventPublisher`. Handle with `@ApplicationModuleListener` (after commit, async, own transaction). *(review)*
  - Events are durable through the Spring Modulith Event Publication Registry on Postgres. Completed publications are deleted ([ADR-0026](../adr/0026-email-secrets-travel-in-events.md)). *(config)*
  - Event payloads are immutable records in the publisher's public API, named in the past tense with the `Event` suffix (`OrderPlacedEvent`), carrying IDs and essential values, never entities. *(auto: ArchUnit rule 10; naming: review)*
  - Every listener MUST be idempotent: delivery is at-least-once. *(review)*
- No external message broker. *(review)*

## Layering rules

Each rule is an ArchUnit test unless marked otherwise. Layers are identified by the class-name suffixes in [Naming](#naming).

1. Controllers MUST NOT access repositories directly.
2. Controllers MUST NOT depend on JPA entities.
3. Services MUST NOT depend on controllers.
4. Repositories MUST NOT depend on services or controllers.
5. Entities MUST NOT depend on services, controllers, or repositories.
6. Mappers MUST NOT access repositories or services.
7. DTOs MUST NOT depend on JPA entities.
8. JPA entities MUST remain internal to their owning module.
9. Repositories MUST remain internal to their owning module.
10. Public module APIs MUST NOT expose JPA entities or repositories.
11. Cross-module JPA entity relationships are prohibited. Reference another module's data by UUID only.
12. `shared` MUST NOT depend on business modules.
13. Controllers MUST NOT declare `@Transactional`.
14. Transaction management MUST remain outside the web layer.
15. Field injection is prohibited. Use constructor injection.
16. Services MUST NOT return `ResponseEntity`.
17. Only designated repository components under `internal.repository` MAY directly use low-level database APIs for data access: `EntityManager`, `JdbcClient`, `JdbcTemplate`, `DataSource`, `java.sql`.
18. Only designated integration components under `internal.integration` MAY directly use external SDKs and external-system clients, e.g. the AWS SDK, libvips (vips-ffm), or an HTTP client calling MoMo or the mail provider.
    - Configuration components (`internal.config`) MAY construct and configure these clients. They MUST NOT perform business operations.
    - Services reach databases and external systems only through the corresponding `repository` or `integration` abstractions.
    - Any exception to rules 17 and 18 MUST be explicitly approved by the user and documented in an ADR before it lands.
19. Business components MUST NOT access `SecurityContextHolder`. Use `CurrentUser`.
20. Production code MUST NOT depend on testing libraries.

## Naming

Class-name suffixes are MUST. *(auto: ArchUnit, which also uses them to identify layers)*

| Suffix | Role |
|---|---|
| `*Controller` | REST controller |
| `*Service` | Command use cases (application service) |
| `*QueryService` | Read use cases |
| `*Repository` | Spring Data repository |
| `*Api` | Module public interface |
| `*Event` | Domain event, past tense |
| `*Request` / `*Response` | API DTO records |
| `*Mapper` | MapStruct mapper |
| `*Exception` | Exception |

## Caching

- No cache by default. *(review)*
- A cache MAY be added only for a measured hot spot, using Caffeine via `@Cacheable`. Each cache MUST be documented with its TTL and invalidation rule. *(review)*
- No Redis. *(review)*
