# 02: Register sends a Verification code, and the User verifies it

**What to build:** a new User registers, receives a Vietnamese email holding a 6-digit Verification code (in Mailpit locally), and types it into the app, which marks their email as verified. This is the tracer bullet through the whole mail path, so `notification` is born here.

**Blocked by:** 01 (Movable test clock and Awaitility).

**Status:** done

Spec: [Email verification and password reset](../spec.md)

- [x] `notification` exists as a module that reacts only to `user` events. It has a `MailSender` port with an SMTP adapter under `internal.integration`, and renders Thymeleaf templates with HTML and plain-text parts, in Vietnamese.
- [x] Mailpit is in the local Compose file, and the `local` profile sends to it. The from-address and `marketplace.frontend.base-url` are configuration properties, with fake values in `.env.example`.
- [x] A migration adds `identity.users.email_verified_at` (nullable) and the `identity.email_verification_codes` table: one row per User, an HMAC-SHA256 hash with a server secret, `expires_at` and `attempts`.
- [x] Register also publishes `EmailVerificationRequestedEvent(userId, email, code, expiresAt)`. `UserRegisteredEvent` is unchanged.
- [x] `notification` sends the verification email from that event. A failed send throws, and no code or full email address is logged.
- [x] `POST /api/v1/me/email-verification` `{code}`:
  - the right code returns 204, sets `email_verified_at` and deletes the code;
  - a wrong code returns 422 `USER_VERIFICATION_CODE_INVALID`.
- [x] `UserApi.isEmailVerified(userId)` exists, and `USER_EMAIL_NOT_VERIFIED` (403) is declared. The error codes are in `user`'s enum, and the OpenAPI spec is regenerated.
- [x] Tests, through the API with the recording `MailSender` and Awaitility:
  - register, read the code from the captured email, verify, and `isEmailVerified` is true;
  - a wrong code is 422 and the email stays unverified;
  - the stored hash isn't a plain SHA-256 of the code;
  - the email has both parts.

## Requirements → tests

| Requirement | Test |
|---|---|
| Register, read the code, verify | `EmailVerificationIT.registerThenVerify` |
| Wrong code, still unverified | `EmailVerificationIT.wrongCode` |
| Stored hash is keyed | `EmailVerificationIT.storedHashIsKeyed`, `VerificationCodesTest.hashIsKeyed` |
| Email has both parts | `EmailVerificationIT.emailContent` |
| Malformed code, token required | `EmailVerificationIT.malformedCode`, `.needsSignIn` |
| NFR Observability: no code in logs | `VerificationAndResetLoggingIT.noSecretsInLogs` |
| Event listener delivered twice | `VerificationEmailServiceIT.duplicateDeliveryRepeatsTheSameCode`, `.failedSendIsRetried` |

**Contended writes:** 

- **The wrong-attempt counter:** `EmailVerificationIT.parallelGuessesAreCapped` (20 parallel wrong codes, `attempts` is 5 afterwards, the right code is then expired). It does not use `RaceSupport.raceAll` yet (IMP-12).
