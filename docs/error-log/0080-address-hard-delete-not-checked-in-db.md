# 0080 — No test checked that a deleted Address's row is gone

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / addresses
- **Related issue / spec:** `.scratch/addresses/spec.md` (Retention NFR)
- **Related commits:**
  - Introduced by: `fbc8b86` feat(user): read, edit and delete an address
  - Fixed by: `7003373` fix(user): bring the addresses feature in line with its review
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
The Spec review found that the Retention NFR ("Repository IT: the row is gone after delete") had no test. AddressDetailIT only checked the HTTP 404 after a delete, which a soft delete would also pass.

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
(no test queries identity.addresses after DELETE)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

AddressDetailIT.java:114 checked `status().isNotFound()` only.

## Root cause
The HTTP seam was taken as enough. The spec named a second, narrow database seam for this check.

## Risks it brings
Low. A later change to soft delete would pass every test while contradicting the agreed retention rule.

## How we solved it
`deletingDefaultPromotesNewest` now also counts the row in `identity.addresses` and expects zero.

## Code before
```java
// file: AddressDetailIT.java
mvc.perform(auth(get(BASE + first), tokens)).andExpect(status().isNotFound());
```

## Code after
```java
// file: AddressDetailIT.java
assertThat(jdbc.queryForObject(
                "select count(*) from identity.addresses where id = ?::uuid", Integer.class, first))
        .as("a hard delete: the row is gone")
        .isZero();
```

## Prevention / lessons
Every row in a spec's NFR "Tested by" column maps to a named test before the ticket closes.

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
