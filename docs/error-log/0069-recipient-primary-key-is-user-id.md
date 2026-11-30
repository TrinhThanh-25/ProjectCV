# 0069 — notification.recipient uses user_id as its primary key and has no id column

- **Date/time found:** 2026-12-01 13:10 (+07:00)
- **Date/time resolved:** n/a (open)
- **Status:** open
- **Severity:** low
- **Module / feature:** notification / Recipient directory
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/05-recipient-directory.md`
- **Related commits:**
  - Introduced by: `8dec544` feat(notification): keep a Recipient directory of registered Users
  - Fixed by: n/a (open)
- **Related branch / PR:** fix/email-verification-review

## What occurred
The `recipient` table's primary key is `user_id`. Found by the two-axis code review (Standards and Spec sub-agents) of the email-verification-and-reset commits `d286d1e`..`c9785df`.

```text
persistence.md, Names: The primary key is `id`.
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** Review only.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

## Root cause
The table is a one-row-per-User projection, and the natural key was used as the primary key.

## Risks it brings
Low: a naming and consistency breach; no runtime effect.

## How we solved it
Not fixed yet. Options: (a) add a UUIDv7 `id` primary key and keep a unique `user_id`, through an expand/contract migration; (b) record an exception for projection tables keyed by another module's ID in an ADR. The choice belongs to the user.

## Code before
```java
-- file: db/migration/notification/V2026_12_01_1400__create_recipient.sql
CONSTRAINT pk_recipient_user_id PRIMARY KEY (user_id)
```

## Code after
```java
// not fixed yet
```

## Prevention / lessons
Projection tables get an explicit key decision in their ticket.

## Verification
Pending the fix.
