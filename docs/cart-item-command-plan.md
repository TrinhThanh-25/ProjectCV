# Cart item quantity / variant command separation

2026-11-23 · Approved API contract, implemented after explicit P0–P7 authorization. See [API/client migration guide](idempotency.md) and [implementation report](idempotency-implementation-report.md). Parent: [Idempotency Architecture Decision Report](idempotency-plan.md).

## 1. Approved direction and boundaries

The user approved Option 2: separate quantity-only updates and variant changes into distinct API operations. Quantity updates do not require an Idempotency Key. Variant commands require one and inherit waiting, one PostgreSQL transaction, F1/success-only replay, immutable principal/operation/key scope, versioned fingerprints and exact committed HTTP snapshots. A6 is closed by this approval. The user subsequently selected `PUT /api/me/cart/items/{itemId}/quantity` for quantity updates instead of the original mixed route. The contracts below are implemented in source; no deployment has occurred.

Preserve current reset-to-one, target merge, selection/addedAt behavior, inventory validation, ownership and Cart lock. No broader cross-product restrictions, reservation behavior, automatic retry, cleanup, media or gateway support is added. A7 is approved: a fresh same-target command returns 200 without changing quantity, subject to existing eligibility/current-quantity stock validation.

## 2. HTTP method and path recommendations

| Operation | Recommended API | Key | Reason / alternatives |
| --- | --- | --- | --- |
| Set absolute quantity | `PUT /api/me/cart/items/{itemId}/quantity` | Not required; no generic engine registration | User-approved explicit quantity subresource; request contains only quantity and response remains 200 CartResponse. Replaces the prior recommendation to reuse the original mixed PUT route. Absolute assignment fits PUT; clients must migrate the URL as well as the body. |
| Change variant | `POST /api/me/cart/items/{itemId}/change-variant` | Mandatory | Explicit state-dependent command can reset quantity and merge/delete the source. POST fits the backend's existing confirm-receipt command style. Alternative `POST .../variant-changes` could imply a separately addressable command resource that does not exist; `PUT .../variant` suggests simple field replacement despite merge effects. Do not introduce a new persistent command resource solely for naming. |

