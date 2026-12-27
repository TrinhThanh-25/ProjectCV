# REST API standards

Rationale: [ADR-0019](../adr/0019-error-code-is-the-problem-identity.md), [ADR-0020](../adr/0020-committed-openapi-spec-and-drift-test.md).

## URL space

- Each audience has its own path prefix. *(review; the prefixes' access rules: `SecurityFilterChainIT`)*
  - `/api/v1/auth/...` for signed-out authentication flows (register, login, refresh, Password reset, Google sign-in).
  - `/api/v1/...` for public and buyer endpoints. The caller's own resources go under `/api/v1/me/...`.
  - `/api/v1/seller/...` for sellers.
  - `/api/v1/admin/...` for admins.
- Versioning goes in the URI (`/api/v1`). No header versioning. *(review)*
- A collection is a plural kebab-case noun (`/product-variants`). *(review)*
- A singleton the caller has exactly one of is singular (`/me/password`, `/me/profile`). *(review)*
- Nesting is one level deep, for owned sub-resources (`/products/{id}/variants`). *(review)*
- A state transition is a `POST` sub-resource named after the action (`POST /orders/{id}/cancel`). *(review)*
- Resources are addressed by UUID. *(review)*
- A public Product or Shop page is addressed by its Slug instead (`GET /api/v1/products/{slug}`, `GET /api/v1/shops/{slug}`), and a Slug that is unknown or not visible answers the same 404. *(auto: `ProductPageIT.unknownAndHiddenAnswerAlike`, `ShopPageIT.unknownAndHiddenAnswerAlike`)*
- Each audience gets its own controllers and its own DTOs. An admin-only field never appears in a buyer DTO. *(review)*

## Methods and status codes

- A create returns 201 with the created resource in the body, and no `Location` header. *(review)*
- An update returns 200 with the updated resource in the body. *(review)*
- A delete, or an action with no result, returns 204 with no body. *(review)*
- An action whose work finishes after the response, or whose answer must not reveal what the server did, returns 202 with no body (the Reset link request, [the ADR on 202 actions](../adr/draft-accepted-actions-return-202.md)). *(review)*
- `PUT` replaces the whole editable resource. `PATCH` is not used until a real partial-update need appears. *(review)*

## Payloads

- Request and response DTOs are Java records, separate per audience, and never JPA entities. *(auto: `ArchitectureRulesTest` rules 2, 7)*
- A response carries the resource or list directly, without an envelope. *(review)*
- JSON field names are camelCase. *(review)*
- Timestamps are ISO-8601 UTC `Instant` (`2026-11-29T10:15:30Z`). *(review)*
- Money is `{ "amount": "125000", "currency": "VND" }`, with `amount` as a decimal string. *(auto: `MoneyJacksonModuleTest`)*
- `platform` owns the Money Jackson serializer and deserializer. `shared` `Money` carries no Jackson annotations. *(review)*
- Enums are `UPPER_SNAKE` strings. *(review)*
- Null fields are serialised as `null`, never omitted. *(config: `spring.jackson.default-property-inclusion: always`)*
- Unknown properties in a request body are ignored (the Spring default). *(review)*

## Errors

- Every error response is RFC 9457 Problem Details (`application/problem+json`, Spring `ProblemDetail`). *(auto: `ProblemDetailsAdviceTest`, `SecurityFilterChainIT`)*
  - Standard fields: `type`, `title`, `status`, `detail`, `instance`.
  - `type` is always `about:blank`, `title` is the HTTP status phrase, and `detail` is the English message ([ADR-0019](../adr/0019-error-code-is-the-problem-identity.md)). *(auto: `ProblemDetailsAdviceTest`)*
  - `code` is a stable, machine-readable error code and the only problem identity. Every error response carries one, including framework and `platform` errors. *(auto: `ProblemDetailsAdviceTest`, `SecurityFilterChainIT`)*
  - `errors[]` lists field validation failures.
  - `traceId` is the current trace ID, when the request has one. It is present on every response once tracing is built ([delivery.md](delivery.md#planned)).
- Messages are in English. Clients localise by `code`. *(review)*
- One global `@RestControllerAdvice` maps exceptions to Problem Details. *(review)*

### Error code catalog

- Each module declares its codes in its own enum implementing `ErrorCode` from `shared`, each with its HTTP status and a one-line English description. *(review)*
- The advice takes the status from the code, and `detail` defaults to the description. *(review)*
- The published catalog is the enum of the `code` property on the Problem Details schema in the committed OpenAPI spec. There is no other catalog file and no per-endpoint code list. *(auto: `OpenApiDriftIT`)*
- A domain code is `<MODULE>_<REASON>` in `UPPER_SNAKE` (`ORDER_NOT_FOUND`). A cross-cutting code has no prefix and is declared only in `platform`. *(auto: `ErrorCodeConventionTest`)*
- Adding a code is free. A code is never reused for a different meaning, and is deleted only when nothing can throw it. It is renamed only with the developer's explicit approval, recorded in the feature spec (with its date) and in the body of the `!` commit that renames it, which lists each old and new code ([the code-rename ADR](../adr/draft-error-codes-may-be-renamed-with-approval.md)). *(review)*
- A domain resource that doesn't exist, or belongs to someone else, returns its module's 404 code, the same code in both cases. `NOT_FOUND` means no route matched. *(review: each endpoint has the test, e.g. `AddressDetailIT`)*

Cross-cutting codes (`platform`):

| Code | Status | When |
|---|---|---|
| `VALIDATION_FAILED` | 400 | Bean Validation failed. `errors[]` lists the fields. |
| `MALFORMED_REQUEST` | 400 | Unreadable JSON, a type mismatch, or a missing parameter. |
| `AUTHENTICATION_REQUIRED` | 401 | No valid access token. |
| `ACCESS_DENIED` | 403 | Authenticated, but the role isn't allowed. |
| `NOT_FOUND` | 404 | No route matched. |
| `METHOD_NOT_ALLOWED` | 405 | The route doesn't support the method. |
| `NOT_ACCEPTABLE` | 406 | The `Accept` header allows no format the endpoint can produce ([ADR-0024](../adr/0024-add-payload-too-large-and-not-acceptable-codes.md)). |
| `PAYLOAD_TOO_LARGE` | 413 | The request body is over the size limit ([security.md](security.md#abuse-protection)). |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | The request content type isn't accepted. |
| `RATE_LIMITED` | 429 | A rate limit was hit. |
| `CONCURRENT_MODIFICATION` | 409 | Optimistic-lock conflict ([concurrency.md](concurrency.md#optimistic-locking)). |
| `IDEMPOTENCY_KEY_PAYLOAD_MISMATCH` | 422 | Same idempotency key, different body ([concurrency.md](concurrency.md#idempotent-requests)). |
| `IDEMPOTENCY_REQUEST_IN_PROGRESS` | 409 | Same idempotency key, still in progress. |
| `INTERNAL_ERROR` | 500 | Any unexpected failure. |

## Validation

- Request DTOs are validated with Jakarta Bean Validation at the controller boundary. *(review)*
- Business-rule validation lives in services and throws domain exceptions. *(review)*
- Domain exceptions are unchecked: see [transactions.md](transactions.md#rollback).

## Idempotency

- An endpoint that [concurrency.md](concurrency.md#idempotent-requests) lists takes an `Idempotency-Key` header holding a UUID, and the OpenAPI spec shows it with format `uuid`. *(auto: `IdempotencyIT.openApiShowsRequiredUuidHeader`)*
- The key is required, except on the endpoints concurrency.md marks **optional**, where the spec shows `required: false` and a request without a key runs unkeyed. *(auto: `IdempotencyIT.missingKeyIs400`, `AddressIdempotencyIT.missingKeyRunsUnkeyed`)*
- A missing required key, a malformed key and a blank key each return 400 `VALIDATION_FAILED` with an `errors[]` entry for the header, on both idempotency paths. *(auto: `IdempotencyIT.malformedKeyIs400`, `IdempotencyIT.blankKeyIs400`, `AddressIdempotencyIT.malformedKeyIs400WithHeaderError`, `AddressIdempotencyIT.blankKeyIs400`, `VerificationResetIdempotencyIT.blankKeyResendIs400`)*
- A replay returns the original status and body. *(auto: `IdempotencyIT.retryReplaysStatusAndBody`)*
- A controller takes the key through `@Idempotent` or through the platform's `IdempotentRequest` parameter; concurrency.md says which ([the two-paths ADR](../adr/draft-two-idempotency-paths-split-by-slow-work.md)). *(review)*

## Pagination

- Back-office lists (seller and admin) use offset pagination: `?page=0&size=20`, answered with `content` plus `page { number, size, totalElements, totalPages }`. *(review)*
- `size` defaults to 20, with a maximum of 100. *(auto: `PagingArgumentResolverTest`, `AdminUserListIT`)*
- A page parameter out of range returns 400 `VALIDATION_FAILED` or `MALFORMED_REQUEST`. *(auto: `PagingArgumentResolverTest`, `AdminUserListIT`)*
- Sorting is allowed only on whitelisted fields. *(review)*
- Buyer-facing feeds use keyset pagination: `?cursor=...&size=20`, answered with `content` plus `nextCursor`, which is `null` on the last page. The cursor is opaque. A cursor that does not decode, or was made for another sort, returns 400 `VALIDATION_FAILED`. `size` has the same bounds as above. *(auto: `ProductListIT`, `ProductCursorTest`, `PagingArgumentResolverTest`)*

## OpenAPI contract

- springdoc-openapi generates the spec, committed as one YAML file covering every audience: `docs/api/openapi.yaml` ([ADR-0020](../adr/0020-committed-openapi-spec-and-drift-test.md)). *(auto: `OpenApiDriftIT`)*
- An API change includes the regenerated spec in the same change. *(auto: `OpenApiDriftIT`)*
- `OpenApiDriftIT` compares `/v3/api-docs.yaml` with the committed file as parsed YAML. `./mvnw -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify` rewrites the file.
- The output is deterministic: keys sorted, the `servers` entry fixed, and `info.version` is the URI API version (`v1`). *(config: `springdoc` in `application.yml`, and `OpenApiConfiguration`)*
- `/v3/api-docs` and Swagger UI are on in `local` and test profiles, and off in `prod` ([security.md](security.md#transport-and-exposure)). *(auto: `ApiDocsDisabledInProdIT`)*
