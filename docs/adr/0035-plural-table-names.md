# ADR-0035: Plural table names

- Status: Accepted
- Amended by: draft ADR "One schema and one Flyway history" (library-fixed table names are no longer schema-qualified)
- Date: 2026-12-04
- Supersedes: the "singular table names" rule in persistence.md#tables-and-columns

## Context
persistence.md asked for singular table names, with `users` and `orders` as exceptions because `user` and `order` are reserved words. In practice the schema mixed both forms: `identity.users`, `identity.addresses` and `media.images` were plural, and the other tables were singular. The addresses review flagged `identity.addresses` as a violation. The user chose to make plural the rule instead, so that the two reserved-word exceptions are no longer exceptions.

## Decision
- Table names are `snake_case` and plural: `product_variants`, `user_roles`, `sessions`.
- Constraint and index names use the plural table name: `pk_sessions_id`, `fk_refresh_tokens_session_id`.
- Tables whose name a library fixes keep it: `platform.event_publication` (Spring Modulith) and `platform.shedlock` (ShedLock).
- The existing singular tables were renamed by editing their CREATE migrations in place. None of them is merged or deployed yet, so persistence.md#migrations ("never edited after it is merged") allows it. A local database that already applied them needs a reset.

## Rejected alternatives
- **Keep singular and rename `addresses` and `images`:** the user preferred plural, which also removes the reserved-word exceptions.
- **A rename migration per table:** a rename is not expand/contract safe (the previous image reads the old name), and nothing is deployed that needs one.

## Consequences
- New tables are plural. Specs in flight (profile-and-avatar) use `identity.email_change_codes`.
- Uncommitted work on other branches that has SQL naming an old table (`identity.session`, `identity.user_role` and the others) must be updated when it merges.
