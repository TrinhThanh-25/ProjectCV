# 02: Admins from configuration

**What to build:** The operator lists Admin emails in configuration. A User on the list whose email is verified holds `ADMIN`. The role is granted at startup, and when the User completes Email verification or a Password reset.

**Blocked by:** 01 (Suspend and reinstate a User)

**Status:** done

Spec: [Admin user management](../spec.md), stories 1–6, decisions 3 and 14.

- [x] Property `marketplace.admin.bootstrap-emails` is a list, empty by default. Each entry is trimmed and lowercased like a login email. It appears in `.env.example` with a fake value.
- [x] On `ApplicationReadyEvent`, every `ACTIVE` User with a listed, verified email gets `ADMIN` through `INSERT … ON CONFLICT DO NOTHING`.
- [x] Completing Email verification or a Password reset runs the same check for that User, in the same transaction.
- [x] A suspended or unverified User on the list is skipped. Removing an email from the list never removes the role.
- [x] Tests:
  - a listed email that registers and verifies gets `ADMIN` in the next refreshed access token;
  - a listed but unverified email gets nothing;
  - a Password reset on a listed email grants `ADMIN`;
  - running the startup check twice, and in parallel, leaves one role row;
  - running the check with the email removed keeps the role;
  - a suspended listed User is skipped.

## Requirements → tests

| Requirement | Test |
|---|---|
| Grant at startup and on verify and reset | `AdminBootstrapServiceIT.verifyGrantsAdmin`, `.resetGrantsAdmin`, `.unverifiedGetsNothing`, `.unlistedGetsNothing` |
| Idempotent and parallel | `AdminBootstrapServiceIT.startupCheckTwice`, `.startupCheckInParallel` |
| Removing the email keeps the role | `AdminBootstrapServiceIT.removingTheEmailKeepsTheRole` |
| Suspended listed User skipped | `AdminBootstrapServiceIT.suspendedIsSkipped`, `.suspendedIsSkippedOnVerify` |

**Contended writes:** 

- **The grant running in parallel, and against a Suspension.** `AdminBootstrapServiceIT.startupCheckInParallel`, and `SuspensionRaceIT.suspendWaitsForAnOpenGrant` / `.grantWaitsForAnOpenSuspend`.
