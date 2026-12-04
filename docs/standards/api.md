# REST API standards

## URL space

- Each audience has its own path prefix. MUST. *(review; the prefixes' access rules: `SecurityFilterChainIT`)*
  - `/api/v1/...` for public and buyer endpoints. The buyer's own resources go under `/api/v1/me/...`.
  - `/api/v1/seller/...` for sellers.
  - `/api/v1/admin/...` for admins.
- Versioning goes in the URI (`/api/v1`). No header versioning. *(review)*
- Resources are plural kebab-case nouns (`/product-variants`). *(review)*
- Nesting is limited to one level, for owned sub-resources (`/products/{id}/variants`). *(review)*
- State transitions are `POST` sub-resources named after the action (`POST /orders/{id}/cancel`). *(review)*
- Public product and shop pages are addressed by slug (`/products/{slug}`). Everything else is addressed by UUID. *(review)*
- Each audience gets its own controllers and its own DTOs. An admin-only field never appears in a buyer DTO. *(review)*

## Payloads

- Request and response DTOs are Java records, separate per audience, and never JPA entities. *(auto: `ArchitectureRulesTest` rules 2, 7)*
- Responses carry the resource or list directly, without an envelope. HTTP status codes carry the outcome. *(review)*
- JSON field names are camelCase. *(review)*
- Timestamps are ISO-8601 UTC `Instant` (`2026-11-29T10:15:30Z`). *(review)*
- Money is `{ "amount": "125000", "currency": "VND" }`, with `amount` as a decimal string. `platform` owns the Jackson serializer and deserializer, and tests pin this shape. `shared` `Money` carries no Jackson annotations. *(auto: `MoneyJacksonModuleTest`)*
- Enums are `UPPER_SNAKE` strings. *(review)*
- Null fields are serialised as `null`, never omitted. *(config: `spring.jackson.default-property-inclusion: always`)*

## Errors

- Every error response is RFC 9457 Problem Details (`application/problem+json`, Spring `ProblemDetail`). *(auto: `ProblemDetailsAdviceTest`, `SecurityFilterChainIT`)*
  - Standard fields: `type`, `title`, `status`, `detail`, `instance`.
  - `type` is always `about:blank`, and `title` is the HTTP status phrase. `detail` is the English message. See [ADR-0019](../adr/0019-error-code-is-the-problem-identity.md). *(auto: `ProblemDetailsAdviceTest`)*
  - `code` is a stable, machine-readable error code (e.g. `INVENTORY_INSUFFICIENT_STOCK`) and the only problem identity. Every error response carries one, including framework and `platform` errors. *(auto: `ProblemDetailsAdviceTest`, `SecurityFilterChainIT`)*
  - `errors[]` lists field validation failures.
  - `traceId` is the current trace ID.
- Messages are in English. Clients localise by `code`. *(review)*

### Error code catalog

- **Source:** each module declares its codes in its own enum, which implements the `ErrorCode` interface in `shared`. Each code carries its HTTP status and a one-line English description. The advice takes the status from the code, and `detail` defaults to the description. *(review)*
- **Published form:** the catalog is the enum of the `code` property on the Problem Details schema in the committed OpenAPI spec (see [OpenAPI contract](#openapi-contract)). There is no other catalog file and no per-endpoint code list. *(auto: `OpenApiDriftIT`)*
- **Naming:** domain codes are `<MODULE>_<REASON>` in `UPPER_SNAKE`, prefixed with the owning module's name (`ORDER_NOT_FOUND`). Cross-cutting codes have no prefix and are declared only in `platform`. *(auto: `ErrorCodeConventionTest`)*
- **Stability:** adding a code is free. A code is never renamed or reused for a different meaning, and it is deleted only when nothing can throw it any more. *(review)*
- **Missing resources:** a domain resource that doesn't exist, or that belongs to someone else, returns its module's 404 code (`ORDER_NOT_FOUND`), the same code in both cases. `NOT_FOUND` means no route matched. *(review: each endpoint has the test, e.g. `AddressDetailIT`)*
- **Cross-cutting codes** (`platform`):

  | Code | Status | When |
  |---|---|---|
  | `VALIDATION_FAILED` | 400 | Bean Validation failed. `errors[]` lists the fields. |
  | `MALFORMED_REQUEST` | 400 | Unreadable JSON, a type mismatch, or a missing parameter. |
  | `AUTHENTICATION_REQUIRED` | 401 | No valid access token. |
  | `ACCESS_DENIED` | 403 | Authenticated, but the role isn't allowed. |
  | `NOT_FOUND` | 404 | No route matched. |
  | `METHOD_NOT_ALLOWED` | 405 | The route doesn't support the method. |
  | `NOT_ACCEPTABLE` | 406 | The `Accept` header allows no format the endpoint can produce. See [ADR-0024](../adr/0024-add-payload-too-large-and-not-acceptable-codes.md). |
  | `PAYLOAD_TOO_LARGE` | 413 | The request body is over the size limit ([security.md](security.md#abuse-protection)). See [ADR-0024](../adr/0024-add-payload-too-large-and-not-acceptable-codes.md). |
  | `UNSUPPORTED_MEDIA_TYPE` | 415 | The request content type isn't accepted. |
  | `RATE_LIMITED` | 429 | A rate limit was hit. |
  | `CONCURRENT_MODIFICATION` | 409 | Optimistic-lock conflict, see [concurrency.md](concurrency.md). |
  | `IDEMPOTENCY_KEY_REUSED` | 422 | Same idempotency key, different body, see [concurrency.md](concurrency.md#idempotent-requests). |
  | `IDEMPOTENCY_REQUEST_IN_PROGRESS` | 409 | Same idempotency key, still in progress. |
  | `INTERNAL_ERROR` | 500 | Any unexpected failure. |
- One global `@RestControllerAdvice` maps exceptions to Problem Details. *(review)*
- Status codes owned by other standards:
  - 404 for resources owned by someone else: see [security.md](security.md#authorization).
  - 409 and 422 for concurrency and idempotency: see [concurrency.md](concurrency.md).

## Validation

- Request DTOs are validated with Jakarta Bean Validation at the controller boundary. *(review)*
- Business-rule validation lives in services and throws domain exceptions. *(review)*
- Domain exceptions are unchecked: see [transactions.md](transactions.md#rollback).

## Pagination

- **Offset** pagination for seller and admin back-office lists. *(review)*
  - Query: `?page=0&size=20`.
  - Response: `content` plus `page { number, size, totalElements, totalPages }`.
- **Keyset** pagination for buyer-facing feeds (catalog browsing, a shop's products, reviews). *(review)*
  - Query: `?cursor=...&size=20`.
  - Response: `content` plus `nextCursor`.
- `size` defaults to 20, with a maximum of 100. A page parameter out of range returns 400 `VALIDATION_FAILED` or `MALFORMED_REQUEST` with Problem Details. *(auto: `PagingArgumentResolverTest`, `AdminUserListIT`)*
- Sorting is allowed only on whitelisted fields. *(review)*

## OpenAPI contract

- The spec is generated by springdoc-openapi and committed to the repo as one YAML file covering every audience: `docs/api/openapi.yaml`. See [ADR-0020](../adr/0020-committed-openapi-spec-and-drift-test.md). *(auto: `OpenApiDriftIT`)*
- An API change MUST include the regenerated spec in the same change. *(auto: `OpenApiDriftIT`)*
- **Drift test:** `OpenApiDriftIT` fetches `/v3/api-docs.yaml` in a test profile and compares it with the committed file as parsed YAML.
- **Regenerating:** `./mvnw -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify` rewrites the committed file.
- **Deterministic output:** keys are sorted (`springdoc.writer-with-order-by-keys=true`), the `servers` entry is fixed, and `info.version` is the URI API version (`v1`), not the release version. *(config: `springdoc` in `application.yml`)*
- **Runtime exposure:** `/v3/api-docs` and Swagger UI are on in `local` and test profiles, and off in `prod`. See [security.md](security.md#transport-and-exposure). *(auto: `ApiDocsDisabledInProdIT`)*
