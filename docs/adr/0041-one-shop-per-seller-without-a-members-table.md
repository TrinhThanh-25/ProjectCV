# ADR-0041: One Shop per Seller without a members table

- Status: Accepted
- Date: 2026-12-14
- Amends: security.md "Shop membership" (was a `shop_members` table with `OWNER` as the only role)

## Context
security.md planned `shop_members(shop_id, user_id, shop_role)` with `OWNER` as the only role. Nothing needs a second member or a second role: a Seller owns at most one Shop (CONTEXT.md: Seller, Shop), and every seller endpoint resolves the Shop from the caller.

## Decision
- `shops.owner_id` is unique and is the only link between a User and a Shop. There is no `shop_members` table.
- Staff or several owners, if ever wanted, are a new feature with their own ADR and migration.

## Rejected alternatives
- **Keep `shop_members` now:** a table, a join on every seller read and a second write on create, for a role that never varies.

## Consequences
- "One Shop per Seller" is enforced by the unique constraint `uk_shops_owner_id`, so concurrent creates give one winner.
- Changing to several members later needs a data migration from `owner_id`.
