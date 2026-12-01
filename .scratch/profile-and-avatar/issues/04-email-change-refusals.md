# 04: Email change refusals

**What to build:** an Email change is refused clearly when the password is wrong or missing, the account is locked, the address is taken or unchanged, or the code is wrong or expired. A wrong password counts toward Login lockout, so a stolen access token alone can't move an account. Covers stories 12–15 (P1).

**Blocked by:** 03

**Status:** ready-for-agent

Spec: [Profile and avatar](../spec.md) (Email change rules, API contract)

- [ ] Start, in the spec's order:
  - no password returns 422 `USER_PASSWORD_NOT_SET`;
  - a locked account returns 423 `USER_LOGIN_LOCKED` with `Retry-After`;
  - a wrong password returns 422 `USER_CURRENT_PASSWORD_INCORRECT` and counts a failed attempt;
  - the current address, after normalising, returns 422 `USER_EMAIL_UNCHANGED`;
  - another User's address returns 409 `USER_EMAIL_TAKEN`;
  - a malformed address or one over 254 characters returns 400 `VALIDATION_FAILED`.
- [ ] Prove:
  - a wrong code increments attempts and returns 422 `USER_VERIFICATION_CODE_INVALID`, and the fifth wrong attempt burns the row;
  - no row, an expired row or a burned row returns 422 `USER_VERIFICATION_CODE_EXPIRED`.
- [ ] `USER_EMAIL_UNCHANGED` (422) is added to `UserErrorCode`, and the committed OpenAPI spec is regenerated.
- [ ] Tests (HTTP seam):
  - five wrong passwords, then a sixth attempt, return 423, and signing in is locked too;
  - the current address in different case returns `USER_EMAIL_UNCHANGED`;
  - a taken address returns 409, and no code is sent;
  - a wrong code, then the right one, still switches; five wrong codes burn the right one;
  - a code proven after moving the test clock 5 minutes and 1 second ahead returns `USER_VERIFICATION_CODE_EXPIRED`;
  - a password-less Google User gets `USER_PASSWORD_NOT_SET`.
