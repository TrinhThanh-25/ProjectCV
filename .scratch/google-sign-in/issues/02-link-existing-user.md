# 02: Link to an existing User, with the unverified takeover

**What to build:** A User who registered with a password signs in with Google using the same email and lands in their existing account, which now has a Linked Google account. If that account's email was never verified, the Google sign-in proves who owns the inbox, so the password, the Login lockout and every Session of whoever registered it are removed before linking. A User can only ever be linked to one Google account.

**Blocked by:** 01 (Google sign-in for new and returning Users)

**Status:** done

Spec: [Google sign-in](../spec.md), stories 16–19 and 24, decisions 2, 4 and 8. Rule: [security.md](../../../docs/standards/security.md#login-and-account).

- [x] An unknown `sub` with a verified Google email that matches a **verified** User links that `sub` to the User and signs them in. Their password and existing Sessions keep working.
- [x] An unknown `sub` with an email that matches an **unverified** User, in one transaction:
  - clears the password and the Login lockout state;
  - revokes every existing Session;
  - sets `email_verified_at`;
  - links the `sub`;
  - opens the new Session.

  If any step fails, nothing changes.
- [x] An unknown `sub` with the email of a User who already has a different Linked Google account is 409 `USER_GOOGLE_ACCOUNT_CONFLICT`, and the existing link is unchanged. This replaces ticket 01's placeholder 409 for an existing email.
- [x] Login lockout doesn't block Google sign-in, and Google sign-in doesn't reset the failure count.
- [x] Races are settled by the unique constraints:
  - Two first sign-ins with one `sub` end with one User and one link. The loser continues as a returning sign-in.
  - Losing on `user_id` is 409.
- [x] Tests, through the HTTP API:
  - register and verify, then Google sign-in with the same email: same `sub` claim, the password still logs in, and the old Session still refreshes;
  - register unverified and keep the Refresh token, then Google sign-in: the old Refresh token gets 401, the old password gets 401 `USER_INVALID_CREDENTIALS`, the User is verified, and the new Session works;
  - lock the unverified User, then Google sign-in, then a Password reset: the new password logs in at once;
  - a second Google account with a linked User's email gets 409;
  - a locked, linked User still signs in with Google, and password login stays locked;
  - two concurrent first sign-ins with one `sub` give one User;
  - the takeover racing a password login and a password change leaves no live Session of the first registrant and no password hash written back over the cleared one (`GoogleTakeoverRaceIT`, built after commit fc89c35).

## Requirements → tests

| Requirement | Test |
|---|---|
| Link a verified User | `GoogleLinkExistingUserIT.verifiedUserIsLinked`, `.emailIsNormalisedBeforeMatching` |
| Unverified takeover | `GoogleLinkExistingUserIT.unverifiedUserIsTakenOver`, `.takeoverClearsTheLockout` |
| Conflict | `GoogleLinkExistingUserIT.secondGoogleAccountIsAConflict`, `.conflictDoesNotRunTheTakeover` |
| Lockout rules, suspended | `GoogleLinkExistingUserIT.lockoutDoesNotBlockGoogle`, `.googleSignInKeepsTheFailureCount`, `.suspendedMatchedUserIsRefused` |
| Races | `GoogleLinkExistingUserIT.concurrentLinkingGivesOneLink`, `.staggeredLinkingNeverConflictsWithItself`, `.concurrentDifferentSubsLinkOnlyOne`, `GoogleTakeoverRaceIT` |

**Contended writes:** 

- **First sign-ins racing on one `sub`, or on one email with two `sub`s:** the three concurrent tests of `GoogleLinkExistingUserIT`.
- **The takeover racing a password login and a password change:** `GoogleTakeoverRaceIT.loginsRacingTheTakeoverKeepNoSession` and `.changesRacingTheTakeoverSetNoPassword`.
