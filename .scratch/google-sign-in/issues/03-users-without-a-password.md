# 03: Users without a password

**What to build:** A User who only signs in with Google can add a password through a Password reset and then log in either way. If they try change password, they're told they have no password yet, so the app can send them to Password reset.

**Blocked by:** 01 (Google sign-in for new and returning Users)

**Status:** done

Spec: [Google sign-in](../spec.md), stories 21–22, decision 7.

- [x] `POST /api/v1/me/password` by a User with no password is 422 `USER_PASSWORD_NOT_SET`. No Session is revoked, nothing counts toward the Login lockout, and the slow hash isn't run.
- [x] A Password reset for a User with no password sets their first password, with the same rules and effects as any reset.
- [x] `USER_PASSWORD_NOT_SET` is declared, and the OpenAPI spec is regenerated.
- [x] Tests, through the HTTP API:
  - a Google-only User's change password gets 422, and their other Sessions still refresh;
  - a Google-only User requests a Reset link, reads it from the captured email, sets a password, and then logs in with it and still signs in with Google.

## Requirements → tests

| Requirement | Test |
|---|---|
| Change password by a Google-only User | `GooglePasswordlessUserIT.changePasswordSaysNoPassword` |
| A reset sets the first password | `GooglePasswordlessUserIT.resetSetsFirstPassword` |

**Contended writes:** none.
