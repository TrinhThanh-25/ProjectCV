# Pagination, sorting and filtering — phased implementation plan

Date: 2026-11-24. Architecture decisions approved through the final recommendation batch. Implementation explicitly authorized on 2026-11-24; backend implementation complete; full-suite release verification blocked by existing failures. Approved policy and verification risks are in [the ADR](pagination-filtering-adr.md). Actual work-package status and evidence follow below; see the implementation report.

Scope amendment (2026-11-24): all searching is deferred, including product/wishlist/shop names, order numbers and purchased-product names. Search approvals are historical only. No unaccent or search-specific schema/index/test changes are included. Existing name/number sorting remains supported.

## P0 — [x] Completed: Verify approved contracts and feasibility

Dependencies: approved ADR decisions.

- Verify implementation constraints against the approved ADR; raise only concrete blocking contradictions. Expiry is exclusive consistently in listings, previews and checkout.
- Capture existing page/error/ownership contracts and representative query plans; inspect actual indexes and existing checkout calculation boundaries.
- Use approved uppercase tab values and explicit statistics DTO fields/defaults; review wishlist compatibility. Verify checkout currency and use VND if confirmed VND-only, without adding multi-currency support.
- Verify approved database voucher evaluation/projection before paging and count without monetary-rule drift; retain exact signed savings, including negatives.

Acceptance: no material unanswered contract question; feasible voucher query approach; any additional extension/dependency approved separately. Do not silently invent missing limits or behaviors.

## P1 — [x] Completed: Shared request and ordering infrastructure

Dependencies: P0.

- Add domain filter DTOs and raw-parameter allowlists, repeated-scalar rejection, multi-value deduplication and field errors.
- Extend existing pagination support with explicit computed-sort policies, mandatory secondary fields, conflict validation and ID tie-breakers.
- Implement date-to-Instant conversion using Asia/Ho_Chi_Minh; retain page defaults and ApiError.

Acceptance: controller/helper tests cover malformed and unknown parameters, range boundaries, duplicate inputs, sort conflicts, size 1/100 and out-of-range pages. Existing supported requests preserve behavior apart from explicitly approved strictness/contract changes.

## P2 — [x] Completed: Schema and reusable read calculations

Dependencies: P0; P1 where request integration is needed.

- Add forward migration for nullable firstPublishedAt and the persisted historical-unknown marker; verify empty-schema and upgrade paths without modifying applied migrations or inferring an ID cutoff.
- Cover first ACTIVE publication, preserved reactivation time and approved historical policy.
- Build scoped domain predicates, independently aggregated product metrics and bounded hydration.
- Prepare side-effect-free cart/voucher calculations shared with existing monetary rules; keep checkout writes/locks outside preview execution.

Acceptance: reliable historical timestamps only; source metrics agree with existing services; no row multiplication, in-memory collection pagination, double reservation subtraction or preview writes. Currency and rounding remain consistent with checkout.

## P3 — [x] Completed: Product and wishlist queries

Dependencies: P1–P2.

- Implement same-variant price/stock filtering, minimum-rating filtering and approved aggregate sorts before pagination.
- Preserve catalog ACTIVE product/shop visibility, shop path scope and wishlist owner scope.
- Add wishlist-specific purchasable/reason response under approved visibility boundaries.
- Keep category filtering excluded.

Acceptance: multi-page fixtures prove global sorting and counts; different variants cannot jointly satisfy one filter; COMPLETED quantity defines sales; unrated/null timestamps and mandatory ties follow ADR; minRating accepts integers 1–5 and compares unrounded averages; missing prices sort last and follow PRICE-01; unavailable wishlist entries expose no hidden details and include NO_VALID_PRICE where applicable. No category or search parameter is accepted in current scope.

## P4 — [x] Completed: Reviews and orders

Dependencies: P1–P2; may proceed independently of P3 after shared foundations.

