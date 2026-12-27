# 13 · Module internals: service package shape, writer pairs, IDs, schema name

Type: grilling
Status: resolved
Blocked by: 05 (package-based predicates must tolerate sub-packages)

Four small, independent sub-questions. Each is answered separately.

## 13a · Feature sub-packages inside `internal.service`

Evidence: A-05. 40+ flat files in `user/internal/service` mix use cases, value records, helpers and settings. `AddressView` is in `mapper` while `AddressDetails` is in `service`.
Options: (A) allow feature sub-packages (`service.session`, `service.google`, …), not required, used when a package passes about 15 files; (B) stay flat; (C) mandate sub-packages.
**Recommend A.** The layered rule already matches `..internal.service..`.

## 13b · Orchestrator + transactional-writer pairs

Evidence: A-04 and A-14. Four or five pairs (`AuthService`+`AccountService`, `PasswordResetService`+`PasswordResetTokenService`, `GoogleSignInService`+`GoogleAccountService`, `EmailVerificationService`+`VerificationCodeService`, `ConfirmImageService`+`ImageRecords`). The pairs are correct (slow or external work outside the transaction), but the pattern lives only in Javadoc. Naming is inconsistent. Retro cluster D (0036, 0064) is the failure this pattern prevents.
Options: (A) document the pattern once in `transactions.md` and don't rename existing classes; (B) A plus a naming convention for writers, renaming existing classes; (C) leave undocumented.
**Recommend A.** Renames cost churn for little value.

## 13c · Typed IDs in `shared.id`

Evidence: A-03. `UserId`, `SessionId` and `AddressId` are in `shared`. Every future cross-module id would land there too. A-10: `UuidV7` is package-private in `user.service`.
Options: (A) keep all typed IDs in `shared.id` (current); (B) an id lives in its owner's root package unless `CurrentUser` or `shared` itself needs it.
**Recommend A.** IDs carry no logic, and one place is simpler. Move `UuidV7` to `shared.id` only when a second module needs it (no preemptive extraction).

## 13d · Schema `identity` vs module `user`

Evidence: A-11. ADR-0005 says one schema per module. The `user` module uses schema `identity`. Renaming touches migrations and 35 test files, and repeats the costly pluralisation fallout (retro cluster F, 0082).
Options: (A) amend ADR-0005: "one schema per module; the name may differ and is listed in the module table"; (B) rename the schema to `user_account` or similar.
**Recommend A.**

## Answer

All four accepted as recommended (2026-12-04, round 2).
- 13a: feature sub-packages in `internal.service` are allowed, not required (guide: past about 15 files).
- 13b: document the orchestrator + transactional-writer pattern once in `transactions.md`. No renames.
- 13c: typed IDs stay in `shared.id`. `UuidV7` moves to `shared.id` only at a second use.
- 13d: amend ADR-0005 so a schema name may differ from the module name and is listed in the module table. No rename of `identity`. Under 02, this is a small amendment edited in place with a `Superseded`/amended note, not a new ADR, unless Phase 3 judges otherwise.
