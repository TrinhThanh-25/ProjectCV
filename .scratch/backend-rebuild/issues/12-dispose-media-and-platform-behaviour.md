# Decide the fate of media and cross-cutting platform behaviour

Type: grilling
Status: resolved
Blocked by:
Map: [Backend rebuild](../map.md)

## Question

For each feature in areas 15–17 (media, cross-cutting behaviour, seed data and crawler) of [the legacy inventory](../assets/legacy-inventory.md), and for the related rows of "Implied but not built", is it **retained**, **redesigned**, **removed** or **added** in the rebuild? Where a feature is redesigned or added, name the audience (buyer, seller, admin) and what changes, in one line. Leave the business rules to the feature spec.

Implied rows in scope: health checks and observability, terms and privacy pages. Where `security.md`, `concurrency.md` or `api.md` already require a behaviour (rate limiting, idempotency keys, list conventions), record it as settled rather than deciding it again. Where those behaviours live is [Place the capabilities the module table doesn't cover](05-place-unhomed-capabilities.md), not this ticket.

Record each disposition against an inventory row. Don't reopen any decision an ADR or `docs/standards/` already settles. If a disposition conflicts with an ADR, raise it with the user.

## Answer

Every row in areas 15–17, plus the implied rows in scope, has a disposition. Rows marked *(settled)* were already decided by `docs/standards/` or an ADR, and are recorded here, not decided here.

### 15. Media (images)

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Request an upload | Redesigned | Any signed-in user (the `MEDIA_MANAGE` permission is gone, ticket 07). Presigned PUT enforcing content type and size, max 5 MB, JPEG, PNG and WebP *(settled, `security.md`)*. Whether an upload records its purpose is left to the spec. |
| Complete an upload | Redesigned *(settled)* | Uploader only. The server checks magic bytes and dimensions, re-encodes to WebP, strips EXIF and makes thumbnails. A scheduled job removes unconfirmed uploads (closes MEDIA-02). |
| Download | Removed | Responses embed image URLs directly (closes MEDIA-05). How the URLs are made is open item 6, decided in the media feature (ticket 02). |
| Image references | Redesigned | Other modules accept only the caller's own confirmed images. Cross-schema references are plain UUIDs *(settled, `persistence.md`)*, so `ON DELETE RESTRICT` is replaced by never deleting a confirmed image. |
| `media_assets` table | Removed | Unused. |

### 16. Cross-cutting behaviour

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| Rate limiting | Redesigned *(settled)* | Bucket4j in memory (`security.md`). Each feature sets the values for its own endpoints, and the Caddy edge limits are set before production deploy (ticket 02). |
| Idempotency keys | Redesigned | Required on checkout and payment initiation *(settled, `concurrency.md`)*, plus review creation (ticket 11). Dropped from change variant, create address and change password. Records expire after 24 hours, and replay, 422 and 409 follow `concurrency.md` *(settled)*. |
| List conventions | Retained *(settled)* | `api.md`: size 20, max 100, allowlisted sorts, keyset for buyer feeds and offset for the back office. |
| Errors | Redesigned *(settled)* | Problem Details with a stable `code` (`api.md`). Where the catalog lives is ticket 13. |
| Ownership | Retained *(settled)* | Another user's resource returns 404, with a negative test for each rule (`security.md`). |
| *Implied:* health checks and observability | Added *(settled)* | Ops. Actuator health on the management port, ECS JSON logs to CloudWatch, `traceId` everywhere, and Prometheus metrics (`delivery.md`). |

### 17. Seed data and crawler

| Inventory row | Disposition | Audience and what changes |
|---|---|---|
| `data-collector/` crawler | Retained, moved | Ops. It moves out of the backend repository into its own folder or repository, before legacy is removed from `main` (noted on ticket 06). Its output format is the contract with the backend. |
| `tools/import_data.py` | Removed | Replaced by the performance dataset loader below. |
| *Demo data* | Redesigned *(settled, ADR-0015)* | The `demo` module generates **synthetic** data through the modules' APIs at the planning size in `delivery.md`. It is the default for CI and for anyone who clones the repo. |
| *Performance dataset* | Added | Ops. A second `demo` source loads the crawled dataset (78 GB locally) from a local path in configuration, writing through the modules' `*Api`, using bulk APIs where they exist, in batches it can resume. The dataset and its images are never committed, bundled into an image or released, because of copyright and terms-of-service risk. How fast it must be is left to the seeder milestone. |
| Seeded categories | Redesigned | The Category tree is reference data, shipped as a `catalog` Flyway migration that runs in every environment ([ADR-0018](../../../docs/adr/0018-reference-data-in-flyway-migrations.md)). This corrects ticket 08, where `demo` seeded it, because `demo` never runs in `prod`. |
| Seeded roles and permissions | Removed | Permissions were removed in ticket 07. |
| *Implied:* terms and privacy pages | Removed | Static Frontend content. Frontend work is out of scope. |

### Follow-on edits made

- [ADR-0018](../../../docs/adr/0018-reference-data-in-flyway-migrations.md): reference data ships as Flyway migrations. `docs/standards/persistence.md` gains the rule.
- [Decide the fate of shop, catalog and inventory features](08-dispose-shops-and-catalog.md): its categories row has a correction note.
- [Define the bootstrap requirements](06-define-bootstrap-requirements.md): a comment says to move the crawler out before removing legacy.

## Comments

Grilling log (2026-11-29). There were two rounds:
- **Round 1:** Q1–Q4, Q6 and Q7 followed the recommendations. Q6 found a conflict with ticket 08 (categories seeded by `demo`, which never runs in `prod`), resolved with ADR-0018. On Q5 the user agreed to synthetic demo data, but needs the real crawled dataset for performance tests because it is much larger.
- **Round 2:** Q5′ kept the dataset local-only, loaded through module APIs by a second `demo` source. Q8 moved the crawler out of the backend repository. Both followed the recommendations.

