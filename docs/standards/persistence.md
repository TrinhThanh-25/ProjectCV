# Persistence standards

PostgreSQL schema, Flyway migrations, and JPA usage. Rationale: [ADR-0005](../adr/0005-schema-per-module-and-uuidv7.md) (UUIDv7; its schema-per-module part is replaced by [the one-schema ADR](../adr/draft-one-schema-and-one-flyway-history.md)), [ADR-0009](../adr/0009-no-audit-trail.md).

## Schemas and ownership

- There is one PostgreSQL schema, `public`, and one Flyway history. A module owns the tables in the map below, not a schema. *(config: `application.yml`; `OneSchemaIT`)*
- No `@Table`, `@CollectionTable` or SQL string names a schema. *(review)*
- A module writes only its own tables. It reads another module's table only through that module's public contract, or through a read-only join that has an owner (below). *(review; entities and repositories stay inside their module: `ArchitectureRulesTest` rules 8, 9, 11)*
- A foreign key to another module's table is allowed. A JPA association across modules is not: the column is a plain `uuid` or a typed ID in the entity. *(review)*
- A read-only join across modules names the owning module in the query's Javadoc, and never bypasses that module's rules (status, ownership). *(review)*
- A foreign key `ON DELETE CASCADE` across modules needs its own approval, listed in the map below. *(review)*

### Table ownership map

| Module | Tables |
|---|---|
| `identity` | `users`, `user_roles`, `sessions`, `refresh_tokens`, `google_accounts`, `email_verification_codes`, `email_change_codes`, `password_reset_tokens` |
| `user` | `addresses` |
| `shop` | `shops` |
| `cart` | `cart_items`, `carts`, `cart_shop_vouchers` |
| `engagement` | `wishlist_items`, `shop_follows` |
| `catalog` | `categories`, `products`, `product_images`, `product_options`, `product_option_values`, `variants`, `variant_option_values` |
| `inventory` | `stocks`, `reservations` |
| `order` | `checkouts`, `orders`, `order_items` |
| `promotion` | `vouchers`, `voucher_claims`, `voucher_redemptions` |
| `payment` | `payments`, `payment_lines` |
| `review` | `reviewable_items`, `reviews`, `review_images`, `product_rating_stats` |
| `media` | `images` |
| `notification` | `recipients` |
| `storefront` | `storefront_products`, `storefront_product_options`, `storefront_product_option_values`, `storefront_variants`, `storefront_shops`, `storefront_stocks`, `storefront_shop_follows` |
| `platform` | `event_publication`, `shedlock`, `idempotency_keys` |

Approved cross-module cascades: `addresses.user_id → users (id) ON DELETE CASCADE` (user decision, 2026-12-07). Users are suspended, not deleted ([ADR-0034](../adr/0034-user-business-status-is-suspended.md)), so the cascade only cleans up after a technical deletion.

## Migrations

