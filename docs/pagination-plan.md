# Pagination implementation plan

## Confirmed requirements

- Paginate products, shop products, product reviews, user orders, wishlist,
  followed shops, platform vouchers, shop vouchers and user platform vouchers.
- Keep paths, authentication, ownership and mutation responses unchanged.
- Replace list JSON with `{content, page, size, totalElements, totalPages, first, last}`.
- Zero-based pages; default size 20; allowed size 1–100.
- Allow one requested `sort=field,asc|desc`, with an ID tie-breaker.
- Permit only documented persisted fields. Computed price/rating/sales sorting
  and new search/filter requirements are outside this change.
- Empty and out-of-range pages return 200 with empty content and accurate totals.

## Tasks

1. Add shared query validation and stable response conversion.
2. Page database queries before loading collection associations or statistics.
3. Move existing voucher eligibility filters into paged queries without changing rules.
4. Update services, controllers, existing tests and API/E2E response expectations.
5. Add pagination/sort/filter boundary and database fetch-plan regression tests.
6. Run unit/slice and disposable PostgreSQL integration/API/E2E tests; repair failures.

## Verification boundaries

No crawler/local/production data is changed. No migration is required.
Concurrency tests remain deferred. Collection fetch pagination must fail in tests,
so an accidental in-memory page cannot pass unnoticed.

## Completion and verification

All six tasks are complete. No migration or dependency changes were needed.

- Full `mvn verify`: 1,021 unit/slice and 418 integration/API/E2E invocations passed,
  with zero failures, errors or skips.
- Final refinement: public ID sort aliases were aligned with response IDs for
  wishlist, followed shops and user vouchers. Added reverse-insertion HTTP tests
  and accepted size-boundary tests.
- Targeted final `verify`: 92 unit/slice and 32 integration/API invocations passed,
  with zero failures, errors or skips.
- `git diff --check` passed for changed source/test/documentation paths.

The full run and final run are recorded in ignored `target/pagination-verify.log`
and `target/pagination-final-verify.log`. Counts overlap and should not be added.
API examples, sort allowlists, eligibility and compatibility notes are in
`docs/pagination.md`.

The dev backend image was rebuilt and restarted with Flyway disabled. A read-only
smoke request against the existing crawler database returned HTTP 200 for
`/api/products?page=0&size=2&sort=id,desc`, with 2 DTOs, 19,843 total products and
9,922 pages. No crawler records were created or updated by that smoke check.

## Spring Data Web refactor

Plan:
1. Replace PaginationRequest with directly bound Pageable and endpoint PageableDefault.
2. Preserve strict HTTP 400 behavior with a shared MVC interceptor, because Spring Data
   normalizes invalid page/size and can interpret invalid directions as property names.
3. Keep public aliases and stable root-ID sorting in PaginationSupport.
4. Preserve one sort expression, all defaults, response DTOs and database queries.
5. Remove the obsolete request DTO/tests, extend shared MVC and helper tests, and run
   all controller slices plus pagination helper/converter tests.

No custom argument resolver, dependency, schema or business-flow change is needed.

Confirmed compatibility exception: the user approved rejecting whitespace in `sort`.
For example, `sort= productName , desc ` now returns HTTP 400; use
`sort=productName,desc`. No whitespace-normalizing resolver customization is retained.

Additional regression coverage rejects Spring-specific expressions that would otherwise
silently fall back to default sorting: dot-only fields and lone direction/ignorecase tokens.

Refactor verification completed: all controller slices, PaginationSupportTest,
PaginationInterceptorTest and PageConverterTest passed (357 invocations, zero failures,
errors or skips). Command: `mvn -B -Dtest=*ControllerTest,PaginationSupportTest,PaginationInterceptorTest,PageConverterTest test`.
Log: `target/pagination-refactor-complete.log` (ignored build artifact).
No database or integration tests were run for this HTTP-binding-only refactor.

## Simplification (supersedes the interceptor implementation above)

- Remove PaginationInterceptor, PaginationWebConfig and the interceptor unit test.
- Use one PaginationSupport helper, called explicitly by the existing nine controllers.
- Pass original query parameters only to retain strict 400 validation after Spring binding.
- Support repeated sort parameters; append root id ASC unless explicitly included.
- Keep product id DESC default: Product has no createdAt attribute.
- Preserve PageResponse and PageConverter locations/conventions. Product service maps
  its preloaded card DTOs with Page.map, retaining bounded image/statistics batch fetching.
- Keep SQL queries, visibility rules, HTTP paths and database schema unchanged.

Simplification verification: `mvn -B -Dit.test=ProductRepositoryIT,ProductServiceImplIT,ProductControllerIT,PaginationServiceIT verify`
passed 1,185 unit/slice and 23 disposable PostgreSQL integration/API invocations, with
zero failures, errors or skips. This includes the new multi-sort API and paged repository
regressions. No database migrations or developer database operations were performed.
The existing fail-on-collection-fetch-pagination setting remains enabled in tests.
Log: `target/pagination-simple-verify.log` (ignored).
