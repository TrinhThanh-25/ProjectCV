# 0075 — The address edit body published an `isDefault` field the spec forbids

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / addresses
- **Related issue / spec:** `.scratch/addresses/spec.md` ("The edit body has no `isDefault`.")
- **Related commits:**
  - Introduced by: `c5dd206` feat(user): choose the default address
  - Fixed by: `7003373` fix(user): bring the addresses feature in line with its review
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
The Spec review found that `PUT /api/v1/me/addresses/{id}` reused `AddressRequest`, which gained `isDefault` for create. The server ignored it on edit, but the OpenAPI spec published it as part of the edit body.

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
openapi.yaml:374  (AddressRequest, with isDefault, as the PUT /{id} request body)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

`AddressRequest.java:9` Javadoc: "it is ignored when editing".

## Root cause
One request record served two operations with different fields (a Refused Bequest shape).

## Risks it brings
A client could send `isDefault: false` on edit and believe it had unset the default. Nothing happens, which looks like a bug to the client.

## How we solved it
Split the record into `AddressCreateRequest` (with `isDefault`) and `AddressEditRequest` (without). The shared trimming lives in `AddressFields`. The regenerated spec shows two schemas.

## Code before
```java
// file: AddressRequest.java
public record AddressRequest(
        @NotBlank @Size(max = 100) String recipientName, ..., @Nullable Boolean isDefault) {
```

## Code after
```java
// file: AddressEditRequest.java
public record AddressEditRequest(
        @NotBlank @Size(max = 100) String recipientName,
        @NotNull @Pattern(regexp = "^0[0-9]{9}$") String phone,
        @NotNull @Size(min = 12, max = 255) String line) {
```

## Prevention / lessons
One request record per operation when the operations accept different fields.

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
