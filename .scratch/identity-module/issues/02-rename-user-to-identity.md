# 02: Rename `user` to `identity` and the account codes to `IDENTITY_*`

**What to build:** the current `user` module becomes `identity`, with no logic change except the account error codes. Addresses stay inside it until ticket 04. Covers stories 2 and 5 (P1).

**Blocked by:** 01

**Status:** needs-triage

Spec: [Identity module](../spec.md)

- [ ] Main and test packages moved with `git mv` (`user` → `identity`). The move and the code rename below are one commit, because `ErrorCodeConventionTest` takes the prefix from the enum's package and a move-only commit fails it. The commit holds no other logic change, and git still detects the moved files as renames by similarity.
- [ ] The migration folder moved with `git mv src/main/resources/db/migration/user src/main/resources/db/migration/identity`. File names and versions unchanged. The `addresses` migration moves to a `user` folder in ticket 04.
- [ ] `identity/package-info.java`: module id `identity`, display name, `allowedDependencies = {"shared", "platform"}`, and an updated Javadoc. Schema mentions are gone.
- [ ] `UserApi` renamed `IdentityApi`, with `isEmailVerified` unchanged.
- [ ] `notification` depends on `identity::events`, and `ModularityTest.notificationDependsOnUserEventsOnly` is renamed and points at `identity..`.
- [ ] `identity` added to the commitlint `scope-enum` in or before the commit that first uses the scope. `user` stays in it, because ticket 04 creates the module.
- [ ] The account codes move from `UserErrorCode` to a new `IdentityErrorCode` in the `identity` root package and are renamed to `IDENTITY_*` (`USER_NOT_FOUND` becomes `IDENTITY_USER_NOT_FOUND`, every other account code swaps the prefix). Statuses and descriptions unchanged. The three `USER_ADDRESS_*` codes stay as they are in `UserErrorCode`, still inside `identity` for now.
- [ ] `ErrorCodeConventionTest` exempts exactly the three `USER_ADDRESS_*` constants, with a comment naming ticket 04. Nothing else in the test changes.
- [ ] The standards, `CONTEXT.md`, the living specs and their tickets (`accounts-and-auth`, `addresses`), and the tests that name an account code use the new name. History records keep the old names: `docs/error-log/` entries, the frozen specs (`email-verification-and-reset`, `google-sign-in`, `admin-user-management`) and the text of accepted ADRs. `docs/api/openapi.yaml` is regenerated, and its diff contains only the `code` enum rename.
- [ ] The commit that renames the codes has `!` in its title (`refactor(identity)!: …`). Its body lists every old and new code and states the approval (user decision, 2026-12-07, recorded in the spec). A draft ADR amends ADR-0019 and `api.md#error-code-catalog` ("never renamed" becomes "renamed only with the developer's explicit approval, recorded in the feature spec and in the body of the `!` commit"). ADR-0019 gets an `Amended by:` line pointing at the draft. The draft also states that `USER_*` account codes in history records now read as `IDENTITY_*`.
- [ ] `CONTEXT.md` and the module table in `architecture.md` are updated. Accepted ADRs that name the `user` module keep their text (standards README, ADRs). The draft ADR says that those ADRs' `user` module now reads as `identity`.
- [ ] Tests (the existing ones, moved and updated for the new names):
  - the registration, login, refresh, Google, verification, reset and admin ITs pass with the new codes;
  - `ModularityTest` and `ArchitectureRulesTest` pass;
  - `OpenApiDriftIT` passes against the regenerated spec.

## Requirements → tests

| Requirement | Test |
|---|---|
| Story 2 | `ModularityTest.verifiesModuleStructure`, `RegisterAndLoginIT` (taken email returns `IDENTITY_EMAIL_TAKEN`) |
| Story 5 | the existing ITs of the module, moved |
| NFR Compatibility: only the `code` enum changes | `OpenApiDriftIT`, plus the diff reviewed in this ticket |
| NFR Compatibility: the break is one `!` commit | commit review |
| NFR Behaviour: no test weakened | the baseline count in ticket 01 |
| Required test: secured endpoint, 401 | `SecuredEndpointsIT` (unchanged) |

**Contended writes:** none changed. The existing races (`RegisterAndLoginIT.racingRegistrations`, `LoginLockoutIT`, `RefreshIT`, `AdminSuspensionIT.suspendRacesRefresh`, `GoogleTakeoverRaceIT`, `PasswordResetTokenRaceIT`) move with the module and pass unchanged.
