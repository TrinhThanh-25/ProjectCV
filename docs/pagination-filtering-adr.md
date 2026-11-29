# Pagination, sorting and filtering — architecture decision record

Date: 2026-11-24. Status: architecture decisions approved, including the final recommendation batch. Remaining items are implementation verification risks, not unanswered architecture questions. Implementation explicitly authorized by the user on 2026-11-24 and now implemented in the backend; see pagination-filtering-implementation-report.md. All search and category filtering remain deferred; conflicting search examples in the implementation request do not expand scope.

## Scope amendment — all searching deferred

On 2026-11-24 the user deferred all searching features to TODOlist.md. This supersedes earlier search approvals: SEM-05, SEARCH-01, SEARCH-02 and search-related API-05 parameters are historical only, not current implementation approval. SEARCH-03 remains unselected and deferred. No unaccent, search-specific schema/index work or search tests belong to this implementation. Existing productName/orderNumber sort aliases remain unchanged.

## Baseline and scope

The backend is a domain-organized layered modular monolith. The POM declares Java 25, Spring Boot 4.1.1, Spring Data JPA, PostgreSQL, Flyway, validation and PostgreSQL Testcontainers. Controllers bind Pageable; services own transactions; repositories use derived queries, JPQL and entity graphs; converters map DTOs. Errors use ApiError, not ProblemDetail.

Preserve zero-based offset pagination, default size 20, size 1–100, repeated sort syntax, public sort allowlists, strict 400 validation, PageResponse metadata and empty out-of-range pages. Preserve authentication, ownership and parent not-found behavior. Requests do not promise a cross-request snapshot. Keep collection hydration separate from root pagination. Existing pagination.md describes implemented behavior, not these future additions.

Approved scope:

| List | Additions |
| --- | --- |
| Global/shop products | Price, minimum rating and stock filters; price, completed-sales, rating, publication and review-count sorting |
| Reviews | Ratings, variant, images, comment and date filters; rating/time ordering; variantId; separate whole-product statistics |
| Orders | Statuses, tabs, dates, shop and latest-payment status; separate filtered tab counts |
| Wishlist | Price, stock and rating filters; computed sorts; unavailable-entry presentation |
| Followed shops | Retain current sorts; no new search work |
| Platform/shop/user vouchers | Active/upcoming, discount type, cart applicability and net-savings sorting |

Category filtering is deferred for global/shop products and wishlist (FILTER-FUTURE-01). All basic search is deferred under SEARCH-FUTURE-03; relevance and autocomplete/typo correction/suggestions remain SEARCH-FUTURE-01/02. Other previously excluded features are not approved and must not be added to the backlog automatically. Client scope retains URL state, page reset, selected/clear filters and helpful empty states; no frontend implementation is authorized here.

## Decision log

All entries below were explicitly approved in the interview unless marked deferred or pending.

