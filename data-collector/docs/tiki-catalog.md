# Tiki catalog collector

Run from `data-collector` with installed Google Chrome:

```powershell
.\.venv\Scripts\python.exe crawler.py --config config/tiki.yaml crawl tiki --dry-run
.\.venv\Scripts\python.exe crawler.py --config config/tiki.yaml validate
.\.venv\Scripts\python.exe crawler.py --config config/tiki.yaml privacy-audit
.\.venv\Scripts\python.exe crawler.py --config config/tiki.yaml stats
```

Continue the public frontier until the current requested target of 50,000
stored products (counted across restarts, not 50,000 new products per run):

```powershell
.\.venv\Scripts\python.exe crawler.py --config config/tiki.yaml crawl tiki
```

Use Ctrl+C to stop; repeat the same command to resume. Close normal Chrome
windows using `.chrome-crawler-profile` before starting. Manual verification
waits up to one hour. No passwords, browser cookies or tokens are exported.

## Data

The dedicated config stores data in `dataset/tiki-public` to separate it from
the earlier mixed-platform smoke test. `real/tiki/raw` and
`real/tiki/normalized` contain products, variants, shops, categories and public reviews.
`images/products` and `images/variants` contain real gallery files, with
SHA-256 deduplication. A shared image can have only one binary file.

The parser reads the exact public PDP catalog branch
`props.initialState.productv2.productData.response` (optionally wrapped in
`data`) from the rendered page's `__NEXT_DATA__`. Its product ID must match
the page URL. JSON-LD and specific DOM selectors provide fallback fields.
There are no hidden API calls, guessed API pagination, CAPTCHA bypasses,
session exports or authenticated personal-page requests.

Products include published gallery images, prices, descriptions, brand,
specifications, aggregate rating/count, sold count, category and seller.
Variants use observed configuration IDs/options/prices/images; no variants
or stock levels are invented. Missing information remains null. Shops are
business seller IDs/names/links observed on PDPs; seller statistics unavailable
there are not invented. Categories come from published breadcrumbs, including
their observed parent sequence. Links on rendered public pages grow the
frontier, including categories, product recommendations and actual next links.
Every 20 visited pages the Tiki runner prioritizes a pending discovery page,
so the related-product queue cannot indefinitely starve category traversal.
Some button-only pagination or data not embedded in a page may remain unseen;
draining this frontier does not prove all Tiki products are exhausted.

## Privacy

Collection excludes own-account data, private user profiles, real reviewer
account IDs/avatars, unrelated user uploads, addresses, phone numbers, email,
cart/order/payment/chat data and all auth state. The current user instruction
also authorizes public review titles/text, ratings, publication timestamps,
display labels and media explicitly attached to reviews. Only `/ts/review/`
images attached to an allowlisted review are downloaded; aggregate customer
photo feeds and avatars are not harvested. Product descriptions
are converted to plain text; contact lines are dropped and description images
are excluded. Images must belong to the published product/variant gallery
and use a `/ts/product/` or `/media/catalog/product/` path on the allowed CDN. Shop avatars/banners are
excluded in this mode too.

Raw means an allowlisted observed catalog projection, never a full HTML or
application-state dump. Privacy validation runs before writing; the audit
checks both raw and normalized JSONL without echoing suspicious values.
These checks are structural/text checks, not face recognition or proof that
an image contains no people: legitimate catalog photos can include models.

Robots policy, page pacing, conservative image concurrency and storage limits
still apply. HTTP 403 pauses as access denied; HTTP 429 pauses as rate limited.
The browser login session is not copied to the image HTTP client. Temporary
failures preserve the frontier and do not enable synthetic generation.

## Review backfill and synthetic users

`collect_reviews` and `backfill_existing_reviews` in `config/tiki.yaml` are now
enabled. At startup, saved product records enqueue separate `review_jobs` in
`crawl_state.sqlite`, in original shard/offset order. Backfill revisits each
public product page for reviews only; it does not re-save product metadata,
download gallery images, or rebuild the product discovery frontier. After
backfill, ordinary product collection resumes and reviews reuse the already
loaded page. Review records are deduplicated by product/review ID and images
by the existing SHA-256 pool. Interruptions retain pending review checkpoints.

The exact review response branch is
`props.initialState.productv2.reviewData.response.data`; the corresponding
catalog ID and review product ID must match the current PDP. Request/account
branches, author profile data, purchase metadata and nested comments are ignored.
Only observed pagination links inside the review section are followed. No
API URL or page parameter is guessed. When the HTML supplies only the initial
page and no public next link, coverage is recorded as `PARTIAL` with
`PAGINATION_UI_UNAVAILABLE`, not `COMPLETE` or source exhaustion. Unknown/missing
review data is also distinguished from a published zero-review result.
After a public pagination/parser change, `--retry-partial-reviews` requeues
partial/unavailable review jobs without clearing or re-downloading catalog.

`synthetic/review_users/*.jsonl` contains fictional users, referenced by
`syntheticUserId` on reviews. These IDs belong to this dataset's own namespace;
they are not real Tiki account IDs or the earlier large performance fixture IDs.
Display labels come from public reviews; credentials/email/username are synthetic,
passwords are disabled, and no avatar/phone/address is populated. A display name
is a demo alias, not proof of a person's identity. Masked/missing labels are scoped
per review to avoid merging unrelated users. The old performance dataset is
retained; these real reviews do not silently overwrite synthetic order reviews.

Shops/categories/variants are observed as dependencies of products; their
suggested counts do not prevent stopping at 50,000 products. The final product's
review work is finished before declaring `PRODUCT_TARGET_REACHED`. Source limits,
manual verification and disk limits can still pause earlier with checkpoints.
