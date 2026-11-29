# Performance dataset workflow

Run both processes in separate terminals from `data-collector`:

```powershell
.\.venv\Scripts\python.exe crawler.py --config config/tiki.yaml crawl tiki
.\.venv\Scripts\python.exe crawler.py performance-run --follow-catalog
```

The first collects the public catalog and real gallery files. The second
generates private performance fixtures, validates them, then absorbs additional
real catalog records every five minutes while collection is running. If the
source pauses/stops with catalog targets still missing, the pipeline reports
`CATALOG_TARGETS_PENDING`; it does not claim completion or fabricate catalog.

Inspect progress or validate a stopped private writer:

```powershell
.\.venv\Scripts\python.exe crawler.py benchmark-stats
.\.venv\Scripts\python.exe crawler.py benchmark-validate
```

The stats command is read-only and can run while generation is in progress.
Validation takes an exclusive lock. `--quick` checks indexed references,
ownership and counts; default validation also streams money, timestamps and
private identity checks. The first validation is automatic in `performance-run`.
Shipping validation also checks that packed items belong to the shipment's
order and their quantities match the order-item quantities.
Ctrl+C stops safely; rerun the same command to continue committed batches.
If a catalog pause is resolved, restart the crawler and the pipeline. To absorb
new catalog records manually without following it:

```powershell
.\.venv\Scripts\python.exe crawler.py generate-private --refresh-catalog
```

## Targets and provenance

`config/performance.yaml` targets 100,000 users, 100,000 carts, 500,000 cart
items, 500,000 wishlist entries, 500,000 shop follows, 1,000,000 orders,
4,000,000 order items and 500,000 reviews. It also generates checkouts, roles,
user-role links, fictional addresses, inventories, fictional shop owners,
multiple payment attempts, 1,000,000 shipments, 4,000,000 shipment items and
shipping timeline events. Reviews belong only to completed order items and
their buyer; an order item has at most one review.

Products (200,000), variants (600,000), shops (10,000), categories and gallery
images are REAL-source catalog data. Their targets may take much longer or
remain unreachable from configured accessible sources. `privateComplete`
does **not** mean `fullDatasetComplete`. Both values and each shortage are
reported explicitly. Catalog synthesis is still disabled while real data is
viable. This generator deliberately does not create public vouchers, social
accounts, media uploads, removed return/refund entities or live payment data.
These are outside the stated performance cardinality targets.

The privacy policy excludes all real users/profiles, addresses, phone numbers,
email and individual review text/photos. Synthetic users have clearly fictional
names, `@example.invalid` email, no avatar, and a disabled password sentinel.
Addresses contain `DEMO`/`Synthetic`, phone snapshots are non-dialable dummy
values. Review comments carry `[SYNTHETIC DEMO]`, with no review images.
No account credentials or payment-service requests are used.

Those are the private generator's rules and the original large benchmark
targets. The current live Tiki collection target has separately changed to
50,000 products, with public reviews/photos and independently namespaced
synthetic review users enabled by the user. See `tiki-catalog.md`. The old large
benchmark is retained, not truncated or rewritten to match the smaller request.

Private activity and product selection use skewed popularity distributions,
not a uniform order allocation per user. Order-item quantities have an exact
long-tail quota while reaching four million items. Order states match current
Java enums. Checkout orders have distinct shops and a shared buyer. Order-item
variants belong to that order's shop and are unique within an order. Monetary
snapshots use `Decimal`; checkouts sum order totals, and payments use the order
amount. Failed payment attempts can precede the latest success/pending attempt.
Inventory deliberately includes zero stock, and carts retain those items.

Transactions use the catalog available when their generation starts. Later
catalog refreshes preserve those historical references; they do not rewrite
millions of transactions to spread activity over newly collected products.
For a benchmark whose transactions span the final catalog, generate a new
output directory after real collection has reached the required coverage.

## Files, IDs and importing later

`dataset/tiki-public` is the live catalog and image pool.
`dataset/performance` contains `catalog/<kind>/*.jsonl`,
`synthetic/<kind>/*.jsonl`, `indexes/benchmark.sqlite`, a catalog source snapshot,
and metadata/validation/progress files. The real image binaries are reused by
reference to the catalog's `imageRoot`; they are not copied or generated.

Catalog files retain the observed normalized source payload and add a numeric
`benchmarkId` wrapper. A SQLite mapping relates `(source, kind, sourceId)` to
these IDs. New real catalog records append identities without renumbering older
rows, so transaction FKs stay stable as the real catalog grows. Incomplete
in-flight variant/parent bundles are excluded until the next refresh.
The real source payload is never given fabricated statuses, stock, owner IDs
or missing source attributes. Synthetic inventories and owner assignments are
separate, explicitly labeled fixture records.

This is a filesystem dataset, not an automatic application database import.
A later importer must translate numeric FK fields (`checkoutId`, `shopId`,
`productVariantId`, etc.) to the existing JPA/SQL tables, attach referenced image
files, and explicitly choose import defaults for catalog fields unavailable in
the source. Never present those import defaults as REAL-source observations.
No Spring Boot, Flyway or application PostgreSQL files are changed here.

Rows are streamed to sharded JSONL in bounded batches, fsynced before the
SQLite ledger/checkpoint commit. Restart truncates uncommitted tails. Catalog
lookups use indexed ranks and a bounded cache, not a list of all catalog rows
in RAM. Tests cover target quotas, scope/FKs, amounts, retries, interruption,
deterministic resume and stable IDs across catalog refresh. Storage budgets
stop cleanly and preserve checkpoints; a budget pause does not mean sources
are exhausted. Keep the same semantic config on resume; use a new output
directory for different counts/seed/reference time.
