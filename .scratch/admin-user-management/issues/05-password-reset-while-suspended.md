# 05: Password reset while suspended

**What to build:** A suspended User can't use Password reset to get back in. The request answers as usual but sends nothing, and a Reset link issued before the Suspension is refused.

**Blocked by:** 01 (Suspend and reinstate a User)

**Status:** done

Spec: [Admin user management](../spec.md), stories 18 and 19, decision 8. Closes the item step 2 left open.

- [x] `POST /api/v1/auth/password-reset/request` for a suspended User:
  - returns the same 202 and body as for any email;
  - does comparable work, so the timing matches;
  - publishes no `PasswordResetRequestedEvent`.
- [x] Submitting a Reset link for a suspended User returns 403 `USER_ACCOUNT_SUSPENDED`. Nothing changes, and the link stays unused.
- [x] Tests:
  - suspend, then request a reset: no email is captured, and the body is identical to an unknown email's;
  - request a reset, suspend, then submit the captured link: 403, and the password is unchanged;
  - reinstate, then submit the same link while it is still valid: the reset succeeds.

## Requirements → tests

| Requirement | Test |
|---|---|
| Request while suspended sends nothing | `PasswordResetSuspendedIT.requestSendsNothing` |
| Link refused while suspended | `PasswordResetSuspendedIT.linkRefusedWhileSuspended` |
| Link works after reinstatement | `PasswordResetSuspendedIT.linkWorksAfterReinstatement` |

**Contended writes:** 

- **A reset racing a Suspension:** `SuspensionRaceIT.resetWaitsForAnOpenSuspend`.
