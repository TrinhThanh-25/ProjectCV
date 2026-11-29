# Convention follow-up — 2026-10-24

## Approved changes

- Address creation: 201 Created, Location points to the created address, response DTO retained.
- Cart item deletion: 204 No Content. CartService.deleteCartItem now returns void and does not
  calculate a cart response that the endpoint would discard. Fetch the cart separately if needed.
- User updates: omitted or explicit-null fields preserve existing values, including avatar ID.
  Non-null blank/invalid username and email values are still rejected. RegisterRequest remains
  independently required; removing NotBlank from update fields does not relax registration.
- Address update: null isDefault preserves the previous flag. Creation behavior and other
  address policies are not changed here.
- OrderConverter: one constructor with injected nested converters; no fallback instances.

## Mapping and persistence boundaries

ProductConverter and ShopConverter accept statistics maps rather than executable callbacks.
Services prepare statistics using grouped repository reads through their owning domain services.
The grouped JPQL queries are deliberate aggregations, not replacements for clear derived lookups.

Product cards use one variant batch, one completed-sales batch, and one rating batch.
Shop summaries use one follower-count batch, one review statistics batch, and one active-product
count batch. Services deduplicate query IDs while converters preserve input order and duplicate
entries. Missing aggregates become zero values; product price defaults retain existing semantics.

New internal read operations:
- ProductVariantService.getProductVariantEntitiesForProducts
- OrderItemService.getSoldQuantitiesForProducts
- ReviewStatisticsService.getProductStatistics/getShopStatistics
- UserShopFollowStatisticsService.getShopFollowerCounts
- ProductStatisticsService.getProductCountsForShops

ReviewValidator now owns duplicate-review validation. PlatformVoucherValidator now owns the
checkout/orders presence check for discount calculation. Existing exception types/messages
and null-voucher short-circuit behavior are retained.

## Verification scope

New coverage includes grouped-query results/defaults, response order, constant statement counts
as product/shop list sizes grow, empty batch inputs, duplicate-review rejection, discount
checkout validation, omitted/null user updates, and persisted isDefault preservation.
Existing unit, repository, service, API, and E2E tests were updated for the approved contracts.
`mvn -B verify` completed successfully on 2026-10-24:
- 935 unit/slice invocations passed.
- 411 integration/API/E2E invocations passed.
- No failures, errors, or skipped tests in either group.
- SummaryStatisticsServiceIT verified aggregate results and unchanged statement counts for
  larger product/shop lists. This establishes those tested paths, not every application's query plan.
- target/app.jar was packaged successfully.

Execution log: target/convention-followup-verify.log (ignored local output).

No migrations, operational data, security bypasses, concurrency tests, commits, or deployments
are introduced by this follow-up. Database tests use disposable PostgreSQL Testcontainers.