- Implement review rating/variant/image/comment/date filters, variantId and separate product-wide statistics.
- Implement order date/shop/status/payment filters and approved mutually exclusive tab/status behavior.
- Implement separate filtered tab counts using the approved business predicates and latest payment by ID.
- Retain followed-shop listing and sorting unchanged; all name searching is deferred.

Acceptance: test image/comment true/false/omitted, whitespace-only comments, multiple ratings, existing foreign-product variant 400 versus nonexistent variant empty page, inclusive calendar days, approved statistics fields and zero-review defaults, product-wide versus matching counts, absent/multiple payment attempts and COD/MOMO distinctions. Tab counts ignore status/tab/page/sort and enforce ownership. Explicit ALL conflicts with status. New static routes do not collide with detail routes.

## P5 — [x] Completed: Vouchers

Dependencies: P1–P2 and successful feasibility verification in P0.

- Implement time-state and discount-type filters over existing eligibility rules.
- Implement saved-selected-cart applicability and exact net-payable savings before limit/offset and counts.
- Include optional cartEvaluation only for contextual queries; preserve ordinary response behavior.

Acceptance: database evaluation matches checkout for percentage/fixed/cap/minimum-spend/stacking/rounding cases and invalid retained selections; slot replacement; signed positive/zero/negative savings; auth and empty-cart errors; no saved-selection mutation, quota consumption or reservations; exclusive expiry across all eligibility paths. No page-local sorting or arbitrary candidate truncation. Report concrete inability to preserve exact database parity before changing approach.

## P6 — [ ] Partial / release blocked: Performance, compatibility and release review

Dependencies: P3–P5.

- Inspect representative EXPLAIN (ANALYZE, BUFFERS) plans on disposable representative data for page/count/ranking queries; do not run write workloads against user data.
- Review query counts and collection hydration. Add measured indexes through forward migrations; obtain approval before additional extensions.
- Run focused tests, existing relevant regression suites and the repository-required Maven verification gates. Record failures and distinguish new regressions from pre-existing blockers; historical test counts are not current evidence.
- Review request/response examples with frontend consumers. Retain URL state, page reset, clear filters and empty-state requirements in the integration checklist.

Acceptance: approved correctness/security/contract tests pass; no N+1 or collection-fetch paging regression in covered flows; representative plans reviewed; no unsupported latency claim. Record migration and deployment dependencies, rollback limitations, test evidence and remaining risks before release approval.

## Essential testing matrix

| Layer | Required evidence |
| --- | --- |
| Unit | Date conversion, ordering policies, range validation, deterministic discount calculations |
| Controller | Binding, unknown/repeated params, enum/ID/range errors, ApiError, authentication and page contract |
| PostgreSQL repositories/services | Same-variant EXISTS, independent aggregates, correct counts, null/tie ordering, latest payment, ownership/visibility |
| API flows | Reviews and statistics; filtered order list/counts; unavailable wishlist; saved-cart voucher evaluation parity and absence of side effects |
| Performance review | Representative plans/query counts and justified index changes; no fixed hardware-independent latency threshold |

Dedicated load suite, cache/search engine, stored aggregate summaries, cursor pagination and previously excluded features are outside this plan. Category and all three deferred search groups are tracked in TODOlist.md. Further deferrals require explicit agreement.

All architecture approval questions are settled by the final batch. Additional features remain outside scope; request clarification only when a concrete constraint or contradiction blocks an approved requirement (SCOPE-01). Explicit implementation authorization has been received.


## Implementation status (2026-11-24)

P0–P5 are implemented. P6 feature verification and measured payment-index review are complete; the primary full-suite build remains blocked by existing missing-method test compilation errors. Broader regression also exposes existing product-detail/variant failures. No full-suite or production release pass is claimed. Frontend URL/filter-state behavior remains an integration checklist for consumers, not a frontend implementation in this backend work package. See [verification and traceability](pagination-filtering-implementation-report.md).
