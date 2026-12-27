# 20261214-1529 — A redelivered registration put the old email back into the Recipient directory

- **Date/time found:** 2026-12-14 15:29 (+07:00)
- **Date/time resolved:** 2026-12-14 15:40 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** notification / Recipient directory
- **Related issue / spec:** `.scratch/profile-and-avatar/issues/05-after-the-switch-and-recipient-directory.md` (story 25: a repeated delivery leaves the directory unchanged)
- **Related commits:**
  - Introduced by: `6d61f0c` feat(identity): notice the old address after an Email change and keep the Recipient directory current (the change events made the stale overwrite reachable; the upsert itself dates from the directory's birth)
  - Fixed by: `da89817` fix(notification): keep a redelivered registration from reverting the Recipient directory
- **Related branch / PR:** `feat/profile-and-avatar`

## What occurred
Found while answering a question about the timestamp the registration listener passes. `UserRegisteredEvent` is delivered at least once. Its upsert overwrites `email` and `display_name` on conflict. So if a registration is redelivered after an Email change or a rename was applied, the directory goes back to the values from registration. Reproduced with a new module test.

```text
[ERROR] RecipientDirectoryModuleIT.registrationRedeliveredAfterChangesKeepsTheirValues:207
Expecting map:
  ["email"="user-1e33…@example.com" (expected: "user-a669…@example.com")]
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** `./mvnw -Dit.test=RecipientDirectoryModuleIT verify`: `registrationRedeliveredAfterChangesKeepsTheirValues` fails. The row holds the old email after the redelivery.
- **Stack trace:** see above
- **Database state:** `recipients` row for the User: `email` = the address from before the Email change
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The upsert in `RecipientRepository.upsert` was written when registration was the only event `notification` read. Overwriting on conflict was then harmless: the same event gave the same values. Once `UserEmailChangedEvent` and `UserDisplayNameChangedEvent` began to update the row, a late registration became a stale write that wins. `laterDeliveryUpdatesTheEntry` pinned the overwrite as intended behaviour.

## Risks it brings
Verification codes, Reset links and later order emails would go to an address the User no longer controls, which is a security and privacy risk. It needs a redelivery that arrives after a later change: rare (a crash between the listener's commit and the publication's completion, then a resubmission), but the impact is high.

## How we solved it
Registration now only creates the row: `upsert` became `insertIfAbsent` with `on conflict (user_id) do nothing`, and only the change events update it. We rejected comparing event timestamps (last-writer-wins on `registeredAt` against the change events' times), because it needs a version column for a row that already has one writer per field.

`laterDeliveryUpdatesTheEntry` asserted the old overwrite. With the user's approval, it was corrected to `laterRegistrationDoesNotOverwriteTheEntry`, which keeps the same steps and expects the first registration's values to stay (testing.md#test-integrity). `registrationRedeliveredAfterChangesKeepsTheirValues` now guards the bug.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/notification/internal/repository/RecipientRepository.java
insert into recipients (user_id, email, display_name, created_at, updated_at)
values (:userId, :email, :displayName, :now, :now)
on conflict (user_id) do update
set email = excluded.email, display_name = excluded.display_name, updated_at = excluded.updated_at
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/notification/internal/repository/RecipientRepository.java
insert into recipients (user_id, email, display_name, created_at, updated_at)
values (:userId, :email, :displayName, :now, :now)
on conflict (user_id) do nothing
```

## Prevention / lessons
A projection fed by several events needs every listener checked against every later event. A redelivered creating event must never overwrite fields that other events own.

## Verification
`./mvnw -Dit.test='RecipientDirectory*IT' verify`: 7 tests green, including the new one, which failed before the fix. Then the full `./mvnw verify`.
