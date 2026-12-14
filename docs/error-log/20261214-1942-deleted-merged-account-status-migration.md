# A merged migration was deleted to remove User suspension

- **Date/time found:** 2026-12-14 19:42 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** identity / seller-shop ticket 01
- **Found by:** code-review Standards axis on `feat/seller-shop` (`7c96faa...HEAD`)
- **Fixed by:** `ba394d7` fix(identity): keep Account status, remove only suspend and reinstate

## What
`bce3e37` deletes `db/migration/identity/V2026_12_01_1000__add_account_status.sql`. The migration first landed (as `user/V2026_12_01_1000__add_account_status.sql`, `a80fb7b`) on the `feat/admin-user-management` integration branch, which merged into `feat/marketplace-foundation` (`a5c0726`, pushed to origin). persistence.md#migrations: "A migration is never edited once it is merged into a shared branch"; git.md: "An integration branch is a shared branch: its migrations are frozen". The draft ADR justifies the delete with "nothing is deployed", which persistence.md does not allow. Its one-time exception covers only the schema drop.

## Root cause
"Not deployed" was treated as "not shared". The one-time exception was stretched past its scope.

## Fix
The migration and the Account status are restored by reverting `bce3e37`. Only the suspend and reinstate feature is then removed: its endpoints, service, request body, its two events, and the codes `IDENTITY_ALREADY_SUSPENDED`, `IDENTITY_NOT_SUSPENDED` and `IDENTITY_ADMIN_NOT_SUSPENDABLE`. Every suspended check stays, and `IDENTITY_ACCOUNT_SUSPENDED` with it. The suspended cases arrange the status through `IdentityDb.suspend`. `AdminUserListIT.suspensionEndpointsAreGone` guards the removal. The draft ADR is replaced by `draft-user-suspend-and-reinstate-endpoints-removed.md`, and the seller-shop spec and ticket 01 carry a dated amendment.

## Lesson
Before deleting or editing a migration, run `git branch -a --contains <commit that added it>`. If any integration branch contains it, the migration is frozen.
