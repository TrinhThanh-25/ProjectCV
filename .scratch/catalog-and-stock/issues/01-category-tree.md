# 01: Category tree

**What to build:** the `catalog` module is born with the platform's Category tree. Anyone, signed in or not, reads the whole tree in one call, so a Seller can pick a leaf Category and `storefront-browse` has a tree to filter by. Covers story 1 (P1).

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Catalog and stock](../spec.md) (Category tree, Schema, API contract)

- [ ] Create the module `catalog`. Its `package-info` allows `shared` only for now; later tickets add each edge with its first use (ADR-0037). In the same commit, architecture.md's `catalog` row becomes `built` with the edges it has so far.
- [ ] Migration in the `catalog` folder: `categories` (`id`, `parent_id` FK to itself, `name varchar(100)`, `position`, unique `(parent_id, name)` `NULLS NOT DISTINCT`), no auditing columns or `version` (reference data, ADR-0018). Add `categories` to persistence.md's table ownership map and `TableOwnershipTest`.
- [ ] The same migration inserts the tree with fixed UUIDv7 literals: about 8 roots and 30–50 leaves, at most 3 levels, Vietnamese names, adapted from `data-collector/docs/tiki-catalog.md` on `legacy/reference`. No Category image. A test-support constant names one root and one leaf for later tickets.
- [ ] `GET /api/v1/categories` returns `[{ id, name, children }]`, ordered by `position` at every level, built from one query. A leaf has `children: []`.
- [ ] The controller lives in `web.buyer` (architecture.md: public endpoints go there).
- [ ] `platform`'s catch-all `apiFilterChain` (its comment marks where public catalog reads go) gets a `permitAll` matcher for `GET /api/v1/categories` only. security.md's public-read line names it. `SecuredEndpointsIT`'s public list gains it, and its comment saying `AuthSecurityConfiguration` makes exactly these public is corrected.
- [ ] The committed OpenAPI spec is regenerated.

**Contended writes:** none (reference data, no write endpoint)

| Requirement | Test |
|---|---|
| Story 1 | `CategoryTreeIT.anonymousReadsWholeTree` (order, nesting, depth ≤ 3, every seeded Category once), `CategoryTreeIT.signedInReadsSameTree` |
| NFR: categories endpoint is public | `SecuredEndpointsIT` (public list) |
| NFR: constant queries on the tree | `CategoryTreeIT.treeRunsConstantQueries` (`QueryCounter`) |
| Architecture: new module and table | `ModularityTest`, `TableOwnershipTest` |
