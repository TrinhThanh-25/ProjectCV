# Profile and avatar

Status: ready-for-agent
Agreed with the user (2026-12-13) over three rounds of grilling (Q1–Q10), which carried forward the first version of this spec (2026-12-01, commit `cc9a345` on `recon/feat/profile-and-avatar`, never built) and re-placed it on the module structure of [the identity module](../identity-module/spec.md). Every recommendation was accepted, and Q10's tickets were merged into six.
Roadmap: step 5 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). It adds the `user → media` and `user → identity::profile` edges.
Blocked by: [Identity module](../identity-module/spec.md) (branch `refactor/identity-module`, which this branch is cut from). It builds on [Accounts and auth](../accounts-and-auth/spec.md), [Email verification and reset](../email-verification-and-reset/spec.md) (Verification codes, the Recipient directory, the recording `MailSender`), [Admin user management](../admin-user-management/spec.md) (Suspension, the admin user detail) and [Media upload](../media-upload/spec.md) (`MediaApi.requireUsable`, `ImageResponse`, `ImageUrls`).
Rules: [architecture.md](../../docs/standards/architecture.md), [security.md](../../docs/standards/security.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md), [concurrency.md](../../docs/standards/concurrency.md), [ADR-0026](../../docs/adr/0026-email-secrets-travel-in-events.md), [ADR-0029](../../docs/adr/0029-conditional-updates-carry-their-guard.md), [ADR-0030](../../docs/adr/0030-public-images-through-cloudfront-with-urls-derived-in-shared.md), [the 202 ADR](../../docs/adr/draft-accepted-actions-return-202.md), [the Profile placement ADR](../../docs/adr/draft-profile-stored-in-identity-managed-by-user.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Profile**, **Avatar**, **Email change**, **Pending email**, **Verification code**, **Email verification**, **Recipient directory**).

## Problem Statement

A User can register, sign in and upload Images, but can't see or change anything about themselves afterwards. The display name typed at registration is fixed for good. An uploaded Image can't be used for anything. A User who loses their mailbox or moves to a new address is stuck with the old one, which is also where every email from the platform keeps going. There is no endpoint that tells a client who is signed in.

The Google sign-in spec (story 9) and the email-verification spec both expect an Email change from this step. So does the Recipient directory, which copies the email and the display name and has no way to learn when either changes.

The data sits in `identity` (the `users` row), but `identity` can't call `media` to check an Image: `media` already depends on `identity`, and the reverse edge would be a cycle.

## Solution

Under `/api/v1/me/profile`, a User reads their Profile and changes their display name. They set their Avatar to one of their own confirmed Images, or remove it. The Avatar is returned as the shared image response, so a client gets its public URLs without calling `media`. These endpoints live in `user`: it checks the Image through `media`, and reads and writes the Profile through a narrow `identity` contract, `ProfileApi`, that only `user` may call. The Profile itself stays on the `users` row.

`GET /api/v1/me`, in `identity`, returns the caller's User: email, verification state, Pending email and roles.

An Email change is a separate, two-step operation in `identity`. The User sends the new address with their current password. It becomes their Pending email, and a Verification code goes to it. The old address keeps working for sign-in and email in the meantime. When the User proves the code, the email switches in one step: the new address is verified, every Session is kept, the Linked Google account is untouched, and the old address gets a notice that the email was changed.

`identity` publishes events for a display-name change, an Email change request and an Email change. `notification` keeps the Recipient directory up to date from them and sends the two new emails.

## User Stories

### Profile and the caller's User
1. As a User, I want to see my Profile (display name, Avatar), so that the app can show my name and picture.
2. As a User, I want to change my display name, so that I'm not stuck with what I typed at registration.
3. As a User, I want a clear error when my display name is blank or longer than 100 characters, so that I can correct it.
4. As a User, I want to see my email, whether it is verified, my Pending email and my roles, so that the app knows who is signed in and what I can do.

### Avatar
5. As a User, I want to set one of my confirmed Images as my Avatar, so that my Profile has a picture.
6. As a User, I want to replace my Avatar with another of my Images, so that I can update my picture.
7. As a User, I want to remove my Avatar, so that my Profile has no picture.
8. As a User, I want an Image that isn't mine, isn't confirmed or doesn't exist to be refused as my Avatar without saying which, so that nobody can borrow another User's picture or probe Image IDs.
9. As an Admin, I want to see a User's Avatar in the admin user detail, so that I can recognise the account I'm looking at.

