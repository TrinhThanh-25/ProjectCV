# 0081 — Address create and make-default had no unauthenticated (401) test

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / addresses
- **Related issue / spec:** `.scratch/addresses/spec.md` (Security NFR)
- **Related commits:**
  - Introduced by: `9ff2c5e` feat(user): save and list addresses; `c5dd206` feat(user): choose the default address
  - Fixed by: `7003373` fix(user): bring the addresses feature in line with its review
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
The Spec review found that the NFR "Every endpoint needs authentication" had 401 tests for list, get, edit and delete, but none for `POST /api/v1/me/addresses` or make-default.

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
(no test calls POST /api/v1/me/addresses or make-default without a token)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

AddressesIT.java:163 covers only GET. AddressDetailIT.java:194 covers get, edit and delete.

## Root cause
The security matrix was tested per test class, not per endpoint.

## Risks it brings
Low. A security config change that opened those endpoints would not be caught.

## How we solved it
`AddressesIT.needsAuthentication` also posts a create without a token, and `AddressDefaultIT.makeDefaultNeedsAuthentication` posts make-default without one. Both expect 401 `AUTHENTICATION_REQUIRED`.

## Code before
```java
(no test)
```

## Code after
```java
// file: AddressDefaultIT.java
mvc.perform(post(BASE + "/" + UUID.randomUUID() + "/make-default"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
```

## Prevention / lessons
Every endpoint gets its own 401 test (as in error 0046).

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