| ID | Decision |
| --- | --- |
| QRY-01 | Domain Specifications plus focused custom queries; retain simple derived/JPQL queries; justify native SQL; no Querydsl dependency |
| SEM-01 | Same variant satisfies price and stock conditions; price sorting uses minimum qualifying variant price in either direction; cards retain full price range |
| SEM-02 | inStock=true requires available quantity > 0; omitted/false adds no restriction; checkout revalidates |
| SEM-03 | Unrated last in either rating direction; positive minRating excludes unrated; response retains 0.0; rating ties use reviewCount DESC, id ASC |
| SEM-04 | firstPublishedAt; preserve on reactivation; unknown historical values null; newest firstPublishedAt DESC NULLS LAST, id DESC |
| SEM-05 | DEFERRED / historical approval only: literal phrase substring; case/accent insensitive including đ/Đ; trim ends, preserve internal spaces; blank means no filter; escape LIKE wildcards |
| SEM-06 | Inclusive calendar dates in Asia/Ho_Chi_Minh; convert to [first-day start, day-after-last start); either boundary optional; invalid/reversed ranges 400 |
| ORD-01 | Payment status from latest payment, matching details; no payment matches no explicit status |
| ORD-02 | Tab counts apply ownership and non-status filters; ignore selected tab/status, sort and pagination |
| ORD-03 | Business tabs defined below |
| WISH-01 | Retain unavailable saved entries, expose approved card information only; no hidden-detail access; existing deletion behavior retained |
| VOUCH-01 | Evaluate selected saved-cart items; candidate replaces its own slot; retain others under checkout stacking rules; no reservation/consumption |
| VOUCH-02 | Net final-payable reduction against empty candidate slot; checkout rounding; applicable-only savings ranking including zero savings; voucher ID ASC ties; no additional requested sorts |
| API-01 | Validated domain filter DTOs separate from Pageable; retain ApiError |
| API-02 | Reject unknown parameters, repeated scalar values, invalid enums/IDs/ranges and empty values; historical blank-keyword exception is deferred; deduplicate multi-values; valid nonexistent filter IDs yield no matches |
| API-03 | Extend sort aliases: price, soldCount, rating, reviewCount, firstPublishedAt, savings where applicable |
| ARCH-01 | Domain-owned query components; mandatory scope cannot be replaced by user filters; no generic query engine |
| DATA-01 | Calculate required aggregates from source tables before paging; aggregate relationships separately; summaries deferred |
| RESP-01 | Separate /api/products/{productId}/reviews/statistics; existing page envelope; add review variantId |
| RESP-02 | Separate /api/me/orders/tab-counts; accepts non-status filters only |
| API-04 | tab and explicit status mutually exclusive, otherwise 400; neither means all matching owned orders |
| SEARCH-01 | DEFERRED / historical approval only: separate orderNumber and productName searches, AND together; literal case-insensitive order-number substring and normalized purchase-name snapshot substring |
| CAT-01 | Closed without selecting semantics; category filters deferred |
| DOC-01 | Dedicated ADR and phased plan; update current API guide and reconcile TODO |
| REVIEW-01 | hasImages/hasComment true requires presence, false absence, omitted unrestricted; whitespace-only comment absent |
| VOUCH-03 | Time-based availability=active/upcoming; single now; active includes start, excludes expiry; missing start unrestricted; expiry aligned under VOUCH-04 |
| VOUCH-04 | Exclusive expiry everywhere: valid only while now < validUntil; align listings, previews and checkout in future implementation; null expiry remains unrestricted |
| SORT-01 | Mandatory secondary ordering precedes client secondary fields; deduplicate; reject conflicting mandatory directions |
| RESP-03 | Wishlist-specific DTO adds purchasable and unavailabilityReasons: OUT_OF_STOCK, PRODUCT_INACTIVE, SHOP_INACTIVE |
| RESP-04 | Optional cartEvaluation {applicable, savings, currency}; omitted on ordinary voucher listings |
| TEST-01 | Layered unit, binding/controller, PostgreSQL integration and representative API tests; plan/query-count review; dedicated load suite and latency targets deferred |
| SEARCH-02 | DEFERRED / historical approval only: PostgreSQL unaccent plus explicit đ/Đ handling; verify availability/behavior; migration needed; no fuzzy engine |
| PERF-01 | Measured targeted indexes; migrations justified by plans; additional extensions require approval |
| REVIEW-02 | Rating ties use createdAt DESC, id ASC for either rating direction |
| API-05 | Explicit filter names and scalar/multi-value rules below |
| REVIEW-03 | Existing variant belonging to another product: 400 with variantId field error; nonexistent variant: empty page; missing/inaccessible path product retains 404 |
| API-06 | Uppercase case-sensitive tabs: ALL, AWAITING_PAYMENT, AWAITING_SHIPMENT, IN_TRANSIT, AWAITING_RECEIPT_CONFIRMATION, COMPLETED; omitted means ALL; explicit ALL also conflicts with status |
| RATING-01 | minRating accepts integers 1–5; compare unrounded average; exclude unrated whenever supplied |
| PRICE-01 | Without price/stock filters retain missing-price products, sorting missing prices last in both directions; filters require a validly priced qualifying variant; NO_VALID_PRICE wishlist reason |
| PUB-01 | Historical inactive products preserve unknown first publication; new products receive a timestamp on first activation |
| VOUCH-05 | Invalid retained selections follow checkout handling in both calculations; propagate corresponding checkout errors; no saved-cart mutation |
| VOUCH-06 | Return exact signed savings, including negative values; eligibility remains separate from financial benefit |
| VOUCH-07 | Currency comes from checkout; return VND if backend is verified VND-only; do not introduce multi-currency support |
| VOUCH-08 | Database evaluation/projection before pagination and counts, with checkout parity tests; report a concrete blocker before changing approach |
| PUB-02 | Persist a migration-era publication-history-unknown marker; do not infer history from an ID cutoff |
| RESP-05 | Explicit review statistics DTO: reviewCount, averageRating, ratingCounts, reviewsWithImagesCount, variants with variantId/reviewCount; empty defaults below |
| SCOPE-01 | Keep additional features outside scope; ask only if a concrete constraint or contradiction blocks an approved requirement |