### Email change
10. As a User, I want to start an Email change with my current password and the new address, and receive a Verification code there, so that I can move my account to an address I own.
11. As a User, I want my old address to keep working for sign-in until I prove the new one, so that a typo can't lock me out.
12. As a User, I want proving the code to switch my email and count as Email verification, so that I can sign in with the new address and check out straight away.
13. As a User, I want a wrong current password refused, and counted toward Login lockout, so that a stolen access token alone can't move my account.
14. As a User, I want an address that already belongs to an account, or that is my current one, refused when I start, so that I find out at once.
15. As a User, I want a wrong or expired code refused, so that only someone with access to the new mailbox can complete the change.
16. As a User who signed up with Google and has no password, I want a clear error telling me to set a password first, so that I know the way forward.
17. As a User, I want a new Email change to replace the previous one, with only the newest code valid, so that a mistyped address can be corrected.
18. As a User, I want the change refused at proof time if someone else took the address in the meantime, so that two accounts never share an email.
19. As a User, I want two proofs of the same code at once to switch my email exactly once, so that a double-tap can't corrupt my account.
20. As a User, I want my old address told when my email changes, so that I notice if someone hijacked my account.
21. As a User, I want my Sessions kept and Google sign-in to keep working after an Email change, so that changing my address doesn't sign me out everywhere.
22. As a User, I want a Password reset or a Suspension to clear my Pending email, so that a change started by someone else dies with their access.
23. As an operator, I want Email change requests to count toward the Verification code send limits, so that nobody can use them to spam an address.

