# Architecture re-survey fixes

Status: ready-for-agent
Agreed with the user on 2026-12-22 in a grilling session over the 2026-12-22 re-survey. Every finding's outcome and reason: [decisions.md](../architecture-review/decisions.md#re-survey-decided-2026-12-22) (rows R1–R10). Test seams confirmed with the user on 2026-12-22.
Blocked by: none.
Rules: [api.md](../../docs/standards/api.md), [architecture.md](../../docs/standards/architecture.md), [concurrency.md](../../docs/standards/concurrency.md), [testing.md](../../docs/standards/testing.md), [code-quality.md](../../docs/standards/code-quality.md), [the two-paths ADR](../../docs/adr/draft-two-idempotency-paths-split-by-slow-work.md), [ADR-0012](../../docs/adr/0012-layered-module-internals.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md), [ADR-0037](../../docs/adr/0037-module-edges-declared-in-code.md), [ADR-0039](../../docs/adr/0039-dto-mapping-by-record-factories.md). Terms: [CONTEXT.md](../../CONTEXT.md).

## Problem Statement

The re-survey after the first architecture review found these gaps:

- **Two Idempotency-Key parsers that disagree.** The key is parsed once by the `@Idempotent` filter and again by the service-level resolver.
  - On every `@Idempotent` endpoint (catalog, shop, address, profile, media, email change), a malformed key gets a 400 `VALIDATION_FAILED` with no `errors[]` entry for the header. api.md requires one.
  - A blank header is refused by the filter but treated as absent by the resolver.
  - No test sends a bad key to an `@Idempotent` endpoint. Open error-log entry: `20261222-0957-idempotent-filter-bad-key-answer-drifts-from-resolver`.
- **Product lifecycle rules have no home.** The rules for what may happen to a Product in each state are spread over four catalog classes, and the Product itself only sets its status.
  - The invariant "an `ACTIVE` Product always has at least one Variant and one Image" is guarded three different ways.
  - Catalog has no unit test, so every rule needs Postgres and HTTP to check.
  - A Variant's response is built in two places.
- **The Image storage path is written in two modules.** Every public Image URL works only while media's storage key and shared's URL agree on the same path. No test checks that they agree.
- **Catalog depends on platform for one error.** Catalog's only use of a platform error code is for an unknown or repeated Option value ID. That gives catalog a dependency on platform's exception types, and the answer is a `VALIDATION_FAILED` without the `errors[]` the standard promises.
- **An untested search case.** The admin User search escapes `%` and `_` its own way, and no test checks it.
- **Small copies and stale text:**
  - two test classes are named after email services that were merged
  - not-found exceptions are built by hand at 8 call sites
  - publishing a Product looks up the Seller's Shop twice
  - the `IntegrationTest` Javadoc claims a single Spring context when there are about eight

## Solution

Six tickets. Every route, request body, response body, email and security rule stays as it is, except where the problem says the current answer is wrong. There are three observable changes:

1. A malformed or blank `Idempotency-Key` on an `@Idempotent` endpoint gets the documented 400 `VALIDATION_FAILED`, with an `errors[]` entry for the header. A blank key on the four identity endpoints that take an optional key now gets that 400 as well, instead of running without a key.
2. An Option edit (`PUT /api/v1/seller/products/{id}/options/{optionId}`) with a value ID that is not one of this Option's, or is repeated, gets 422 `CATALOG_OPTION_VALUE_UNKNOWN` instead of 400 `VALIDATION_FAILED`. The user approved this new code on 2026-12-22.
3. Nothing else changes on the wire. The other changes are internal and are proven by the existing integration tests passing unchanged.

## User Stories

### Idempotency-Key validation (ticket 01)

1. [P1] As a client of a keyed catalog, shop, address, profile or media endpoint, I want a malformed `Idempotency-Key` to answer 400 `VALIDATION_FAILED` with an `errors[]` entry naming the header, so that I can see which input was wrong.
   - Independent test: `POST /api/v1/me/addresses` with `Idempotency-Key: not-a-uuid` answers 400, code `VALIDATION_FAILED`, with one `errors[]` entry whose field is `Idempotency-Key`.
2. [P1] As a client, I want a blank `Idempotency-Key` to be refused as malformed on every keyed endpoint, so that I never believe a request is protected when it ran unkeyed.
   - Independent test: `POST /api/v1/me/addresses` and `POST /api/v1/me/email-verification`, each with a blank `Idempotency-Key`, both answer the 400 of story 1, and no Address and no Verification code is created.
3. [P2] As a client, I want a missing key on an endpoint where the key is optional to keep running unkeyed, so that clients that send no key keep working.
   - Independent test: `POST /api/v1/me/addresses` with no `Idempotency-Key` answers 201, as today.
4. [P2] As a developer, I want the key parsed in one place, so that the two idempotency paths cannot drift again.
   - Independent test: the stories 1–3 tests and `IdempotencyIT` pass. Only one class reads the header.

### Product lifecycle (ticket 02)

