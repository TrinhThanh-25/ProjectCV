# ProductOption is a child of Product but has its own repository and a one-to-many

- **Date/time found:** 2026-12-15 08:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** catalog / catalog-and-stock tickets 03, 05
- **Found by:** code-review Standards axis on `feat/catalog-and-stock` (`5678cad...HEAD`)
- **Fixed by:** `0998257` fix(catalog): apply the catalog-and-stock review fixes

## What
spec.md:130 names Product and Variant as the aggregate roots, and `ProductOption` has no `@Version` or auditing columns, so it is a child of Product. Yet `ProductOptionRepository` exists, and `ProductOption.java:45` holds a unidirectional `@OneToMany(cascade = ALL, orphanRemoval = true)` to its values. persistence.md: "One Spring Data repository per aggregate root... Child entities are reached through their root" and "`@OneToMany(mappedBy, cascade, orphanRemoval)` only from an aggregate root to its own children."

## Root cause
Options were modelled as a separate unit for the write paths without deciding whether they are a root.

## Fix
The user chose to follow the standard. `ProductOption` is now an aggregate root: auditing columns and `@Version` (new migration), `AuditingEntityListener`, and its values as its own children, so `ProductOptionRepository` and the one-to-many are allowed. Writes still serialise on the Product row lock, so `version` raises no conflict. The spec's schema and concurrency rows name Option as a root. The Option and Variant ITs pass unchanged.

## Lesson
Decide root or child for each new entity in the spec, and let that decision drive repositories and associations.
