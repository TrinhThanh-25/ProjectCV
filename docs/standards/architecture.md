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

A **planned** module is not built yet. Its row, including schema and edges, is provisional design intent, not a rule ([ADR-0036](../adr/0036-documentation-governance.md)). The commit that creates the module confirms or changes it.

| Module | Status | Schema | Owns | MUST depend only on |
|---|---|---|---|---|
| `shared` | built | none | Money, ID types, base exceptions, paging types, `Clock`, `CurrentUser` interface, `ImageUrls` and the image response record (public Image URLs built from the ID and `media.public-base-url`, [ADR-0030](../adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md)). No business logic. | nothing |
| `platform` | built | `platform` | Request pipeline and app-wide infrastructure: main `SecurityFilterChain`, `CurrentUser` implementation, rate limiting, the idempotency store (planned), global Problem Details advice, CORS, ShedLock and event publication tables | `shared` |
| `user` | built | `identity` | Accounts, credentials, roles, profile, addresses, email verification, password reset, authentication (login, refresh tokens and the Sessions list, Google-linked identities, lockout) and its `/api/v1/auth/**` filter chain, admin user management and account status | `shared`; `platform` for rate limits, access tokens and the API security chain ([ADR-0025](../adr/0025-user-depends-on-platform.md)). Planned: `media`, for the avatar ([ADR-0022](../adr/0022-edges-from-the-module-table-recheck.md)) |
| `media` | built | `media` | Image upload/storage (S3), image metadata | `shared`; `platform` for rate limits ([ADR-0033](../adr/0033-media-depends-on-platform-for-rate-limits.md)) |
| `notification` | built | `notification` | Transactional emails, and its own recipient directory projected from `user` and `shop` events | events only: from `user` (registration, verification and reset emails). Planned: from `shop`, `order`, `payment` |
| `shop` | planned | `shop` | Seller shops: profile, owner (the sole member), status including admin suspend and reinstate, logo/banner | `shared`, `media` |
| `catalog` | planned | `catalog` | Categories (including the public read-only category tree), products, product status and first publication time, variants, options, prices. Every product belongs to a shop. Product events carry the category's ancestor path. Seller stock edits go through it ([ADR-0016](../adr/0016-catalog-calls-inventory-for-seller-stock.md)). | `shared`, `media`, `shop`, `inventory` |
| `inventory` | planned | `inventory` | Stock per variant, reservations. Publishes an availability-changed event per Variant. Serves no endpoint ([ADR-0016](../adr/0016-catalog-calls-inventory-for-seller-stock.md)). | `shared` |
| `promotion` | planned | `promotion` | Vouchers, redemption rules, usage counts, the voucher wallet and claims, admin platform voucher management and seller shop voucher management (caller's Shop resolved through `shop`) | `shared`, `shop` |
| `cart` | planned | `cart` | Carts and cart items, grouped by shop | `catalog`, `inventory`, `promotion`, `shop` |
| `order` | planned | `orders` | Checkout orchestration, checkouts, per-shop orders, order lifecycle including seller handling and cancellation, shipping fee. Resolves the seller's shop through `shop` ([ADR-0017](../adr/0017-order-calls-shop-for-seller-orders.md)). Cancellation and completion call `PaymentApi` synchronously to refund or collect, because `payment` can't listen to `order`. | `cart`, `catalog`, `inventory`, `promotion`, `payment`, `user`, `shop`, `platform` |
| `payment` | planned | `payment` | Payment records, payment attempts and refunds, `PaymentProvider` port, COD and MoMo adapters. Publishes payment succeeded and refunded events. | `shared`, `platform` |
| `review` | planned | `review` | Reviews, ratings, review images, reviewer display snapshot (from `user` on write and edit), idempotent review creation, admin hiding of reviews | `catalog`, `media`, `order`, `user`, `platform` |
| `engagement` | planned | `engagement` | Wishlisted products (with the `purchasable` flag), followed shops | `catalog`, `shop`, `inventory` |
| `recommendation` | planned | `recommendation` | Recommendations, returned as product IDs (cards come from `storefront`) | events only, from `order`, `catalog`, `review`, `engagement` |
| `storefront` | planned | `storefront` | Buyer browse reads (product list, product detail, shop page, followed-shops feed, product cards by IDs) with their statistics, from event-fed projections. Decides shop visibility to buyers: active with at least one active product. | events only, from `catalog`, `shop`, `order`, `review`, `engagement`, `inventory` |
| `demo` | planned | none | Demo data seeding through other modules' public APIs, under the seeder profile only. | any business module's `*Api` |

- Every module MAY depend on `shared`. The module dependency graph MUST stay acyclic. *(auto: `ModularityTest`)*
- `shared` is declared `@ApplicationModule(type = OPEN)`. Modulith treats a module's sub-packages as internal unless they are exposed, and `shared` is a kernel whose every sub-package is meant for all modules. OPEN exposes them without listing named interfaces, and adds no dependency edge. *(config: `shared/package-info.java`)*
- A module's edges are the ones in its row. Adding a module or an edge changes the row in the same commit as the code, with a one-line reason for the edge. It needs an ADR only when it is a real design choice ([ADR-0037](../adr/0037-module-edges-declared-in-code.md)). *(review)*

## Module structure

- A module's **public API** lives in the module's root package: `*Api` interfaces, the request/response records those interfaces use, and event records. *(auto: `ModularityTest`, which rejects access to another module's `internal` package)*
- Everything else lives in the module's `internal` package, organised as layers.

| Package under `internal` | Contents | May depend on |
|---|---|---|
| `web.buyer`, `web.seller`, `web.admin` | Controllers and request/response DTO records, one package per audience the module serves | `service` |
| `service` | `*Service` and `*QueryService` (transaction boundary), and the views and value records they return | `entity`, `repository`, `integration`, other modules' public API |
| `entity` | JPA entities: the module's domain model | nothing else |
| `repository` | Spring Data repositories and custom repository fragments | `entity` |
| `integration` | Clients and adapters for external systems (S3, MoMo, email, …) | nothing else |
| `config` | Spring `@Configuration` classes | any package of its own module |

- Each package may depend only on the packages in its row, plus `shared`. *(auto: `ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure`)*
- `service` MAY have feature sub-packages (`service.session`, `service.google`). Use them when the package passes about 15 files. *(review)*
- Typed IDs used across modules (`UserId`, `AddressId`) live in `shared.id`. An ID helper used by one module stays in that module until a second module needs it. *(review)*
- JPA entities are the domain model of their module and never leave it. *(auto: `ArchitectureRulesTest` rules 8, 10)*

## Cross-module communication

- **Synchronous call** to another module's `*Api` interface when the caller needs an answer now (price validation, stock reservation at checkout, verified-purchase check). *(auto: `ModularityTest`, only the public API is reachable)*
- **Domain event** for side effects after a state change (order placed → notify, payment succeeded → confirm orders, order delivered → allow review, anything → recommendation):
  - Publish with `ApplicationEventPublisher`. Handle with `@ApplicationModuleListener` (after commit, async, own transaction). *(review)*
  - Events are durable through the Spring Modulith Event Publication Registry on Postgres. Completed publications are deleted ([ADR-0026](../adr/0026-email-secrets-travel-in-events.md)). *(config: `spring.modulith.events.completion-mode: delete`)*
  - Event payloads are immutable records in the publisher's root package, named in the past tense with the `Event` suffix (`OrderPlacedEvent`), carrying IDs and essential values, never entities. *(review; entities: `ArchitectureRulesTest` rule 10)*
  - Every listener MUST be idempotent: delivery is at-least-once. *(review)*
- No external message broker. *(review)*

## Layering rules

Rule N is checked by `ArchitectureRulesTest.ruleNN_…`, unless marked otherwise. Until Phase 4 the same test also checks the legacy `mapper` package as a layer and the `*Mapper` naming rules. Rules 1–5, 7, 13 and 16 find controllers, services and DTOs by their class-name suffix ([Naming](#naming)), so a class without the suffix is checked only by the package rule in [Module structure](#module-structure).

1. Controllers MUST NOT access repositories directly.
2. Controllers MUST NOT depend on JPA entities.
3. Services MUST NOT depend on controllers.
4. Repositories MUST NOT depend on services or controllers.
5. Entities MUST NOT depend on services, controllers, or repositories.
6. Mappers MUST NOT access repositories or services. Legacy: [ADR-0039](../adr/0039-dto-mapping-by-record-factories.md) removes the mapper layer, and this rule goes with it in Phase 4 ([Planned](#planned)). The number is not reused.
7. DTOs MUST NOT depend on JPA entities.
8. JPA entities MUST remain internal to their owning module.
9. Repositories MUST remain internal to their owning module.
10. Public module APIs MUST NOT expose JPA entities or repositories.
11. Cross-module JPA entity relationships are prohibited. Reference another module's data by UUID only.
12. `shared` MUST NOT depend on business modules.
13. Controllers MUST NOT declare `@Transactional`. Where `@Transactional` goes: [transactions.md](transactions.md#boundaries).
14. Transaction management MUST remain outside the web layer.
15. Field injection is prohibited. Use constructor injection.
16. Services MUST NOT return `ResponseEntity`.
17. Only classes under `internal.repository` MAY use low-level database APIs: `EntityManager`, `JdbcClient`, `JdbcTemplate`, `DataSource`, `java.sql`.
18. Only classes under `internal.integration` MAY use external SDKs and external-system clients, e.g. the AWS SDK, libvips (vips-ffm), or an HTTP client calling MoMo or the mail provider.
    - Configuration components (`internal.config`) MAY construct and configure these clients. They MUST NOT perform business operations. *(review)*
    - Services reach databases and external systems only through the corresponding `repository` or `integration` abstractions.
    - Any exception to rules 17 and 18 MUST be explicitly approved by the user and documented in an ADR before it lands. *(review)*
19. Only `platform` reads `SecurityContextHolder`. Every other module reads the caller through `CurrentUser`.
20. Production code MUST NOT depend on testing libraries.

## Naming

Class-name suffixes are MUST.

| Suffix | Role | Check |
|---|---|---|
| `*Controller` | REST controller | `ArchitectureRulesTest.controllersAreSuffixedController` |
| `*Service` | Command use cases (application service) | review |
| `*QueryService` | Read use cases | review |
| `*Repository` | Spring Data repository | `ArchitectureRulesTest.repositoriesAreSuffixedRepository` |
| `*Api` | Module public interface | review |
| `*Event` | Domain event, past tense | review |
| `*Request` / `*Response` | API DTO records | review |
| `*Exception` | Exception | review |

## Caching

- No cache by default. *(review)*
- A cache MAY be added only where a measurement shows the uncached read is too slow, using Caffeine via `@Cacheable`. Each cache MUST be documented with its TTL and invalidation rule. *(review)*
- No Redis. *(review)*

## Planned

Engineering-foundation Phase 4 adds these checks. Until then the rules above stay as tagged.

- Each built module declares its edges with `@ApplicationModule(allowedDependencies = …)` in `package-info.java`, and `ModularityTest` fails on an undeclared edge. The declarations become the source of truth and the module table mirrors them ([ADR-0037](../adr/0037-module-edges-declared-in-code.md)).
- `ArchitectureRulesTest` finds layers by package (`..internal.web..`, `..internal.service..`) instead of by suffix, where that is straightforward.
- New `ArchitectureRulesTest` rules:
  - `@Transactional` only in `..internal.service..` and in `platform`, never in `repository`, `integration` or `web`;
  - `@Configuration` only in `..internal.config..`;
  - a module's root package holds only `*Api`, `*Event`, `*ErrorCode`, `package-info` and the records they use;
  - `*Event` classes are records.
- `ArchitectureRulesTest` rule 6, the mapper naming rules, the `Mapper` layer, `AddressMapper` and the MapStruct dependency are removed ([ADR-0039](../adr/0039-dto-mapping-by-record-factories.md)).
