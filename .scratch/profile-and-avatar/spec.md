# Profile and avatar

Status: ready-for-agent
Agreed with the user (2026-12-01) over two rounds of grilling (Q1–Q13). Q2 chose a Pending email proven before the switch, and every other recommendation was accepted. The test seams were confirmed separately.
Roadmap: step 5 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). It adds the `user → media` edge and nothing else had to be settled first.
Blocked by: [Accounts and auth](../accounts-and-auth/spec.md), [Email verification and reset](../email-verification-and-reset/spec.md) (Verification codes, the Recipient directory, the recording `MailSender`), [Admin user management](../admin-user-management/spec.md) (Suspension, the admin user detail) and [Media upload](../media-upload/spec.md) (`MediaApi.requireUsable`, `ImageResponse`, `ImageUrls`).
Rules: [security.md](../../docs/standards/security.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [ADR-0026](../../docs/adr/0026-email-secrets-travel-in-events.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Profile**, **Avatar**, **Email change**, **Pending email**, **Verification code**, **Email verification**).

## Problem Statement

A User can register, sign in and upload Images, but can't see or change anything about themselves afterwards. The display name typed at registration is fixed for good. An uploaded Image can't be used for anything. And a User who loses their mailbox or moves to a new address is stuck with the old one, which is also where every email from the platform keeps going.

The Google sign-in spec (story 9) and the email-verification spec both already expect an email change from this step. So does the Recipient directory, which copies the email and the display name and has no way to learn when either changes.

## Solution

Under `/api/v1/me`, a User reads their Profile and changes their display name. They set their Avatar to one of their own confirmed Images, or remove it. The Avatar is returned as the shared image response, so a client gets its three public URLs without calling `media`.

An Email change is a separate, two-step operation. The User sends the new address with their current password. It becomes their Pending email, and a Verification code goes to it. The old address keeps working for sign-in and email in the meantime. When the User proves the code, the email switches in one step: the new address is verified, every Session is kept, the Linked Google account is untouched, and the old address gets a notice that the email was changed.

`user` publishes events for a display-name change and an email change. `notification` keeps the Recipient directory up to date from them and sends the two new emails.

## User Stories

### Profile
1. As a User, I want to see my Profile (display name, Avatar) with my email, verification state, Pending email and roles, so that the app can show who I am signed in as.
2. As a User, I want to change my display name, so that I'm not stuck with what I typed at registration.
3. As a User, I want a clear error when my display name is blank or longer than 100 characters, so that I can correct it.

### Avatar
4. As a User, I want to set one of my confirmed Images as my Avatar, so that my Profile has a picture.
5. As a User, I want to replace my Avatar with another of my Images, so that I can update my picture.
6. As a User, I want to remove my Avatar, so that my Profile has no picture.
7. As a User, I want an Image that isn't mine, isn't confirmed or doesn't exist to be refused as my Avatar without saying which, so that nobody can borrow another User's picture or probe Image IDs.
8. As an Admin, I want to see a User's Avatar in the admin user detail, so that I can recognise the account I'm looking at.

### Email change
9. As a User, I want to start an Email change with my current password and the new address, and receive a Verification code there, so that I can move my account to an address I own.
10. As a User, I want my old address to keep working for sign-in until I prove the new one, so that a typo can't lock me out.
11. As a User, I want proving the code to switch my email and count as Email verification, so that I can sign in with the new address and check out straight away.
12. As a User, I want a wrong current password refused, and counted toward Login lockout, so that a stolen access token alone can't move my account.
13. As a User, I want an address that already belongs to an account, or that is my current one, refused when I start, so that I find out at once.
14. As a User, I want a wrong or expired code refused, so that only someone with access to the new mailbox can complete the change.
15. As a User who signed up with Google and has no password, I want a clear error telling me to set a password first, so that I know the way forward.
16. As a User, I want a new Email change to replace the previous one, with only the newest code valid, so that a mistyped address can be corrected.
17. As a User, I want the change refused at proof time if someone else took the address in the meantime, so that two accounts never share an email.
18. As a User, I want two proofs of the same code at once to switch my email exactly once, so that a double-tap can't corrupt my account.
19. As a User, I want my old address told when my email changes, so that I notice if someone hijacked my account.
20. As a User, I want my Sessions kept and Google sign-in to keep working after an Email change, so that changing my address doesn't sign me out everywhere.
21. As a User, I want a Password reset or a Suspension to clear my Pending email, so that a change started by someone else dies with their access.
22. As an operator, I want Email change requests to count toward the Verification code send limits, so that nobody can use them to spam an address.

### Recipient directory
23. As the platform, I want the Recipient directory to follow display-name changes and Email changes, so that emails go to the current address and greet the User by their current name.
24. As the platform, I want a repeated event delivery to leave the Recipient directory unchanged, so that a redelivery after a crash does no harm.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists. Each row is checked alone, without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 1–3 | P1 | Register, `GET /api/v1/me` (200 with the registration's display name, `avatar: null`, `pendingEmail: null`). `PUT /api/v1/me` with a new name (200, and the next `GET` shows it). A blank name and a 101-character name each return 400 `VALIDATION_FAILED`. |
| 4–7 | P1 | Upload and Confirm a JPEG through `media`, `PUT /api/v1/me/avatar` with its ID: 200, and `avatar.urls` equals `ImageUrls.of(id)`. Replace it with a second Image, then `DELETE` (204, `avatar: null`). Another User's confirmed Image, an own `PENDING` Image and a random UUID each return 422 `MEDIA_IMAGE_NOT_USABLE`, and the Avatar is unchanged. |
| 9–11 | P1 | Start an Email change (202 `{pendingEmail, expiresAt}`). The old email and password still sign in. Read the code from the mail captured for the new address and prove it (200, `email` is the new address, `emailVerified: true`, `pendingEmail: null`). Signing in with the new address works and with the old one returns 401. Done once for a verified User and once for an unverified one. |
| 12–15 | P1 | A wrong current password returns 422 `USER_CURRENT_PASSWORD_INCORRECT`, and five of them return 423 `USER_LOGIN_LOCKED`. A taken address returns 409 `USER_EMAIL_TAKEN`, and the current address returns 422 `USER_EMAIL_UNCHANGED`. A wrong code returns 422 `USER_VERIFICATION_CODE_INVALID`, and a code after 5 min 1 s on the test clock returns 422 `USER_VERIFICATION_CODE_EXPIRED`. A password-less Google User gets 422 `USER_PASSWORD_NOT_SET`. |
| 8 | P2 | Set an Avatar, then `GET /api/v1/admin/users/{id}` as an Admin: `avatar` equals the User's. The admin user list has no `avatar`. |
| 16 | P2 | Start two Email changes in a row (the minute limit raised in the test). The first code returns 422 `USER_VERIFICATION_CODE_EXPIRED`, and the second switches to the second address. |
| 17 | P2 | Start an Email change to address A, register another User with A, then prove the code: 409 `USER_EMAIL_TAKEN`, `pendingEmail` is null, and the email is unchanged. |
| 18 | P2 | Prove the same code twice, released together. Both return 200 with the same body, and exactly one `UserEmailChangedEvent` is published. |
| 19, 20 | P2 | After a switch, the mail captured for the old address is the change notice. A refresh token issued before the switch still refreshes. A Google User who changed their email signs in again with the same `sub` and lands in the same User. |
| 21 | P2 | Start an Email change, then complete a Password reset: `pendingEmail` is null and the code returns 422 `USER_VERIFICATION_CODE_EXPIRED`. The same after an Admin suspends and reinstates the User. |
| 22 | P2 | With the per-minute send limit at its test value, a second Email change request within a minute returns 429 `RATE_LIMITED` with `Retry-After`, and so does a Verification code request right after an Email change request. |
| 23, 24 | P2 | `notification` module test: delivering `UserDisplayNameChangedEvent` and `UserEmailChangedEvent` twice each leaves one Recipient row with the latest name and email. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | Every endpoint needs an access token. Each acts only on the caller, so there is no ID in the path to probe. | API tests. |
| Security | A refused Avatar returns one code, `MEDIA_IMAGE_NOT_USABLE`, whether the Image is unknown, another User's or `PENDING`. | Story 7 test. |
| Security | An Email change needs the current password. A wrong one counts toward Login lockout, and a locked account can't start one (security.md#abuse-protection). | Story 12 test. |
| Security | The Verification code is stored as an HMAC. Plaintext exists only in `EmailChangeRequestedEvent` (ADR-0026). | IT reading the table. |
| Security | A Pending email can't be used to sign in, and it reserves nothing: anyone may register with it or start an Email change to it. | Story 10 and 17 tests. |
| Limits | Display name: trimmed, 1 to 100 characters. New email: trimmed, lower-cased, at most 254 characters, a valid address. | API tests on each boundary. |
| Limits | An Email change request counts toward the existing Verification code send limits: 20 per hour per IP, 1 per minute and 5 per hour per User, shared with Email verification sends. | Story 22 test. |
| Timing | The Email change code is valid 5 minutes and burned after 5 wrong attempts, the same values as Email verification. | ITs with the movable test clock. |
| Concurrency | The switch is a conditional delete of the Pending email row, guarded by its ID and expiry (ADR-0029), in the same transaction as the email update. Two proofs at once switch the email exactly once. | Story 18 test. |
| Concurrency | Profile and Avatar writes are last-write-wins. They don't check `version` and never return 409 `CONCURRENT_MODIFICATION`. | none (stated so no `If-Match` is added by accident) |
| Retention | Replacing or removing an Avatar never deletes its Image. A Pending email row that expired more than a day ago is deleted by the daily cleanup job. | Cleanup job IT. |
| Observability | Emails are masked in logs. A Verification code is never logged. A switch logs the User ID and the outcome. | Log-capture test on the Email change flow. |
| Performance | none | |

## Implementation Decisions

### Modules
- `user` gains the `user → media` dependency through `MediaApi.requireUsable`, as the module table already allows (ticket 16). It calls it with the single Image ID and the caller's ID, and lets `MEDIA_IMAGE_NOT_USABLE` through unchanged.
- `user` builds the `avatar` field with `shared`'s `ImageUrls` and `ImageResponse`. It never asks `media` for URLs.
- `user`'s public API gains three event records:
  - `EmailChangeRequestedEvent(userId, pendingEmail, code, expiresAt)`. It carries the plaintext code, as ADR-0026 allows.
  - `UserEmailChangedEvent(userId, oldEmail, newEmail, changedAt)`.
  - `UserDisplayNameChangedEvent(userId, displayName, changedAt)`.
- `notification` listens to all three:
  - `EmailChangeRequestedEvent`: sends the code email to the Pending email.
  - `UserEmailChangedEvent`: sends the change notice to `oldEmail`, and updates the Recipient's email.
  - `UserDisplayNameChangedEvent`: updates the Recipient's display name.
  - Each Recipient update sets only its own field, so redelivery is harmless. The two emails are Vietnamese, with HTML and plain-text parts, like the existing ones.
- `media` is unchanged.

### Email change rules
- **Start** (`PUT /api/v1/me/email`), in order:
  1. Check the send limits.
  2. Check the password. Throw `USER_PASSWORD_NOT_SET` if there is none, `USER_LOGIN_LOCKED` if locked, and `USER_CURRENT_PASSWORD_INCORRECT` if it's wrong, which counts a failed attempt. This step is outside any transaction, as in change password, so the failed attempt is kept.
  3. Normalise the address. If it equals the current email: `USER_EMAIL_UNCHANGED`. If another User has it: `USER_EMAIL_TAKEN`.
  4. Upsert the caller's one Pending email row with the address, a new code HMAC, `expires_at` and zero attempts. Publish `EmailChangeRequestedEvent`. Return 202.
- **Prove** (`POST /api/v1/me/email/verify {code}`):
  1. With no row or an expired row: `USER_VERIFICATION_CODE_EXPIRED`. With a wrong code: increment attempts and return `USER_VERIFICATION_CODE_INVALID`. The fifth wrong attempt burns the row.
  2. In one transaction: delete the row conditionally on its ID and `expires_at > now`. Set `email` to the Pending email and `email_verified_at` to now, and publish `UserEmailChangedEvent`.
  3. If the conditional delete changed nothing, another proof won. Re-read the User: if their email equals the Pending email that was read, return 200 with the Profile. Otherwise return `USER_VERIFICATION_CODE_EXPIRED`.
  4. If the unique constraint on `email` fails, the transaction rolls back. Delete the Pending email row in a new transaction, then return 409 `USER_EMAIL_TAKEN`.
- The switch doesn't touch Sessions, refresh tokens, the password, the lockout or the Linked Google account.
- A Password reset and a Suspension each delete the caller's Pending email row in the same transaction as their own update.

### Schema
New `user` migrations, expand only:
- `identity.users.avatar_image_id uuid NULL`. It is a plain UUID with no cross-schema foreign key (persistence.md).
- `identity.email_change_codes`. It mirrors `identity.email_verification_codes`: `id`, `user_id` (unique, with a foreign key to `identity.users` that cascades on delete), `pending_email varchar(254) NOT NULL`, `code_hash`, `expires_at`, `attempts` (CHECK ≥ 0), `created_at` and `updated_at`.
- There are no phone, gender or date-of-birth columns. They were never created in the rebuild, so nothing is dropped.

### API contract

| Method and path | Body | Success | Errors |
|---|---|---|---|
| `GET /api/v1/me` | — | 200 Profile | — |
| `PUT /api/v1/me` | `{ displayName }` | 200 Profile | 400 `VALIDATION_FAILED` |
| `PUT /api/v1/me/avatar` | `{ imageId }` | 200 Profile | 400 `VALIDATION_FAILED`, 422 `MEDIA_IMAGE_NOT_USABLE` |
| `DELETE /api/v1/me/avatar` | — | 204, also when there is no Avatar | — |
| `PUT /api/v1/me/email` | `{ newEmail, currentPassword }` | 202 `{ pendingEmail, expiresAt }` | 400 `VALIDATION_FAILED`, 409 `USER_EMAIL_TAKEN`, 422 `USER_EMAIL_UNCHANGED`, 422 `USER_CURRENT_PASSWORD_INCORRECT`, 422 `USER_PASSWORD_NOT_SET`, 423 `USER_LOGIN_LOCKED`, 429 `RATE_LIMITED` |
| `POST /api/v1/me/email/verify` | `{ code }` | 200 Profile | 409 `USER_EMAIL_TAKEN`, 422 `USER_VERIFICATION_CODE_INVALID`, 422 `USER_VERIFICATION_CODE_EXPIRED` |

- The Profile response is `{ id, email, emailVerified, pendingEmail, displayName, avatar, roles, createdAt }`. `pendingEmail` is null when there is none or it has expired. `avatar` is `ImageResponse` or null.
- The admin user detail gains `avatar`, in the same shape. The admin user list is unchanged.
- There is one new `UserErrorCode` value: `USER_EMAIL_UNCHANGED` (422).
- There is no idempotency key. Setting the Avatar and the display name are naturally idempotent, a repeated Email change start only replaces the Pending email, and repeated proofs are handled by the rules above.
- The committed OpenAPI spec is regenerated.

### Configuration
- The code TTL and attempt limit reuse the existing Verification code properties.
- The send limits reuse the existing named limits in `platform`.
- There are no new properties.

## Testing Decisions

### What a good test is here
A test checks what a client or User can observe: the HTTP status and Problem Details `code`, the Profile body, the emails captured for each address, and whether signing in, refreshing and Google sign-in still work afterwards. It reads the Verification code out of the captured email, the way a User would. It gets Images by uploading and Confirming them through `media`'s endpoints, never by inserting `media.images` rows. `IdentityDb` reads the database only for state a client can't observe, such as a cleared Pending email row or the stored hash.

### Seams
1. **HTTP API in the full app (main seam).** Tests use `@IntegrationTest` with MockMvc, the shared Postgres container, the MinIO Testcontainer and the recording `MailSender`, and wait for mail with Awaitility. This seam covers stories 1–22. `MediaApi.requireUsable` is exercised from outside through the Avatar endpoints, since this is its first real caller.
2. **`notification` module test.** `@ApplicationModuleTest` with Modulith `Scenario`, as `RecipientDirectoryModuleIT` does. It delivers each new event twice and checks the Recipient row (stories 23 and 24), which testing.md requires for every listener.

Expiry uses the movable test clock. A test that exercises a limit lowers only that limit with `@TestPropertySource`.

### Modules tested and prior art
The tests cover `user` and `notification`, with `media` used as a black box. The prior art:
- `SessionsIT` and `AddressesIT` for `/me` calls.
- `ChangePasswordIT` and `LoginLockoutIT` for the password check and its lockout, and `LoginLockoutIT` for released-together concurrency.
- `EmailVerificationIT` and `VerificationCodeRulesIT` for codes taken from captured mail and for expiry on the test clock.
- `VerificationSendRateLimitIT` and `VerificationSendMinuteLimitIT` for the shared limits.
- `GoogleSignInIT` for signing in again with the same `sub`.
- `PasswordResetIT` and `AdminSuspensionIT` for the paths that clear the Pending email.
- `AdminUserDetailIT` for the admin detail.
- The media ITs for uploading and Confirming a fixture. Their upload steps move into a `testsupport` helper if none exists yet.

## Out of Scope

- **Phone, gender and date of birth on the Profile.** Rejected in this grilling (Q1): nothing in the rebuild reads them, and each is PII to mask. This amends ticket 07.
- **Username.** Removed in ticket 07.
- **A public User profile** (`GET /api/v1/users/{id}`). Removed in ticket 07. Reviews keep their own copy of the reviewer's display data (step 16).
- **Switching the email at once and resetting it to unverified.** Rejected in this grilling (Q2): a mistyped address would leave the User unverified with a mailbox they can't reach.
- **An Email change without the password.** Rejected (Q3): a stolen access token plus a Password reset would take over the account.
- **Cancelling a Pending email.** Rejected (Q10): it lapses within 5 minutes, and a new request replaces it.
- **Ending Sessions on an Email change.** Rejected (Q11): the password didn't change, and the change itself needed it.
- **Setting the Avatar in `PUT /api/v1/me`.** Rejected (Q4): it would need the absent-versus-null handling that legacy had.
- **`If-Match` or optimistic-lock conflicts on the Profile.** Rejected (Q13): a Profile has one writer.
- **Cropping or a square-only rule for the Avatar.** Rejected in media-upload: the client crops, and an Image has no purpose.
- **Deleting the old Avatar Image.** Rejected in media-upload: a confirmed Image is never deleted.
- **An event for Avatar changes.** Rejected (Q6): no module needs one yet.
- **Admin editing another User's Profile or email.** Not planned. Admin user management covers only Account status.
- **Demo Profiles and Avatars.** Owned by the demo seeder milestone.

## Issues

| # | Issue | Stories | Priority | Blocked by |
|---|---|---|---|---|
| 01 | [View and rename own Profile](issues/01-view-and-rename-own-profile.md) | 1–3 | P1 | — |
| 02 | [Set, replace and remove the Avatar](issues/02-set-replace-remove-avatar.md) | 4–7 | P1 | 01 |
| 03 | [Start and prove an Email change](issues/03-start-and-prove-an-email-change.md) | 9–11 | P1 | 01 |
| 04 | [Email change refusals](issues/04-email-change-refusals.md) | 12–15 | P1 | 03 |
| 05 | [Avatar in the admin user detail](issues/05-avatar-in-admin-user-detail.md) | 8 | P2 | 02 |
| 06 | [Pending email lifecycle and races](issues/06-pending-email-lifecycle-and-races.md) | 16–18 | P2 | 04 |
| 07 | [Notice to the old address. Sessions and Google sign-in kept](issues/07-notice-to-old-address-sessions-and-google-kept.md) | 19, 20 | P2 | 03 |
| 08 | [Password reset and Suspension clear the Pending email](issues/08-password-reset-and-suspension-clear-pending-email.md) | 21 | P2 | 03 |
| 09 | [Email change counts toward the send limits](issues/09-email-change-counts-toward-send-limits.md) | 22 | P2 | 03 |
| 10 | [Recipient directory follows Profile and Email changes](issues/10-recipient-directory-follows-profile-and-email-changes.md) | 23, 24 | P2 | 01, 03 |

Issues 01–04 cover every P1 story before the P2 issues 05–10 (specs.md). After 01, issues 02 and 03 may be built in parallel. After 03, so may 05 and 07–10.

Every issue is done when the "Done means" list in `CLAUDE.md` holds.

## Further Notes

- Decisions made while writing this spec, which weren't asked in the grilling:
  - An Email change to the current address returns 422 `USER_EMAIL_UNCHANGED`.
  - The `POST …/email/verify` path keeps the word "Confirm" for `media`'s Image Confirm.
  - A losing concurrent proof returns the Profile when the switch it raced already happened.
- This spec changes two earlier documents:
  - Ticket 07 of the backend rebuild said changing the email "sets it back to unverified", and it kept phone, gender and date of birth.
  - The email-verification spec said "Email change in step 5 sets it back to NULL".
  - Both are amended in the same change as this spec.
- The Recipient directory applies each event's field as it arrives. Two quick display-name changes delivered out of order could leave the older name until the next change. This is accepted: the name is used only in greetings.
- Legacy `PUT /api/me` treated an omitted avatar field as "keep" and an explicit null as "remove". The separate Avatar endpoints remove that distinction.
