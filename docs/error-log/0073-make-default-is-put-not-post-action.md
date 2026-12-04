# 0073 — Make-default was `PUT …/{id}/default`, not a `POST` action

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / addresses
- **Related issue / spec:** `.scratch/addresses/issues/04-choose-default-address.md`
- **Related commits:**
  - Introduced by: `c5dd206` feat(user): choose the default address
  - Fixed by: `7003373` fix(user): bring the addresses feature in line with its review
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
The Standards review found that the state transition used `PUT /api/v1/me/addresses/{id}/default`. api.md#url-space says state transitions are `POST` sub-resources named after the action. The spec itself had prescribed the PUT, so the spec broke the standard too.

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
AddressController.java:82  @PutMapping("/{id}/default")
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

The new AddressDefaultIT, run against the pre-fix commit f5f5244:

```text
[ERROR]   AddressDefaultIT.makesDefaultIdempotently:92
expected: 204
 but was: 404
[ERROR]   AddressDefaultIT.otherUsersAddressIsNotFound:155 JSON path "$.code" expected:<USER_ADDRESS_NOT_FOUND> but was:<NOT_FOUND>
```

## Root cause
The spec was written with a REST-ish `PUT` on a sub-resource and was not checked against api.md before the ticket went to `ready-for-agent`.

## Risks it brings
Low runtime risk. The API contract would be frozen against the standard once a client used it, which makes a later rename a breaking change.

## How we solved it
The user chose `POST /api/v1/me/addresses/{id}/make-default`. The controller, the spec, ticket 04 and the committed OpenAPI spec now use it. AddressDefaultIT calls the new path, and a new test checks it needs authentication.

## Code before
```java
// file: AddressController.java
@PutMapping("/{id}/default")
ResponseEntity<Void> makeDefault(@PathVariable UUID id) {
```

## Code after
```java
// file: AddressController.java
@PostMapping("/{id}/make-default")
ResponseEntity<Void> makeDefault(@PathVariable UUID id) {
```

## Prevention / lessons
Check every endpoint in a spec's API contract table against api.md#url-space before the spec is marked ready (the ticket-review skill covers ADR and standard compliance).

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