PUT describes replacement of the targeted state; POST supports resource-specific processing. Method choice does not remove the need for command idempotency. [HTTP semantics, RFC 9110 sections 9.3.3–9.3.4](https://www.rfc-editor.org/rfc/rfc9110.html#section-9.3.3).

Both operations retain authenticated user, CART_MANAGE, CSRF and ownership requirements. Positive itemId, positive quantity/target ID use existing numeric DTO conventions; no new maximum quantity is invented. Existing statuses remain 400 validation, 404 missing/foreign item, 409 ordinary domain/persistence conflict and safe 500 infrastructure failure where applicable. Missing/invalid/duplicate mandatory command key is 400; committed fingerprint mismatch is 409. No IN_PROGRESS or custom timeout response.

## 3. Proposed request DTOs and schemas

### Quantity — `UpdateCartItemQuantityRequest`

```json
{ "quantity": 3 }
```

Required non-null positive Integer quantity. No productVariantId/targetProductVariantId field. Resolve variant from the owned item, validate the requested quantity against that variant's current availability using existing policy, then assign the absolute quantity under the Cart lock. No increment, reset, merge, stock reservation or fulfillment occurs. Existing isSelected/addedAt remain unchanged. Response remains `200 CartResponse` with no wrapper change. An Idempotency-Key accidentally supplied here does not enable replay or create an engine record; it does not turn subsequent requests into a command.

Recommend explicit per-operation rejection with 400 of variant-changing fields on the quantity DTO, rather than silently accepting/ignoring an old combined request. This prevents a legacy variant-selection click from appearing successful while only changing quantity. Do not alter global unknown-JSON-field policy for unrelated endpoints. The key distinction between operations must be enforced at binding/validation, not by querying whether the target currently differs.

### Variant — `ChangeCartItemVariantRequest`

```json
{ "targetProductVariantId": 42 }
```

Required non-null positive Long targetProductVariantId. No quantity field: the actual-change rule resets to 1 and is not client-selectable. Recommend 400 for a quantity field or old combined payload on this new command; no ignored fields that a client might believe were applied. No cartId/userId/selection override, expected-current-variant field, version precondition, or merge mode is introduced.

`POST /api/me/cart/items/17/change-variant` plus `Idempotency-Key: <client key>` uses proposed stable operationId `cart.item.change-variant.v1`. Canonical request includes source itemId=17 and targetProductVariantId=42, plus version/scope inputs. No requested quantity, current variant, cart contents, stock, price or resulting item ID belongs in its request fingerprint. This operationId is distinct from add-item and quantity updates. No protected legacy mixed-command adapter is added.

## 4. Result DTO and merge identity

Recommend `200 ChangeCartItemVariantResponse`, Content-Type application/json:

```text
ChangeCartItemVariantResponse
  sourceItemId: Long
  resultingItemId: Long
  merged: boolean
  cart: CartResponse
```

All four fields are required in a successful response. The nested cart uses existing DTO serialization, field names and money precision; no duplicate cart schema is introduced.

- sourceItemId identifies the original path item even if deleted by merge.
- resultingItemId identifies the surviving item. With no merge it equals sourceItemId; on merge it is the existing target item's ID.
- merged is true only when the source was removed into a different existing target item.
- cart is the existing full CartResponse snapshot after the command; it must contain the surviving item and source must be absent after merge. Its CartItemResponse already identifies productVariantId, quantity and selection; no duplicate nested item representation is needed.

Prefer 200 rather than 201 because the command changes/merges existing cart items and does not consistently create a new resource; 204 cannot carry the required resulting identity. No Location header is necessary for this command. No durable merge-history table is required: response metadata is persisted in the approved idempotency snapshot.

For source 17→new variant without target item, response is sourceItemId=17/resultingItemId=17/merged=false and item 17 has quantity 1. For source 17 merged into target item 29, response is 17/29/true and item 29 has quantity 1, irrespective of either previous quantity. The service's proposed internal return value must expose the surviving CartItem (or immutable result IDs); do not try to reload the deleted source to discover the result after committing.

## 5. Preserved business behavior matrix

| Case | Required behavior preserved from current source |
| --- | --- |
| Target differs; absent from this user's cart | Use existing eligible target getter (ACTIVE product/shop), validate availability for **one** before mutation; change source variant and reset quantity to 1. Preserve source item ID, selection and addedAt. |
| Target differs; already in this user's cart | Validate target/one-unit stock before mutation. Surviving target keeps its ID, selection and addedAt; set its quantity to **1**, not sum/max/requested quantity; delete source. Return target ID. |
| Missing/foreign source | Existing owned lookup fails 404, no mutation. No cross-user target lookup/merge. |
| Ineligible target / insufficient stock | Existing error behavior, all changes and claim roll back. Source/target quantity, identity and selection remain unchanged. |
| Same key and matching committed request | Return stored response, even if source was merged/deleted or surviving item later changed. Do not rerun lookup or target/stock validation for business execution. Retain current account/permission/cart ownership security. |
| Same key/different target or source after commit | 409 mismatch, no domain effects. Rollback of first contender instead leaves key free to execute incoming request with its own fingerprint. |
| Different key/source already deleted by an earlier merge | New independent command, normal source lookup 404; do not invent alias lookup or automatic forwarding to surviving target. |
| New command targeting source's current variant | Approved A7: validate current variant eligibility and stock for the existing quantity; return 200 without changing quantity, selection, addedAt or item ID. Persist the successful snapshot with sourceItemId=resultingItemId and merged=false. |

Current source has no same-product or same-shop restriction in variant update. Preserve this behavior for the split; tightening it is outside scope. Rebuild current cart groups/totals through existing converter, but do not add voucher cleanup/reselection or change discount eligibility policy. Existing FLOW-04 business discussions outside this split remain separate; this split does not introduce new selection/merge rules.

Quantity-only updates still validate the item's current variant under existing active/stock policy. Actual variant changes do not add a new requirement that the old source variant be ACTIVE if the existing flow allowed switching away from it. Cart editing does not reserve inventory; checkout remains the reservation boundary. Stock may change after validation, and checkout must revalidate under its existing inventory locks.

## 6. Transaction, locking and security

New command: security/DTO/key validation → single READ_COMMITTED executor transaction → atomic claim/wait → on claim win, Cart pessimistic lock → owned source lookup → eligible target/one-unit validation → reset or merge → build result IDs and cart → complete serialization/persist snapshot → flush/commit → return bytes. Child services join the same JPA manager/connection; no nested executor or REQUIRES_NEW. Preserve unique `(cart_id, product_variant_id)` and existing Cart serialization for add/delete/quantity/variant/selection/checkout interactions.

Quantity route uses ordinary existing transaction and Cart lock, with no idempotency claim. Different-key variant changes and quantity changes remain independent commands serialized by Cart lock; no business-version ordering/precondition is added. If quantity update arrives after a merge using the deleted source ID it receives 404 and client must refresh/remap; no source aliasing introduced.

Replay must precede source existence/current-state business validation. Permission checks must remain current before replay, including after waiting. For a merged/deleted source, current ownership is established by authenticated principal scope, current owned cart and stored command metadata, not by requiring a deleted source to exist. Use read-only security guards; do not call cart-creation/mutation helpers merely to authorize replay. Do not trust source/result IDs from request body. Explicitly deny cross-principal replay even with known key and target.

Only a committed 2xx snapshot is stored. Validation, domain, serialization and snapshot/flush failures roll back claim and protected PostgreSQL changes; no failure cache. Commit-unknown, response loss, infrastructure interruption and multi-instance behavior follow the existing [timelines](idempotency-timelines.md). No automatic retries, timeout, cleanup or external effect is added.

## 7. API compatibility and client migration

This is **not wire-compatible** with the old `PUT /api/me/cart/items/{itemId}` URL or its `{quantity, productVariantId}` combined DTO. Both quantity and variant clients must change endpoint paths; the original mixed route is not a planned alias or fallback. Existing POST add-item continues using its existing DTO/contract; do not globally remove fields from CartItemRequest and accidentally change add behavior. Introduce separate update/command DTOs.

Recommended rollout is a coordinated contract cutover, documented before implementation/release; no release date or support window is invented. Backend/OpenAPI/Postman/frontend need matching updates. Existing Postman collections contain combined-body PUT examples and must be migrated later; they were inspected but not changed. Current cart-page JS is a placeholder/empty in the inspected working copy, so do not claim a complete live frontend API integration has been verified. Inventory all real consumers before rollout.

Required client changes:

1. Quantity controls change URL from `PUT /api/me/cart/items/{itemId}` to `PUT /api/me/cart/items/{itemId}/quantity`, send only quantity, and expect unchanged CartResponse. No Idempotency Key is required; never fall back to the original mixed route.
2. Variant controls call POST change-variant with only targetProductVariantId and a fresh client-generated key for a **new** selection intention. Preserve the key and source/target payload while resolving the same logical request after uncertainty; never change key to bypass waiting/failure ambiguity.
3. Parse wrapper: use `cart` for display, replace selected source identity with resultingItemId, and discard source state when merged. Do not apply a follow-up quantity adjustment using a deleted source ID.
4. For a deliberate quantity change after successful variant change, use a separate quantity command against resultingItemId. Do not send reset quantity in variant payload. Sequential client UX ordering is required; no server workflow/automatic retry is introduced.
5. A replayed cart is the original snapshot, potentially stale after later edits. Use an explicit GET for current cart when needed; do not assume original resultingItemId still exists now. A different new variant intention uses a new key, not the previous selection's key.
6. Preserve cookies, CSRF and authority handling. Update mocks, SDKs, OpenAPI docs and Postman definitions only in the later authorized implementation phase.

Compatibility alternatives: an old-route adapter that accepts productVariantId would reintroduce a second mixed-operation entry point or an unkeyed bypass, so it is not part of this approved split. A versioned legacy API with explicit guarantees/support window is a separate optional product requirement and would need approval if requested. No silent request redirect, key generation, ignored variant field or dual-write is permitted. A mixed body sent to the new quantity endpoint is rejected with the proposed 400 validation contract. The original mixed URL is not retained by this plan; do not invent a compatibility alias, redirect, support window or new retirement-specific error contract.

## 8. Additional approval review

A6 (split operations) is approved and closed. Recommended method/path/DTO names above are API design proposals under the user's request to recommend a contract; no further business semantics are hidden in those names. Success shape satisfies the explicit resulting-item identity requirement and leaves CartResponse unchanged for quantity clients.

**A7 — approved: successful same-target no-op.** Under the Cart lock, if a fresh command targets the source item's current variant, retain current quantity, selection, addedAt and item ID. Apply the existing eligible-variant getter and validate availability for the **existing quantity**, not an artificial one-unit reset. If validation succeeds, return 200 with sourceItemId=resultingItemId, merged=false and the cart snapshot; persist this successful response through the same atomic idempotency transaction. Do not reset quantity, merge/delete items or reserve inventory.

If existing eligibility/stock validation fails, retain ordinary failure behavior and F1: roll back the claim and any protected PostgreSQL changes; persist no failure response. Thus no-op means no cart mutation, not an unconditional success or validation bypass. The rule also applies when another edit made the target current before this command obtained the Cart lock.

Same-key committed replay does not reevaluate A7, current stock or source existence: return the original authorized success snapshot. A different new key is an independent command and applies the approved same-target rule to current state. The rejected alternatives (409 solely because target is current, or reset-to-one without an actual change) are not part of the plan.

No additional mandatory decision was identified for existing merge selection, cross-product allowance or inventory reservation: preserve current behavior. The quantity method/path is explicitly user-approved. Variant path/DTO spelling and coordinated cutover remain documented recommendations; if the product requires parallel legacy compatibility or a support window, obtain that separate contract approval before adding it. No such support promise is assumed.

## 9. Planning verification additions

Plan deterministic cases for quantity isolation/no key, field rejection, new command missing/invalid key, reset/non-merge identity, merge target ID/selection/quantity=1, rollback after merge, same-key replay after source deletion, changed target/source mismatch, R1 rollback with different target waiter, current authorization after waiting, new-key missing source, and the approved A7 no-op with existing-quantity stock validation, including validation failure/F1 rollback. Race quantity/variant/add/delete/checkout under existing Cart lock; verify every successful resultingItemId belongs to the committed cart snapshot. Check cross-product target regrouping without new restrictions. Test client migrations/failure handling later; do not modify tests now.

The approved architecture now covers six protected operations, with recommended new variant route above; five previous routes remain unchanged. `PUT /api/me/cart/items/{itemId}/quantity` stays excluded from generic key protection. A7 is closed; the architecture is ready for implementation planning with no remaining mandatory business/API/architecture approvals identified. Implementation itself still requires explicit authorization.

## 10. Implementation work packages

The documentation-only [implementation plan](idempotency-implementation-plan.md) maps this approved split to P4 service/DTO/controller work, P6 rate-limit/client migration and deterministic verification gates. It does not authorize source, migration, test, dependency or client edits.
