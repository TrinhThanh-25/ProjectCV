# 01: Suspend and reinstate a User

**What to build:** An Admin suspends a User with a reason, which revokes every Session and stops them signing in. An Admin reinstates a suspended User. Account status is born here, along with the `/api/v1/admin/users/**` routes in `user`'s `web.admin` package.

**Blocked by:** none within this feature (needs steps 1 and 2 built)

**Status:** done

Spec: [Admin user management](../spec.md), stories 7–17, decisions 1, 4–7, 11, 12, 15 and 16.

- [x] An expand-only migration adds three columns to `identity.users`:
  - `status`: not null, default `ACTIVE`, checked to `ACTIVE` or `SUSPENDED`;
  - `suspended_at`;
  - `suspension_reason`.

  A check keeps `suspended_at` and `suspension_reason` null exactly when the status is `ACTIVE`.
- [x] `POST /api/v1/admin/users/{id}/suspend` with `{reason}` (1–500 characters after trimming), `ADMIN` only:
  - an unknown ID is 404 `USER_NOT_FOUND`;
  - a target holding `ADMIN`, including the caller, is 422 `USER_ADMIN_NOT_SUSPENDABLE`, and nothing changes;
  - a conditional update `WHERE status = 'ACTIVE'` sets the status, time and reason; zero rows is 409 `USER_ALREADY_SUSPENDED`;
  - every Session of the User is revoked in the same transaction;
  - `UserSuspendedEvent(userId, suspendedAt)` is published, with no reason;
  - returns 204.
- [x] `POST /api/v1/admin/users/{id}/reinstate`, `ADMIN` only:
  - an unknown ID is 404;
  - an `ACTIVE` User is 409 `USER_NOT_SUSPENDED`;
  - otherwise it clears the time and reason, publishes `UserReinstatedEvent(userId, reinstatedAt)` and returns 204;
  - Sessions and the Login lockout are untouched.
- [x] Login checks the rate limit, the lockout, the password, then the status:
  - a suspended User with the right password gets 403 `USER_ACCOUNT_SUSPENDED`, with no reason in the body, and no Session opens;
  - a wrong password is the usual 401 and counts toward the lockout.
- [x] Change password answers 403 `USER_ACCOUNT_SUSPENDED` for a suspended User, after the lockout and password checks.
- [x] Refresh marks its Session used `WHERE revoked_at IS NULL` and reads the status in the same transaction. A suspended User gets `USER_REFRESH_TOKEN_INVALID`.
- [x] Suspension and Reinstatement log the target and acting User IDs at INFO, never the reason or an email.
- [x] The five error codes are declared in `user`'s enum: `USER_ACCOUNT_SUSPENDED`, `USER_NOT_FOUND`, `USER_ALREADY_SUSPENDED`, `USER_NOT_SUSPENDED` and `USER_ADMIN_NOT_SUSPENDABLE`. The committed OpenAPI spec is regenerated.
- [x] Tests, through the HTTP API, with an Admin arranged through `IdentityDb`:
  - after a suspend, the target's login gets 403 and their refresh fails;
  - change password with their still-valid access token gets 403;
  - a wrong password while suspended gets 401 and counts toward the lockout;
  - after a reinstate, a login works and old Sessions still fail;
  - 404, both 409s, and 422 for another Admin and for the caller;
  - `BUYER` and `SELLER` callers get 403 `ACCESS_DENIED`, and anonymous callers get 401 `AUTHENTICATION_REQUIRED`;
  - a suspend in parallel with refreshes of the target's Session, repeated, leaves no working Refresh token;
  - both events are published with the right fields and no reason.

## Requirements → tests

| Requirement | Test |
|---|---|
| Stories on suspend, reinstate and login | `AdminSuspensionIT.suspendStopsLoginAndRefresh`, `.reinstateRestoresLogin`, `.reinstateKeepsTheLockout`, `.wrongPasswordWhileSuspended`, `.refusals`, `.reasonValidation` |
| Change password refused while suspended | `AdminSuspensionIT.changePasswordIsRefused` |
| Required test: role checks (403 and 401) | `AdminSuspensionIT.onlyAdminsMayCall` |
| Events carry no reason | `AdminSuspensionIT.eventsArePublished` |
| NFR Concurrency: suspend against refresh | `AdminSuspensionIT.suspendRacesRefresh` |
| Suspend against the Bootstrap grant, a reset and a password change | `SuspensionRaceIT` |

**Contended writes:** 

- **A suspend racing a refresh:** `AdminSuspensionIT.suspendRacesRefresh`.
- **A suspend racing the Bootstrap grant, a Password reset and a password change:** the four tests of `SuspensionRaceIT`.
