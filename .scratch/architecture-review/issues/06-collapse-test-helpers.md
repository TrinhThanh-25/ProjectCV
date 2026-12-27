# 06: Collapse duplicated test helpers into testsupport

**What to build:** one copy of each test helper.

**Blocked by:** 05 (moves the same files)

**Status:** done. Remaining thread pools (e.g. `PasswordResetRaceIT`, `ProductPublishRaceIT`) hold a lock before submitting, an order `raceAll` cannot express. No test deleted.

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q8.

- [ ] Delete private `count`, `text`, `status`, `isResetMail` and thread-pool helpers; call `IdentityDb`, `VerifyResetSupport`, `RaceSupport.raceAll` (keep a pool only where `raceAll` cannot express the latch order).
- [ ] Fold `VerifyResetDb` into `IdentityDb`.
- [ ] Seeding stays SQL through `IdentityDb` (testing.md).

**Contended writes:** none.

## Requirements → tests

| Requirement | Test |
|---|---|
| No behaviour change | full `./mvnw verify` |