## API contracts

| List | Parameters |
| --- | --- |
| Products/wishlist | minPrice, maxPrice, minRating, inStock |
| Reviews | repeated rating, variantId, hasImages, hasComment, createdFrom, createdTo |
| Orders | repeated status, tab, placedFrom, placedTo, shopId, paymentStatus |
| Followed shops | No new filters |
| Vouchers | availability, discountType, applicableToCart |

Repeated values are OR within a group; groups combine with AND. An existing variant belonging to another product produces 400 with a variantId field error; a nonexistent variant produces an empty page. Missing/inaccessible path products retain 404. Ratings and minRating are integers 1–5; minRating compares the unrounded average and excludes unrated products. IDs are positive and prices nonnegative. discountType uses FIXED_AMOUNT/PERCENTAGE; paymentStatus PENDING/SUCCESS/FAILED. Enum spelling is exact; availability uses lowercase active/upcoming. Tab wire values are the uppercase API-06 values; omitted means ALL, and any explicit tab conflicts with status.

Computed sort aliases are allowlisted query expressions, never interpolated client SQL or assumed entity properties. Required rating secondary orders override the relative position of client secondary fields; conflicts return 400. Stable root IDs resolve remaining ties; preserve current public-ID/member-ID distinctions. Newest has its explicitly approved id DESC exception. Review date sorts retain current direction choices. Existing ordinary voucher sorts remain supported; savings accepts no additional requested sort fields. Missing prices sort last in both directions. Without price/stock filters retain missing-price products; price or stock filters require a qualifying variant with a non-null, nonnegative selling price. Products with valid prices but no matching variant are excluded, not treated as missing-price products.

Order tabs:

| Tab label | Predicate |
| --- | --- |
| All | All owned orders matching other filters |
| Awaiting payment | PENDING order, latest payment MOMO and PENDING or FAILED |
| Awaiting shipment | PENDING/CONFIRMED/PROCESSING excluding Awaiting payment |
| In transit | SHIPPED |
| Awaiting receipt confirmation | DELIVERED |
| Completed | COMPLETED |

Latest currently means highest payment ID: PaymentRepository.findFirstByOrderIdOrderByIdDesc. Do not substitute paidAt ordering. Missing payment falls through fulfillment status. Counts endpoint rejects page/size/sort/tab/status. Separate counts/statistics calls may see different committed data.

Review statistics fields: reviewCount, averageRating, ratingCounts (all star levels 1–5), reviewsWithImagesCount, variants (variantId, reviewCount). With no reviews return count 0, average 0.0, zero counts for all star levels and an empty variants list. Ignore review filters, enforce existing product visibility; page totalElements is matching count. Wishlist purchasable is an availability hint, not a guarantee for every variant/quantity. Add NO_VALID_PRICE when no variant has a valid price, alongside OUT_OF_STOCK, PRODUCT_INACTIVE and SHOP_INACTIVE where applicable. Keep ordinary catalog DTO contracts separate.

Cart queries require authentication (401 otherwise) and a nonempty selected cart (400 otherwise). applicableToCart=true enables evaluation; false/omitted leaves ordinary eligibility unless savings sorting is requested. Shop vouchers use the shop portion; platform vouchers use checkout-wide eligible amounts. Savings equals payable-with-empty-slot minus payable-with-candidate, recomputing both with other selections and checkout rounding. Return applicable candidates including zero and negative net savings; cartEvaluation.applicable is true. Return signed savings without clamping. Database evaluation/projection must precede page selection and matching count, verified against checkout with parity tests. Do not sort an already paged result in Java or arbitrarily truncate candidates. Invalid retained selections follow checkout handling; propagate the corresponding existing error if checkout rejects the context, without changing saved selections. Currency comes from checkout; return VND if verified VND-only, without introducing a currency model. A concrete inability to implement exact database parity must be reported before changing the approved approach.

## Responsibilities and proposed classes

The responsibility map below guided implementation under com.example.demo. Actual files are linked in the implementation report; internal query-row types and count maps use focused records/maps rather than introducing unnecessary wrappers.

