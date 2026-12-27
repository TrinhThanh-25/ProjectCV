# 0076 — `platform` mapped the address one-default index violation to `CONCURRENT_MODIFICATION` by matching its name

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** user / addresses, platform / error handling
- **Related issue / spec:** `.scratch/addresses/issues/04-choose-default-address.md`
- **Related commits:**
  - Introduced by: `c5dd206` feat(user): choose the default address
  - Fixed by: `7003373` fix(user): bring the addresses feature in line with its review
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
Both reviews found that `ProblemDetailsAdvice` in `platform` caught `DataIntegrityViolationException` and matched the string `uk_addresses_user_id_default` in its message. That couples `platform` to a `user` schema detail (spec: "Only `user` changes"). It answers with `CONCURRENT_MODIFICATION`, which api.md reserves for optimistic-lock conflicts, while concurrency.md maps a unique violation to a domain error. It logged the whole exception at debug level, and Postgres's detail names the User's ID. No test covered the mapping.

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
ProblemDetailsAdvice.java:70  if (ex.getMessage() == null || !ex.getMessage().contains("uk_addresses_user_id_default")) {
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

A new test holds an open transaction that moves the default without the User-row lock, then calls make-default on a third Address. Against the pre-fix commit f5f5244 (with the old `PUT …/default` path):

```text
[ERROR]   AddressDefaultOldPutIT.indexViolationIsAConflict:197
expected: "USER_ADDRESS_DEFAULT_CONFLICT"
 but was: "CONCURRENT_MODIFICATION"
```

## Root cause
The violation surfaces at flush or commit, outside the controller, so the shared advice looked like the easy place to catch it. The code chosen in ticket 04 (`CONCURRENT_MODIFICATION`) also contradicted api.md.

## Risks it brings
Medium. `platform` breaks silently if the index is renamed, an unrelated module's integrity errors are rethrown from the advice, and a user ID can reach debug logs.

## How we solved it
The user chose a new user error. `UserErrorCode.USER_ADDRESS_DEFAULT_CONFLICT` (409) was added. `AddressService.flushOrConflict()` flushes after every default move and turns the violation into that `DomainException`, without logging. `handleIntegrity` was removed from `platform`. The spec and ticket 04 now name the new code. `AddressDefaultIT.indexViolationIsAConflict` guards it. The review also asked whether `lockById` (a scalar `select u.id`) really locks: `show-sql` shows `select u1_0.id from identity.users u1_0 where u1_0.id=? for no key update of u1_0`, so it does.

## Code before
```java
// file: ProblemDetailsAdvice.java
@ExceptionHandler(DataIntegrityViolationException.class)
ResponseEntity<Object> handleIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
    if (ex.getMessage() == null || !ex.getMessage().contains("uk_addresses_user_id_default")) {
        throw ex;
    }
    log.debug("One-default index violated", ex);
    return respond(PlatformErrorCode.CONCURRENT_MODIFICATION, 409, null, request, List.of());
}
```

## Code after
```java
// file: AddressService.java
private void flushOrConflict() {
    try {
        addresses.flush();
    } catch (DataIntegrityViolationException ex) {
        throw new DomainException(UserErrorCode.USER_ADDRESS_DEFAULT_CONFLICT);
    }
}
```

## Prevention / lessons
Map a module's constraint violation to its own error code inside that module (concurrency.md). `platform` never names another module's tables or indexes.

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
