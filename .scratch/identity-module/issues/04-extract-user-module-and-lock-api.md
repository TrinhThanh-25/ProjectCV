# 04: Extract the `user` module and `UserLockApi`

**What to build:** Addresses move out of `identity` into a new, small `user` module. `AddressService` no longer touches `UserRepository`. It calls a narrow `UserLockApi` that `identity` provides. Covers stories 4 and 5 (P1).

**Blocked by:** 03

**Status:** needs-triage

Spec: [Identity module](../spec.md)

- [ ] New module `user` with `allowedDependencies = {"shared", "identity"}`. It holds `Address`, `AddressRepository`, `AddressService`, `AddressQueryService`, `AddressLookupQueryService`, `AddressController` and its DTOs, `AddressApi`, `AddressCopy`, `AddressId` (moved from `shared.id`), and `UserErrorCode` with only the three `USER_ADDRESS_*` codes. Routes and bodies are unchanged.
- [ ] `identity.UserLockApi.lockUser(UserId)` implemented in `identity.internal.service` with `@Transactional(propagation = MANDATORY)` and the same `PESSIMISTIC_WRITE` query as `UserRepository.lockById`. A missing user throws a `DomainException` with `IDENTITY_USER_NOT_FOUND`. It exposes neither `User` nor its repository.
- [ ] `AddressService` calls `UserLockApi` in create, make-default, edit and delete, before it counts or moves the default.
- [ ] `V2026_12_01_1100__create_addresses.sql` moves with `git mv` from `db/migration/identity/` (renamed in ticket 02) to a new `db/migration/user/`. Its version stays later than the `users` migration, and the `ON DELETE CASCADE` foreign key to `users` stays (user decision, 2026-12-07; recorded in the ownership map by ticket 01).
- [ ] `UserLockApi` is `@Transactional(propagation = MANDATORY)` as the spec records (a deviation from `transactions.md`'s default `REQUIRED`). An address route may answer 404 `IDENTITY_USER_NOT_FOUND` when a token outlives its user row. The spec accepts this, and nothing else changes for it.
- [ ] The open `addresses` ticket 01 (the `Location` header removal) is merged before this ticket starts, or the conflict in the address controller is resolved in favour of that fix.
- [ ] The three-constant exemption in `ErrorCodeConventionTest` is removed, and a test asserts no exemption remains.
- [ ] The address tests move to `user..` with their assertions unchanged, including the race tests.
- [ ] `identity` has no dependency on `user` (checked by `ModularityTest`), and `user` reaches `identity` only through its root package.
- [ ] `docs/api/openapi.yaml` has no diff from this ticket. `CONTEXT.md`, the module table, the table ownership map and the `.scratch/addresses` tests table are updated for the new package names. The commitlint `scope-enum` keeps `user`.
- [ ] Tests:
  - concurrent creates stop at 10 Addresses, and concurrent make-default calls leave one default;
  - edit, delete, ownership (404 for another User) and the default rules are unchanged;
  - `UserLockApi` fails outside a transaction and fails for a missing user, and a second transaction waits for the first;
  - deleting a user row removes its Addresses.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 4 | `ModularityTest.verifiesModuleStructure`, `AddressesIT` (moved) |
| Story 5 | `AddressDetailIT`, `AddressDefaultIT`, `AddressCapIT` (moved, unchanged) |
| NFR Concurrency: lock before count or move | `AddressCapIT.racingCreatesStopAtTen`, `AddressDefaultIT.racingMakeDefaultLeavesOne`, `UserLockApiIT` (new) |
| NFR Data integrity: cascade kept | `AddressCascadeIT.deletingUserDeletesAddresses` (new) |
| Missing user fails explicitly | `UserLockApiIT.missingUserFails` (new) |
| NFR Observability: nothing newly logged | `AddressesIT.logsNoPersonalData`, `AddressDetailIT.editLogsNoPersonalData` (moved, unchanged) |
| Required test: ownership negative (404) | `AddressDetailIT` |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` |
| Required test: paginated, heavy read | none exist (the standards review IMP-07 gap is unchanged by this ticket) |

**Contended writes:**

- **Address create, make-default, edit and delete under the User-row lock:** `AddressCapIT.racingCreatesStopAtTen` and `AddressDefaultIT.racingMakeDefaultLeavesOne`, unchanged. `UserLockApiIT` adds one test of the lock itself.