5. [P1] As a Seller, I want publishing, hiding, archiving, replacing a Product, deleting a Variant and editing Options to accept and refuse exactly as before, so that the refactor changes no rule.
   - Independent test: `ProductPublishIT`, `ProductStatusIT`, `ProductOptionIT`, `ProductOptionEditIT`, `OptionsLockRaceIT` and the catalog race ITs pass unchanged.
6. [P1] As a developer, I want every Product state transition and its refusal checked by a plain unit test, so that a rule can be changed and checked without Postgres.
   - Independent test: `ProductTest` covers each transition from `HIDDEN`, `ACTIVE` and `ARCHIVED` (publishing an `ACTIVE` Product is a no-op), and each refusal (no Variant, no Image, Shop inactive, already archived, Variant delete after first publication, Option edit once a Variant exists), and passes without a Spring context.
7. [P2] As a developer, I want a Variant's response built in one place, so that a new Variant field is added once.
   - Independent test: `ProductVariantIT`, `VariantStockIT`, `VariantDeleteIT` and `VariantIdempotencyIT` pass unchanged.

### Image path (ticket 03)

8. [P1] As a Buyer, I want every Image URL to keep pointing at the stored Image, so that pictures keep loading.
   - Independent test: `ConfirmImageIT` passes unchanged, and `ImageUrlsTest` checks that `path(id, size)` is exactly the suffix `of(id)` puts on the base URL for `full`, `md` and `sm`.

### Option value error (ticket 04)

9. [P1] As a Seller, I want an Option edit with a value ID that is not one of this Option's to answer 422 `CATALOG_OPTION_VALUE_UNKNOWN`, so that the error names my mistake.
   - Independent test: the Option edit endpoint with a random value ID answers 422 `CATALOG_OPTION_VALUE_UNKNOWN`, and the Option is unchanged.
10. [P1] As a Seller, I want the same 422 for a value ID repeated in one edit, so that one code covers every bad value list.
    - Independent test: the Option edit endpoint with one valid value ID sent twice answers 422 `CATALOG_OPTION_VALUE_UNKNOWN`, and the Option is unchanged.
11. [P2] As a developer, I want catalog not to depend on platform's exception types, so that catalog's errors stay in catalog.
    - Independent test: `ModularityTest` passes with `platform::exception` removed from catalog's allowed dependencies.

### Admin User search (ticket 05)

12. [P2] As an Admin, I want `%` and `_` in the User search to match those characters literally, so that a search for `a_b` doesn't match `axb`.
    - Independent test: `GET /api/v1/admin/users?q=a_b` returns the User whose email contains `a_b` and not the one whose email contains `axb`. The same check is made for `%`.

### Cleanups (ticket 06)

13. [P3] As a developer, I want test classes named after the class they test, so that `AuthEmailService`'s tests are found by name.
    - Independent test: the two renamed classes pass, and no test class is named after a deleted production class.
14. [P3] As a developer, I want a not-found exception built from its error code alone, so that the description isn't copied at each call site.
    - Independent test: the catalog, shop and media not-found tests (for example `SellerProductListIT`, `AdminShopDetailIT`, `VariantDeleteIT`) pass unchanged.
15. [P3] As a Seller, I want publishing to look up my Shop once, so that the publish path does no repeated read.
    - Independent test: `ProductPublishIT` and `ProductPublishRaceIT` pass unchanged.
16. [P3] As a developer, I want the `IntegrationTest` Javadoc to state how many Spring contexts the suite builds and why, so that the next connection-exhaustion hunt starts from the truth.
    - Independent test: review. The Javadoc lists the configuration variants that build their own context.

## Non-Functional Requirements

1. **Security:** the 400 for a bad key echoes the header name, never the header value. *Test:* story 1's test asserts the response body does not contain `not-a-uuid`.
2. **Limits and timing:** none. Key TTL, rate limits and lock timeouts are unchanged.
3. **Performance:** the publish path does one Shop lookup, not two. *Test:* review (story 15). The key is parsed once per request.
4. **Concurrency:** the lock order and every race outcome stay as they are. Product guards run after `ProductLocks` takes the Product lock, never before. *Test:* the catalog race ITs (`ProductPublishRaceIT`, `PublishRaceIT`, `CatalogConcurrencyRaceIT`, `OptionsLockRaceIT`) pass unchanged.
5. **Retention:** none.
6. **Observability:** none changed. No new log line holds an `Idempotency-Key` value or an email address.

## Implementation Decisions

- **Key parsing (R1, R2).**
  - The platform body filter, which already reads `Idempotency-Key` and hashes the body, parses the key once. It stores on the request either the parsed key or a marker that the key is invalid.
  - The `@Idempotent` filter and the `IdempotentRequest` argument resolver both read that result and never parse the header themselves.
  - Both answer an invalid key with the same field violation, through the problem response writer. That writer gains a way to carry `errors[]`.
  - A blank or whitespace-only header counts as invalid. A missing header counts as absent.
  - api.md, Idempotency, first bullet, gains "A blank key counts as malformed." in this ticket's commit, with its *(auto)* tag naming the new tests.
  - Close the error-log entry with an `## Update` section and the fix commit.
