# Persistence standards

Covers PostgreSQL schema, Flyway migrations, and JPA usage. Rationale: [ADR-0005](../adr/0005-schema-per-module-and-uuidv7.md), [ADR-0009](../adr/0009-no-audit-trail.md).

## Schemas and ownership

- Each module owns one PostgreSQL schema. Its name is the module name unless that is a PostgreSQL reserved word. Each module's schema is listed in [architecture.md](architecture.md#modules) (`user` uses `identity`). *(review)*
- A module reads and writes only its own schema. *(review; entities and repositories stay inside their module: `ArchitectureRulesTest` rules 8, 9, 11)*
- Foreign keys are enforced within a schema. *(review)*
- References to another module's rows are plain `uuid` columns with an index and no foreign key. *(review)*

## Migrations

- Flyway SQL migrations, one location per module: `db/migration/<module>/V<yyyy_MM_dd_HHmm>__<description>.sql` (e.g. `V2026_11_29_1015__create_products.sql`). *(review)*
- Modulith runs a module's Flyway migrations on the default schema, with history table `flyway_schema_history_<module>`. A module's first migration creates its schema and qualifies every object. *(review)*
- A migration is never edited after it is merged into `main`. A change is a new migration. Before that merge, a migration on a feature branch may be edited, and a local database that applied it is reset. *(review; Flyway's checksum validation rejects an edited migration at startup on any database that already applied it)*
- Migrations follow expand/contract: each one stays compatible with the previous application version, so rolling back to the previous image is safe. *(review)*
- Reference data (fixed, no business rules, no editing endpoint, e.g. the Category tree) ships as a migration in the owning schema and runs in every environment. Demo data never does: it goes through the `demo` module. ([ADR-0018](../adr/0018-reference-data-in-flyway-migrations.md)) *(review)*
- Hibernate never generates schema: `spring.jpa.hibernate.ddl-auto=validate` in every environment. *(config: `application.yml`)*

## Tables and columns

- **Names:** `snake_case`, plural table names (`product_variants`, `identity.users`). The primary key is `id`. A reference column is `<entity>_id`. ([ADR-0035](../adr/0035-plural-table-names.md)) *(review)*
  - Exceptions: a table whose name a library fixes keeps it (`platform.event_publication`, `platform.shedlock`).
- **Constraint names:** `pk_`, `fk_`, `uk_`, `ix_`, `ck_` + table + columns. *(review)*
- **Primary keys:** UUIDv7, generated in the application (Hibernate 7 native support). *(review)*
- **Aggregate roots** carry `created_at timestamptz`, `updated_at timestamptz`, `created_by uuid`, `updated_by uuid` (Spring Data JPA auditing), and `version bigint` (`@Version`). `created_by` and `updated_by` record who last created or changed the row. They are not an audit trail ([ADR-0009](../adr/0009-no-audit-trail.md)). *(review)*
- **Child rows** carry `created_at` and `updated_at`. *(review)*

### Types

| Data | Column type |
|---|---|
| Money | `numeric(19,2)` plus `currency char(3)`, mapped to `shared` `Money` |
| Timestamps | `timestamptz`, stored in UTC |
| Enums | `varchar` plus a `CHECK` constraint. No native PG enums. |
| Variant options | normalised `options`, `option_values`, `variant_option_values` tables |
| `jsonb` | opaque payloads only (e.g. raw MoMo payload) |

- Currency is VND only. The `currency` column stays for future currencies. *(review)*
- `Money` stays a pure Java value object in `shared`, with no Jackson or JPA annotations. It is persisted through one separate `@Embeddable` persistence type (`amount` as `numeric(19,2)`, `currency` as `char(3)`) that converts to and from `Money`, so modules don't repeat the mapping. It is added with the first feature that needs it, not before. *(review)*
- **Search:** PostgreSQL full-text search with `unaccent`, plus `pg_trgm` for fuzzy matching. No external search engine. *(review)*

## Deletion

- Use a business status where the domain has one: product `ACTIVE`/`HIDDEN`/`ARCHIVED`, shop `SUSPENDED`, user `SUSPENDED` ([ADR-0034](../adr/0034-user-business-status-is-suspended.md)). *(review)*
- Purely technical rows (cart items, expired reservations) are hard-deleted. *(review)*
- Orders, payments, and reviews are never deleted. *(review)*
- No generic soft-delete column. *(review)*
- A unique constraint that must ignore archived rows uses a partial unique index. *(review)*
- No audit trail: no history tables, no audit log, no Envers. *(review)*

## Entities

- Lombok on entities: only `@Getter`, `@NoArgsConstructor(access = PROTECTED)`, `@RequiredArgsConstructor`. *(review)*
  - State changes through intention-revealing methods (`order.cancel(reason)`), never setters.
  - The general Lombok policy is in [code-quality.md](code-quality.md#lombok).
- Every association is `LAZY`, including `@ManyToOne`. *(review)*
- `@OneToMany(mappedBy, cascade, orphanRemoval)` only from an aggregate root to its own children. *(review)*
- Make an association bidirectional only when a use case needs to navigate it from both sides. *(review)*
- `equals`/`hashCode` based on ID. *(review)*

## Repositories and queries

- One Spring Data repository per aggregate root. Child entities are reached through their root. *(review)*
- Production code calls `findAll` only with a `Pageable`. *(review)*
- Writes load entities. Read-heavy list and search pages use interface/record projections or `JdbcClient`. *(review)*
- Fetch plans are explicit: `@EntityGraph`, `JOIN FETCH`, or projections. *(review)*
- Every heavy read endpoint has an N+1 guard test: [testing.md](testing.md#required-tests). *(review)*
- Complex dynamic queries go in a custom repository fragment (Criteria API or `JdbcClient`), not in long derived method names. *(review)*
- `spring.jpa.open-in-view=false`. *(config: `application.yml`)*
- `hibernate.jdbc.batch_size=50`, with ordered inserts and updates. *(config: `application.yml`)*
