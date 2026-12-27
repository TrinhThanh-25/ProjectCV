# 0079 — The address cap's concurrency test sent only 2 parallel creates

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / addresses
- **Related issue / spec:** `.scratch/addresses/issues/03-address-cap.md`
- **Related commits:**
  - Introduced by: `e27a986` feat(user): cap a User at 10 addresses
  - Fixed by: `7003373` fix(user): bring the addresses feature in line with its review
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
The Standards review found that `AddressCapIT` raced 2 creates at 9 Addresses. concurrency.md#conditional-updates says a threshold test "sends more parallel requests than the threshold" and asserts the state after them.

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
AddressCapIT.java:83  Executors.newFixedThreadPool(2)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

The ticket itself asked for two creates at 9, so the test matched the ticket but not the standard.

## Root cause
The ticket was written from the spec's NFR ("two creates race at 9"), which predates the stricter standard wording.

## Risks it brings
Low. A lock that held for two writers but failed under more contention would go unnoticed.

## How we solved it
The test now releases 12 creates together from no Addresses. It asserts exactly ten 201s and two 422s, 10 saved Addresses and exactly one default. The spec NFR and ticket 03 were updated.

## Code before
```java
// file: AddressCapIT.java
ExecutorService pool = Executors.newFixedThreadPool(2);  // at 9 Addresses
```

## Code after
```java
// file: AddressCapIT.java
int attempts = 12;
ExecutorService pool = Executors.newFixedThreadPool(attempts);  // from none
...
assertThat(statuses).filteredOn(s -> s == 201).hasSize(10);
assertThat(statuses).filteredOn(s -> s == 422).hasSize(2);
```

## Prevention / lessons
Ticket test lists for a threshold say "more parallel requests than the threshold".

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.