- **Product lifecycle (R4).**
  - `Product` gains guarded transitions: publish (a no-op when already `ACTIVE`; otherwise needs at least one Variant, at least one Image and an active Shop), hide (from `ACTIVE` only), archive, replacing its Images (an `ACTIVE` Product may not end with none), a "may a Variant be deleted" check (not once it has been published), a "may Options be edited" check (not once a Variant exists) and a "not archived" check.
  - Each guard refuses with the domain exception and error code used today, so no answer changes.
  - Services keep locking (`ProductLocks`) and fetching the facts a guard takes, such as whether a Variant exists and whether the Shop is active.
  - ADR-0012 already allows an entity to throw a `DomainException` (see `User`).
  - A `VariantView` factory replaces the two builders (ADR-0039).
  - `CONTEXT.md` already records the invariant (added 2026-12-22).
- **Image path (R5).**
  - `shared`'s `ImageUrls` gains a static path function, `images/{id}/{size}.webp`, that its own URL builder uses.
  - Media's key builder calls it with its size key.
  - The size names stay strings in `shared`, because media's size type is internal to media.
- **Option value error (R6).**
  - Catalog gains the error code `CATALOG_OPTION_VALUE_UNKNOWN` with status 422.
  - The `platform::exception` entry leaves catalog's `allowedDependencies`, and the module table in architecture.md is updated in the same commit (ADR-0037).
  - The committed OpenAPI spec is regenerated.
  - ADR-0019: the code is the problem identity, so the code's description is its `title`.
- **Admin User search (R7).** Test only. No helper is extracted until a fourth admin list exists (decisions.md R7).
- **Cleanups (R9, R10).**
  - Rename the two notification ITs after `AuthEmailService`.
  - Add a one-argument not-found constructor and use it at the call sites that pass the code's description by hand.
  - Pass the Shop found while locking into the publish check, instead of looking it up again.
  - Correct the `IntegrationTest` Javadoc.
  - No context merge (decisions.md R9).

## Testing Decisions

- A good test drives the highest seam: an HTTP request through MockMvc against Postgres for behaviour, and a plain JUnit test only where the module is pure, such as `Product`'s guards and `ImageUrls`. Tests assert status, error code, `errors[]` and stored state, never which internal class ran.
- **New seam:** the `Product` entity, unit-tested by `ProductTest` without Spring. Every other test uses an existing seam.
- **Prior art:**
  - `IdempotencyIT.malformedKeyIs400` for the bad-key shape
  - `AddressIdempotencyIT` for a keyed endpoint
  - `ImageUrlsTest` for `shared` URL derivation
  - `ProductOptionEditIT` for the Option edit refusals
  - `AdminShopListIT` and `SellerProductListIT` for the wildcard-literal search test
  - `User`'s entity guards, for domain exceptions thrown from an entity
- Tests that must pass unchanged are named in each story. A test may be renamed (story 13) but not weakened or deleted.
- Contended writes:
  - Ticket 02 touches the publish, hide, archive, Variant delete and Option edit paths, with rows for the catalog race ITs in its table.
  - Ticket 04 touches the Option edit path (`OptionsLockRaceIT`).
  - Tickets 01, 03, 05 and 06: none.

## Out of Scope

- A shared list-query helper in `shared.paging`: rejected until a fourth admin list exists (decisions.md R7).
- Regrouping catalog tests by behaviour: kept until publish next changes (R8).
- Merging the Spring contexts of the configuration-variant ITs: kept unless Postgres connection exhaustion returns (R9).
- Deciding not-found in one layer: kept, because no standard picks one (R10).
- `InventoryService.setOnHand`'s error code for a missing Stock row: kept, because that case is unreachable (R10).
- Making the `Idempotency-Key` required where it is optional: rejected, because the optional key was decided 2026-12-18 (concurrency.md).
- The `identity/internal/service` sub-package re-layout and the shared constraint-violation helper: already kept by the first review (decisions.md Q5, Q10).

## Issues

Cut 2026-12-22, in this order (each P1 story is covered before any P2 story):

1. [01: One Idempotency-Key parser](issues/01-one-idempotency-key-parser.md): stories 1–4, NFR 1. Blocked by: none.
2. [02: Product owns its lifecycle guards](issues/02-product-lifecycle-guards.md): stories 5–7, NFR 4. Blocked by: none.
3. [03: One owner for the Image path](issues/03-one-image-path.md): story 8. Blocked by: none.
4. [04: Option edit answers CATALOG_OPTION_VALUE_UNKNOWN](issues/04-catalog-option-value-unknown.md): stories 9–11. Blocked by: none.
5. [05: Admin User search matches % and _ literally](issues/05-admin-user-search-wildcards.md): story 12. Blocked by: none.
6. [06: Small cleanups](issues/06-small-cleanups.md): stories 13–16, NFR 3. Blocked by: 02 (both change the publish path).

## Further Notes

- Uncommitted docs from the grilling session go in with this spec: the `CONTEXT.md` Product invariant, the api.md optional-key fix, the decisions table and the error-log entry.
- One branch and one green `./mvnw verify` per ticket.