- Flyway SQL migrations, one location per module: `db/migration/<module>/V<yyyy_MM_dd_HHmm>__<description>.sql`. *(review)*
- Flyway reads `db/migration` recursively into one `flyway_schema_history`, so version order is global across the module folders. Modulith's module-aware Flyway is off. A migration creates no schema and qualifies no object. *(config: `application.yml`)*
- A migration is never edited once it is merged into a shared branch: `main`, or an integration branch that other branches build on ([git.md](git.md#branching)). A change is a new migration. *(review; Flyway's checksum validation rejects an edited migration on any database that already applied it)*
- Before that merge, a migration on its own branch MAY be edited, and a local database that applied it is reset. *(review)*
- One-time exception, ending when the first shared environment exists: the migrations were edited in place to drop the schemas (identity-module refactor). A local database from before it is recreated with `docker compose down -v`. *(review)*
- Reference data (fixed, no business rules, no editing endpoint) ships as a migration in the owning module's folder and runs in every environment ([ADR-0018](../adr/0018-reference-data-in-flyway-migrations.md)). *(review)*
- Demo data never ships as a migration: it goes through the `demo` module. *(review)*
- Hibernate never generates schema: `spring.jpa.hibernate.ddl-auto=validate` in every environment. *(config: `application.yml`)*

## Tables and columns

- Names are `snake_case`, and table names are plural (`product_variants`, `users`) ([ADR-0035](../adr/0035-plural-table-names.md)). *(review)*
- A table whose name a library fixes keeps it (`event_publication`, `shedlock`). *(review)*
- The primary key is `id`. A reference column is `<entity>_id`. *(review)*
- Constraint names are `pk_`, `fk_`, `uk_`, `ix_` or `ck_`, then the table and columns. *(review)*
- Every foreign-key column has an index (`ix_…`), unless a primary key or unique constraint already covers it, because PostgreSQL doesn't index one by itself. *(review)*
- Primary keys are UUIDv7, generated in the application. *(review)*
- An aggregate root carries `created_at`, `updated_at`, `created_by`, `updated_by` (Spring Data JPA auditing) and `version bigint` (`@Version`). `created_by` and `updated_by` are not an audit trail ([ADR-0009](../adr/0009-no-audit-trail.md)). *(review)*
- A child row carries `created_at` and `updated_at`. *(review)*
- A **credential row** (`refresh_tokens`, `email_verification_codes`, `email_change_codes`, `password_reset_tokens`) carries `created_at` and `updated_at` only: it is replaced or deleted by one guarded statement, so it has no `version`, `created_by` or `updated_by` ([the ADR on credential rows](../adr/draft-credential-rows-are-not-aggregate-roots.md)). *(review)*
- `idempotency_keys` is a short-lived technical row like a credential row: it carries `created_at` only, with no `version`, `updated_by` or `created_by`, and no foreign key to `users` (Users are never deleted and a key expires within a day). *(config: `V2026_12_16_1700__create_idempotency_keys.sql`)*

### Types

| Data | Column type |
|---|---|
| Timestamps | `timestamptz`, stored in UTC |
| Length-limited string | `varchar(n)`, with the same `n` as the request DTO's `@Size(max)` |
| Unlimited text | `text` |
| Enums | `varchar` plus a `CHECK` constraint. No native PG enums. |
| `jsonb` | opaque payloads only (a raw provider payload) |

## Deletion

- Where the domain has a business status, use it instead of deleting (user `SUSPENDED`, [ADR-0034](../adr/0034-user-business-status-is-suspended.md); shop `INACTIVE`). *(review)*
- Purely technical rows are hard-deleted. *(review)*
- Orders, payments and reviews are never deleted. *(review)*
- No generic soft-delete column. *(review)*
- A unique constraint that must ignore archived rows uses a partial unique index. *(review)*
- No audit trail: no history tables, no audit log, no Envers. *(review)*

## Entities

- Lombok on entities is only `@Getter` and `@NoArgsConstructor(access = PROTECTED)`. *(review)*
- An entity is created through a static factory or an explicit constructor. *(review)*
- An entity whose fields JPA fills after the protected constructor carries `@SuppressWarnings("NullAway.Init")` with a comment saying so. *(review)*
- State changes through intention-revealing methods (`order.cancel(reason)`), never setters. *(review)*
- Every association is `LAZY`, including `@ManyToOne`. *(review)*
- `@OneToMany(mappedBy, cascade, orphanRemoval)` only from an aggregate root to its own children. *(review)*
- An association is bidirectional only when a use case navigates it from both sides. *(review)*
- `equals` and `hashCode` are based on the ID. *(review)*

## Repositories and queries

- One Spring Data repository per aggregate root, and one per credential row. Child entities are reached through their root. *(review)*
- Production code calls `findAll` only with a `Pageable`. *(review)*
- Writes load entities. Read-heavy list and search pages use projections or `JdbcClient`. *(review)*
- Fetch plans are explicit: `@EntityGraph`, `JOIN FETCH`, or projections. *(review)*
- Every heavy read endpoint has an N+1 guard test ([testing.md](testing.md#required-tests)). *(review)*
- A complex dynamic query goes in a custom repository fragment (Criteria API or `JdbcClient`), not in a long derived method name. *(review)*
- `spring.jpa.open-in-view=false`. *(config: `application.yml`)*
- `hibernate.jdbc.batch_size=50`, with ordered inserts and updates. *(config: `application.yml`)*
- **Money:** `numeric(19,2)` plus `currency char(3)`, VND only, with the `currency` column kept for future currencies. `Money` stays a pure value object in `shared`, persisted through one `@Embeddable` type, `MoneyColumns`, that converts to and from it; an entity names the columns with `@AttributeOverride`. *(review)*
- **Variant options:** normalised `product_options`, `product_option_values` and `variant_option_values` tables. *(review)*

## Planned

- **Expand/contract**, from the first production deploy: each migration stays compatible with the previous application version, so rolling back to the previous image is safe. Until then a migration MAY change a schema in one step.
- **Search:** PostgreSQL full-text search with `unaccent`, plus `pg_trgm` for fuzzy matching. No external search engine.
- **Business statuses** used instead of deletion: user `ACTIVE`/`SUSPENDED`, product `ACTIVE`/`HIDDEN`/`ARCHIVED`, shop `ACTIVE`/`INACTIVE` (`SUSPENDED` is planned with the admin Shop suspension), Follow `FOLLOWING`/`UNFOLLOWED` ([ADR](../adr/draft-follows-kept-as-a-status-for-ordered-snapshots.md)). Cart items, Wishlist items and expired reservations are hard-deleted.