### Recipient directory
24. As the platform, I want the Recipient directory to follow display-name changes and Email changes, so that emails go to the current address and greet the User by their current name.
25. As the platform, I want a repeated event delivery to leave the Recipient directory unchanged, so that a redelivery after a crash does no harm.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists. Each row is checked alone, without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 1–3 | P1 | Register, `GET /api/v1/me/profile` (200 with the registration's display name and `avatar: null`). `PUT /api/v1/me/profile` with a new name (200, and the next `GET` shows it). A blank name and a 101-character name each return 400 `VALIDATION_FAILED`. |
| 4 | P1 | Register, `GET /api/v1/me`: 200 with the email, `emailVerified: false`, `pendingEmail: null` and `roles: [BUYER]`. After Email verification, `emailVerified` is `true`. |
| 5–8 | P1 | Upload and Confirm a JPEG through `media`, `PUT /api/v1/me/profile/avatar` with its ID: 200, and `avatar.urls` equals `ImageUrls.of(id)`. Replace it with a second Image, then `DELETE` (204, and the Profile shows `avatar: null`). Another User's confirmed Image, an own `PENDING` Image and a random UUID each return 422 `MEDIA_IMAGE_NOT_USABLE`, and the Avatar is unchanged. |
| 10–12 | P1 | `POST /api/v1/me/email-change` (202, no body). `GET /api/v1/me` shows `pendingEmail`. The old email and password still sign in. Read the code from the mail captured for the new address and `POST /api/v1/me/email-change/verify` (200, `email` is the new address, `emailVerified: true`, `pendingEmail: null`). Signing in with the new address works and with the old one returns 401. Done once for a verified User and once for an unverified one. |
| 13–16 | P1 | A wrong current password returns 422 `IDENTITY_CURRENT_PASSWORD_INCORRECT`, and five of them return 423 `IDENTITY_LOGIN_LOCKED`. A taken address returns 409 `IDENTITY_EMAIL_TAKEN`, and the current address returns 422 `IDENTITY_EMAIL_UNCHANGED`. A wrong code returns 422 `IDENTITY_VERIFICATION_CODE_INVALID`, and a code after 5 min 1 s on the test clock returns 422 `IDENTITY_VERIFICATION_CODE_EXPIRED`. A password-less Google User gets 422 `IDENTITY_PASSWORD_NOT_SET`. |
| 9 | P2 | Set an Avatar, then `GET /api/v1/admin/users/{id}` as an Admin: `avatar` equals the one in the User's Profile. The admin user list has no `avatar`. |
| 17 | P2 | Start two Email changes in a row (the minute limit raised in the test). The first code returns 422 `IDENTITY_VERIFICATION_CODE_INVALID` (a replaced code is a wrong guess against the new row, as in Email verification), and the second switches to the second address. |
| 18 | P2 | Start an Email change to address A, register another User with A, then prove the code: 409 `IDENTITY_EMAIL_TAKEN`, `pendingEmail` is null, and the email is unchanged. |
| 19 | P2 | Prove the same code twice, released together. Both return 200 with the same body, and exactly one `UserEmailChangedEvent` is published. |
| 20, 21 | P2 | After a switch, the mail captured for the old address is the change notice. A refresh token issued before the switch still refreshes. A Google User who changed their email signs in again with the same `sub` and lands in the same User. |
| 22 | P2 | Start an Email change, then complete a Password reset: `pendingEmail` is null and the code returns 422 `IDENTITY_VERIFICATION_CODE_EXPIRED`. The same after an Admin suspends and reinstates the User. |
| 23 | P2 | With the per-minute send limit at its test value, a second Email change request within a minute returns 429 `RATE_LIMITED` with `Retry-After`, and so does a Verification code request right after an Email change request. |
| 24, 25 | P2 | `notification` module test: delivering `UserDisplayNameChangedEvent` and `UserEmailChangedEvent` twice each leaves one Recipient row with the latest name and email. |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | Every endpoint needs an access token. Each acts only on the caller, so there is no ID in the path to probe. | `SecuredEndpointsIT` and the API tests. |
| Security | A refused Avatar returns one code, `MEDIA_IMAGE_NOT_USABLE`, whether the Image is unknown, another User's or `PENDING`. | Story 8 test. |
| Security | Only `user` calls `ProfileApi`, since `ProfileApi.changeAvatar` trusts its caller to have checked the Image. | `IdentityBoundariesTest` rule with a deliberate-violation test (ticket 01). |
| Security | An Email change needs the current password. A wrong one counts toward Login lockout, and a locked account can't start one (security.md#abuse-protection). | Story 13 test. |
| Security | The Verification code is stored as an HMAC. Plaintext exists only in `EmailChangeRequestedEvent` (ADR-0026). | IT reading the table through `IdentityDb`. |
| Security | A Pending email can't be used to sign in, and it reserves nothing: anyone may register with it or start an Email change to it. | Story 11 and 18 tests. |
| Limits | Display name: trimmed, 1 to 100 characters. New email: trimmed, lower-cased, at most 254 characters, a valid address. | API tests on each boundary. |
| Limits | An Email change request counts toward the existing Verification code send limits: 20 per hour per IP, 1 per minute and 5 per hour per User, shared with Email verification sends. | Story 23 test. |
| Timing | The Email change code is valid 5 minutes and burned after 5 wrong attempts, the same values as Email verification. | ITs with the movable test clock. |
| Concurrency | The switch is a conditional delete of the Pending email row, guarded by its ID and expiry (ADR-0029), in the same transaction as the email update. Two proofs at once switch the email exactly once. | Race test `EmailChangeProveRaceIT` (story 19). |
| Concurrency | The wrong-code attempt counter is a conditional update that carries its guard (ADR-0029): it increments only while the row is unexpired and under 5 attempts, and the row count decides the response. More than 5 wrong proofs sent together leave `attempts` at no more than 5, the row burned, and the right code refused afterwards. | Race test `EmailChangeAttemptRaceIT` (story 15). |
| Concurrency | Two Email change starts at once leave exactly one Pending email row (the upsert on the unique `user_id`), holding the address and code of one of the two requests, never a mix. | Race test `EmailChangeStartRaceIT` (story 17). |
| Concurrency | Two Users holding the same Pending email prove at once: exactly one switches, and the other gets 409 `IDENTITY_EMAIL_TAKEN`. The unique constraint on `email` decides. | Race test `EmailChangeProveRaceIT` (story 18). |
| Concurrency | A Suspension or a Password reset racing a proof leaves a consistent state: the Pending email row is gone, and a suspended User stays suspended. | Race test `EmailChangeClearedRaceIT` (story 22). |
| Concurrency | Profile and Avatar writes are last-write-wins. They don't check `version` and never return 409 `CONCURRENT_MODIFICATION`. | none (stated so no `If-Match` is added by accident) |
| Retention | Replacing or removing an Avatar never deletes its Image. A Pending email row that expired more than a day ago is deleted by the existing daily cleanup job (`SessionCleanupService`). | `AvatarIT`, cleanup job IT. |
| Observability | Emails are masked in logs. A Verification code is never logged. A switch logs the User ID and the outcome. | Log-capture test on the Email change flow. |
| Performance | `GET /api/v1/me/profile`, `GET /api/v1/me` and the admin user detail each run a constant number of queries. | `QueryCounter` tests (tickets 01 and 06). |

## Implementation Decisions

### Modules
Recorded in [the Profile placement ADR](../../docs/adr/draft-profile-stored-in-identity-managed-by-user.md).

- **`identity`** keeps the Profile on the `users` row: `display_name` (exists) and a new `avatar_image_id`. It owns Email change, `GET /api/v1/me` and the admin user detail.
- **`identity` exposes `ProfileApi`**, a public interface in its root package, annotated `@NamedInterface("profile")`:
  - `ProfileView profileOf(UserId)`: the display name and the avatar image ID (or null).
  - `void rename(UserId, String displayName)`: stores the trimmed name and publishes `UserDisplayNameChangedEvent` when the name actually changes.
  - `void changeAvatar(UserId, @Nullable UUID imageId)`: stores the ID, or clears it on null. Its Javadoc states that the caller has already checked the Image with `MediaApi.requireUsable`, which is why only `user` may call it.
  - `user` lists `identity::profile` in `allowedDependencies`, and no other module does. A new `IdentityBoundariesTest` rule fails if any class outside `identity` and `user` depends on `ProfileApi`, with a deliberate-violation test like the existing `rootPackageRuleBites` (the rule holds whether or not Modulith also counts the type in the unnamed interface).
  - Adding a named interface to `identity` relaxes the "`user` reaches `identity` through its root package only" rule in `IdentityBoundariesTest` and architecture.md only as far as `ProfileApi`: it is a root-package type, so the package rule itself stands.
- **`user`** owns the Profile endpoints. For an Avatar it calls `MediaApi.requireUsable(Set.of(imageId), caller)` then `ProfileApi.changeAvatar`, in one transaction, and lets `MEDIA_IMAGE_NOT_USABLE` through unchanged. A confirmed Image is never deleted or unconfirmed, so the check cannot go stale before the write. It builds the `avatar` field with `shared`'s `ImageUrls` and `ImageResponse`, and never asks `media` for URLs.
- **New edges** (ADR-0037, declared in the ticket that first uses them): `user → media` (ticket 02) and `user → identity::profile` (ticket 01). `user/package-info.java` becomes `{shared, identity, identity::events, identity::profile, media}`. There is no cycle: `user → media → identity`, and `identity` depends on neither.
- **Events**, public records in `identity`'s root package, annotated `@NamedInterface("events")` like the existing ones:
  - `EmailChangeRequestedEvent(userId, pendingEmail, code, expiresAt)`. It carries the plaintext code, as ADR-0026 allows.
  - `UserEmailChangedEvent(userId, oldEmail, newEmail, changedAt)`.
  - `UserDisplayNameChangedEvent(userId, displayName, changedAt)`.
- **`notification`** listens to all three (it already reads `identity::events`):
  - `EmailChangeRequestedEvent`: sends the code email to the Pending email.
  - `UserEmailChangedEvent`: sends the change notice to `oldEmail`, and updates the Recipient's email.
  - `UserDisplayNameChangedEvent`: updates the Recipient's display name.
  - Each Recipient update sets only its own field, so redelivery is harmless. The two emails are Vietnamese, with HTML and plain-text parts, like the existing ones.
- **`media`** keeps its upload and confirm behaviour. Only the `ImageUrls` bean and the `marketplace.images.public-base-url` property moved out of it, into `platform` (`ImageUrlsConfiguration`, `ImageProperties`), so a module that never loads `media` still gets the bean (error-log 20261213-1445 and 20261213-1525).

### Email change rules
- **Start** (`POST /api/v1/me/email-change`), in order:
  1. Check the send limits.
  2. Check the password. Throw `IDENTITY_PASSWORD_NOT_SET` if there is none, `IDENTITY_LOGIN_LOCKED` if locked, and `IDENTITY_CURRENT_PASSWORD_INCORRECT` if it's wrong, which counts a failed attempt. This step is outside any transaction, as in change password, so the failed attempt is kept.
  3. Refuse a suspended User with `IDENTITY_ACCOUNT_SUSPENDED`, as sign-in does (`AuthService.ensureNotSuspended`), after the password check so a wrong password stays a wrong password.
  4. Normalise the address. If it equals the current email: `IDENTITY_EMAIL_UNCHANGED`. If another User has it: `IDENTITY_EMAIL_TAKEN`.
  5. Upsert the caller's one Pending email row with the address, a new code HMAC, `expires_at` and zero attempts. Publish `EmailChangeRequestedEvent`. Return 202 with no body (the 202 ADR: the work finishes in the mailbox after the response). The client reads the Pending email from `GET /api/v1/me`.
- **Prove** (`POST /api/v1/me/email-change/verify {code}`):
  1. With no row or an expired row: `IDENTITY_VERIFICATION_CODE_EXPIRED`. With a wrong code: increment attempts with a conditional update that carries its guard (unexpired, attempts under 5; ADR-0029) and return `IDENTITY_VERIFICATION_CODE_INVALID`. The fifth wrong attempt burns the row and itself returns `IDENTITY_VERIFICATION_CODE_EXPIRED`, as in Email verification. A row that is burned by a concurrent attempt returns `IDENTITY_VERIFICATION_CODE_EXPIRED` too.
  2. In one transaction: delete the row conditionally on its ID and `expires_at > now`. Set `email` to the Pending email and `email_verified_at` to now, and publish `UserEmailChangedEvent`.
  3. If the conditional delete changed nothing, another proof won. Re-read the User: if their email equals the Pending email that was read, return 200 with the User view. Otherwise return `IDENTITY_VERIFICATION_CODE_EXPIRED`.
  4. If the unique constraint on `email` fails, the transaction rolls back. Delete the Pending email row in a new transaction, then return 409 `IDENTITY_EMAIL_TAKEN`.
- The switch doesn't touch Sessions, refresh tokens, the password, the lockout or the Linked Google account.
- A Password reset and a Suspension each delete the caller's Pending email row in the same transaction as their own update.

### Schema
New `identity` migrations in `db/migration/identity/`, expand only:
- `users.avatar_image_id uuid NULL`, with the index `ix_users_avatar_image_id`. The foreign key to `images` that one schema now allows is not added: the Avatar's validity is checked through `media`, and a confirmed Image is never deleted, so the key would guard nothing (persistence.md#schemas-and-ownership allows but does not require it).
- `email_change_codes`. It mirrors `email_verification_codes`: `id`, `user_id` (unique, with a foreign key to `users` that cascades on delete, inside `identity`), `pending_email varchar(254) NOT NULL`, `code_hash`, `expires_at`, `attempts` (CHECK ≥ 0), `created_at` and `updated_at`. It is added to `identity`'s rows in persistence.md's table ownership map and to `TableOwnershipTest`.
- There are no phone, gender or date-of-birth columns. They were never created in the rebuild, so nothing is dropped.

### API contract

| Method and path | Module | Body | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/me/profile` | user | — | 200 Profile | — |
| `PUT /api/v1/me/profile` | user | `{ displayName }` | 200 Profile | 400 `VALIDATION_FAILED` |
| `PUT /api/v1/me/profile/avatar` | user | `{ imageId }` | 200 Profile | 400 `VALIDATION_FAILED`, 422 `MEDIA_IMAGE_NOT_USABLE` |
| `DELETE /api/v1/me/profile/avatar` | user | — | 204, also when there is no Avatar | — |
| `GET /api/v1/me` | identity | — | 200 User view | — |
| `POST /api/v1/me/email-change` | identity | `{ newEmail, currentPassword }` | 202, no body | 400 `VALIDATION_FAILED`, 409 `IDENTITY_EMAIL_TAKEN`, 422 `IDENTITY_EMAIL_UNCHANGED`, 422 `IDENTITY_CURRENT_PASSWORD_INCORRECT`, 422 `IDENTITY_PASSWORD_NOT_SET`, 423 `IDENTITY_LOGIN_LOCKED`, 429 `RATE_LIMITED` |
| `POST /api/v1/me/email-change/verify` | identity | `{ code }` | 200 User view | 409 `IDENTITY_EMAIL_TAKEN`, 422 `IDENTITY_VERIFICATION_CODE_INVALID`, 422 `IDENTITY_VERIFICATION_CODE_EXPIRED` |

- The **Profile** response is `{ displayName, avatar }`. `avatar` is `ImageResponse` or null. The email is not part of it (CONTEXT.md: Profile).
- The **User view** is `{ id, email, emailVerified, pendingEmail, roles, createdAt }`. `pendingEmail` is null when there is none or it has expired.
- `/me/profile` is a singleton, so it is singular, and starting an Email change is an action, so it is a `POST` named after it (api.md#url-space, api.md#methods-and-status-codes). This closes standards-review finding SPEC-10.
- The admin user detail gains `avatar`, in the same shape. The admin user list is unchanged.
- There is one new `IdentityErrorCode` value: `IDENTITY_EMAIL_UNCHANGED` (422). Every other code exists.
- There is no idempotency key. Setting the Avatar and the display name are naturally idempotent, a repeated Email change start only replaces the Pending email, and repeated proofs are handled by the rules above.
- The committed OpenAPI spec is regenerated in each ticket that changes the API.

### Configuration
- The code TTL and attempt limit reuse the existing Verification code properties.
- The send limits reuse the existing named limits in `platform`.
- There are no new properties.

## Testing Decisions

### What a good test is here
A test checks what a client or User can observe: the HTTP status and Problem Details `code`, the Profile and User view bodies, the emails captured for each address, and whether signing in, refreshing and Google sign-in still work afterwards. It reads the Verification code out of the captured email, the way a User would. It gets Images by uploading and Confirming them through `media`'s endpoints, never by inserting `images` rows. `IdentityDb` reads the database only for state a client can't observe, such as a cleared Pending email row or the stored hash.

### Seams
1. **HTTP API in the full app (main seam).** Tests use `@IntegrationTest` with MockMvc, the shared Postgres container, the MinIO Testcontainer and the recording `MailSender`, and wait for mail with Awaitility. This seam covers stories 1–23. `MediaApi.requireUsable` is exercised from outside through the Avatar endpoints, since this is its first real caller.
2. **`notification` module test.** `@ApplicationModuleTest` with Modulith `Scenario`, as `RecipientDirectoryModuleIT` does. It delivers each new event twice and checks the Recipient row (stories 24 and 25), which testing.md requires for every listener.
3. **Architecture tests.** `ModularityTest` for the declared edges and `IdentityBoundariesTest` for the `ProfileApi` caller rule.

Expiry uses the movable test clock. A test that exercises a limit lowers only that limit with `@TestPropertySource`.

### Modules tested and prior art
The tests cover `user`, `identity` and `notification`, with `media` used as a black box. The prior art:
- The address ITs in `user` for `/me` calls served by `user`, and the session ITs in `identity` for `/me` calls served by `identity`.
- The change-password and Login lockout ITs for the password check and its lockout, and for released-together concurrency.
- The email-verification ITs for codes taken from captured mail and for expiry on the test clock, and the verification send-limit ITs for the shared limits.
- The Google sign-in IT for signing in again with the same `sub`.
- The Password reset IT and `SuspensionRaceIT` for the paths that clear the Pending email.
- The admin user detail IT for the admin detail.
- `MediaApiIT` and the media ITs for uploading and Confirming a fixture. Their upload steps move into a `testsupport` helper if none exists yet.
- `IdentityBoundariesTest.rootPackageRuleBites` for a deliberate-violation test.

## Out of Scope

- **Phone, gender and date of birth on the Profile.** Rejected (first grilling, Q1): nothing in the rebuild reads them, and each is PII to mask. This amends ticket 07 of the backend rebuild.
- **Username.** Removed in ticket 07 of the backend rebuild.
- **A public User profile** (`GET /api/v1/users/{id}`). Removed in ticket 07. Reviews keep their own copy of the reviewer's display data (step 16).
- **Storing the Avatar in a table owned by `user`.** Rejected (Q6): it splits the User, needs a cross-module cascade approval, and makes the admin detail join across modules. See the Profile placement ADR.
- **`identity` checking the Image itself with a read-only join on `images`.** Rejected (Q3): it would copy `media`'s "confirmed and own" rule.
- **Returning the email, roles and Pending email in the Profile response.** Rejected (Q7): they belong to the User view in `identity`.
- **A body on the Email change start's 202.** Rejected (Q4): the 202 ADR says a 202 has no body.
- **Reading the Recipient's name and email from `users` at send time instead of copying them.** Rejected (Q5): it would change `notification`'s events-only design inside a profile feature.
- **A separate `email-change` feature folder.** Rejected (Q2): the roadmap, the Google sign-in spec and the email-verification spec all expect it here.
- **Switching the email at once and resetting it to unverified.** Rejected (first grilling, Q2): a mistyped address would leave the User unverified with a mailbox they can't reach.
- **An Email change without the password.** Rejected (first grilling, Q3): a stolen access token plus a Password reset would take over the account.
- **Cancelling a Pending email.** Rejected (first grilling, Q10): it lapses within 5 minutes, and a new request replaces it.
- **Ending Sessions on an Email change.** Rejected (first grilling, Q11): the password didn't change, and the change itself needed it.
- **Setting the Avatar in `PUT /api/v1/me/profile`.** Rejected (first grilling, Q4): it would need the absent-versus-null handling that legacy had.
- **`If-Match` or optimistic-lock conflicts on the Profile.** Rejected (first grilling, Q13): a Profile has one writer.
- **Cropping or a square-only rule for the Avatar.** Rejected in media-upload: the client crops, and an Image has no purpose.
- **Deleting the old Avatar Image.** Rejected in media-upload: a confirmed Image is never deleted.
- **An event for Avatar changes.** Rejected (first grilling, Q6): no module needs one yet.
- **Admin editing another User's Profile or email.** Not planned. Admin user management covers only Account status.
- **Demo Profiles and Avatars.** Owned by the demo seeder milestone.

## Issues

| # | Issue | Stories | Priority | Blocked by |
|---|---|---|---|---|
| 01 | [Profile and the caller's User](issues/01-profile-and-the-callers-user.md) | 1–4 | P1 | — |
| 02 | [Set, replace and remove the Avatar](issues/02-set-replace-remove-avatar.md) | 5–8 | P1 | 01 |
| 03 | [Start and prove an Email change, with its refusals](issues/03-email-change-and-refusals.md) | 10–16 | P1 | 01 |
| 04 | [Email change hardening: lifecycle, races, clearing and send limits](issues/04-email-change-hardening.md) | 17–19, 22, 23 | P2 | 03 |
| 05 | [After the switch: notice, Sessions and Google kept, Recipient directory](issues/05-after-the-switch-and-recipient-directory.md) | 20, 21, 24, 25 | P2 | 01, 03 |
| 06 | [Avatar in the admin user detail](issues/06-avatar-in-admin-user-detail.md) | 9 | P2 | 02 |

Issues 01–03 cover every P1 story before the P2 issues 04–06 (specs.md). After 01, issues 02 and 03 may be built in parallel. After 03, so may 04 and 05. Issue 06 needs only 02.

Google sign-in story 9 (a Google User who changes their email keeps signing in with the same `sub`) is owned by issue 05.

Every issue is done when the "Done means" list in `CLAUDE.md` holds.

## Further Notes

- Decisions made while writing this spec, which weren't asked in the grilling:
  - An Email change to the current address returns 422 `IDENTITY_EMAIL_UNCHANGED`.
  - The proof path says `verify`, keeping the word "Confirm" for `media`'s Image Confirm.
  - A losing concurrent proof returns the User view when the switch it raced already happened.
  - No foreign key from `users.avatar_image_id` to `images` (see Schema).
- This spec changes earlier documents, each amended in the same change:
  - Ticket 07 of the backend rebuild (already amended by the first version): phone, gender and date of birth dropped, and an Email change never resets verification.
  - The email-verification spec said "Email change in step 5 sets it back to NULL" (already amended by the first version).
  - architecture.md's `identity` and `user` rows, and the edge list.
- The Recipient directory applies each event's field as it arrives. Two quick display-name changes delivered out of order could leave the older name until the next change. This is accepted: the name is used only in greetings.
- Legacy `PUT /api/me` treated an omitted avatar field as "keep" and an explicit null as "remove". The separate Avatar endpoints remove that distinction.