| Location | Components and responsibility |
| --- | --- |
| common.pagination | PaginationSupport, SortPolicy: raw validation, aliases, mandatory ordering; retain PageConverter/PageResponse |
| common.validation | Small parameter/range validators; endpoint-specific allowed-parameter sets |
| catalog.dto.request / catalog.repository.query | ProductFilter, ProductSpecifications, ProductQueryRepository/Impl, ProductQueryRow |
| engagement.dto.request / engagement.repository.query | ReviewFilter, WishlistFilter; Review/WishlistSpecifications and focused queries; followed-shop search components deferred |
| engagement.dto.response | WishlistProductResponse, ReviewStatisticsResponse; extend ReviewResponse with variantId |
| order.dto.request / order.repository.query | OrderFilter, OrderCountFilter, OrderSpecifications, OrderQueryRepository/Impl |
| order.dto.response | OrderTabCountsResponse |
| promotion.dto.request / promotion.repository.query | VoucherFilter, voucher Specifications and candidate/evaluation queries |
| promotion.dto.response / promotion.service | CartEvaluationResponse; side-effect-free cart/voucher evaluation shared with checkout calculations |

Controllers bind/validate, services establish mandatory scope, repositories execute queries, converters construct responses. Query entry points require explicit ownership/visibility context. Specifications do not become a universal select/ranking engine. Aggregate query/count predicates share one definition where practical; count distinct root identities without join multiplication. Hydrate only chosen page IDs and preserve their ranking order. available stock uses Inventory.getAvailableQuantity (via ProductVariantUtils), with missing inventory treated as zero; do not subtract reservations twice.

## Dependencies, database and performance

Retain current managed libraries. Specifications need no new dependency. No search dependency or extension is in the current scope: unaccent is deferred. Do not introduce Querydsl, pg_trgm or external search automatically. firstPublishedAt uses Instant/TIMESTAMPTZ consistent with existing timestamp architecture. Add a forward migration for the timestamp and a persisted publication-history-unknown marker, never rewrite applied migrations or fabricate publication history. Mark migration-era rows with unknown history explicitly; reliable reconstructed dates remain usable. Newly created rows have known history and receive the timestamp on first ACTIVE publication (immediately if created ACTIVE). Historical ACTIVE and inactive unknown rows remain null on reactivation/activation unless trustworthy evidence establishes the first date. Do not use an ID cutoff to infer history.

Use parameterized queries and inspect representative EXPLAIN plans. Search normalization, extension verification and search indexing are deferred. Review FK paths, owner/date queries, variant/product relations, COMPLETED sales, review groups and latest-payment lookup. Add only justified indexes. Cache/summary tables and full search systems remain deferred. No fixed latency promise without a representative dataset/environment.

## Implementation verification risks and boundaries

1. **Expiry conflict resolved by VOUCH-04:** VoucherUtils.isActive/isNotExpired currently include exact validUntil. The approved future change excludes that instant consistently in listings, previews and checkout. Implementation must cover all eligibility paths and boundary tests; implemented in VoucherUtils and repository/list/evaluation eligibility paths.
2. All search matching details, parameters and normalization are deferred; do not ask for search implementation approval in the current interview.
3. Verify migration handling across existing rows, imports and newly created products, using the approved persisted marker and forward migrations. No production data modification is authorized by documentation approval.
4. Verify checkout currency and exact SQL evaluation parity, including invalid retained selections, quotas, minimum spends, caps, stacking and rounding. Negative savings are explicitly permitted; do not redefine applicability as positive benefit.
5. Use representative query plans to establish database feasibility and justified indexes. No fixed performance SLA is approved. Raise only a concrete blocker before deviating from the approved architecture.
6. Wishlist response shape is an implemented contract change; coordinate frontend consumers. Statistics fields and empty defaults are approved under RESP-05. Ordinary page envelopes remain unchanged.
7. No unanswered architecture approval remains after the final batch. Implementation uses the approved PostgreSQL evaluation approach, a publication lifecycle trigger for SQL imports, and a measured latest-payment index. Routine class/method naming and internal implementation details follow the approved structure and project conventions. New features stay outside scope under SCOPE-01.

## Validation and implementation boundary

See pagination-filtering-implementation-plan.md for phases and gates. The subsequent explicit implementation request authorizes application code, migrations and tests within this approved scope. Open material choices must return to the user before being finalized.
