# 0074 — The committed OpenAPI spec showed 200 for address create and delete, and lagged the controller

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / addresses
- **Related issue / spec:** `.scratch/addresses/spec.md` (API contract)
- **Related commits:**
  - Introduced by: `9ff2c5e` feat(user): save and list addresses; `c5dd206` feat(user): choose the default address
  - Fixed by: `7003373` fix(user): bring the addresses feature in line with its review
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
Both reviews found that `docs/api/openapi.yaml` documented `POST /api/v1/me/addresses` and `DELETE /api/v1/me/addresses/{id}` as `"200"`, while the code returns 201 and 204. No error response was documented. c5dd206 changed the controller and the request without regenerating the spec, which api.md#openapi-contract requires in the same change.

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
openapi.yaml:320  "200":   (POST /api/v1/me/addresses)
openapi.yaml:339  "200":   (DELETE /api/v1/me/addresses/{id})
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

`git show --stat c5dd206` lists no `docs/api/openapi.yaml`. The `/default` path and `isDefault` reached the spec only with the unrelated commit 36cf272.

## Root cause
springdoc infers "200 OK" when a method returns `ResponseEntity` without `@ApiResponse`. The drift test compares the generated spec with the committed one, so an un-annotated status is never flagged. The regeneration step was skipped in c5dd206.

## Risks it brings
Clients and the frontend generated from the spec would expect the wrong statuses and would not know the documented error codes.

## How we solved it
Every address operation now has `@ApiResponse` entries for its success status and for the errors in the spec's contract table. Error entries carry `content = @Content`, so springdoc does not attach the success schema to them. The spec was regenerated with `OpenApiDriftIT -Dopenapi.update=true`.

## Code before
```java
// file: AddressController.java
@PostMapping
ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressRequest request) {
```

## Code after
```java
// file: AddressController.java
@ApiResponse(responseCode = "201", description = "The saved Address; Location names it")
@ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
@ApiResponse(responseCode = "422", description = "USER_ADDRESS_LIMIT_REACHED", content = @Content)
@PostMapping
ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressCreateRequest request) {
```

## Prevention / lessons
Annotate every non-200 success status. Run the regeneration command in the same commit as any controller or DTO change.

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
