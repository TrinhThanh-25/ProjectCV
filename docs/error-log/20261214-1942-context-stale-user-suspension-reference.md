# CONTEXT.md still says Suspension alone is for a User

- **Date/time found:** 2026-12-14 19:42 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** identity, shop / CONTEXT.md
- **Found by:** code-review Standards axis on `feat/seller-shop` (`7c96faa...HEAD`)
- **Fixed by:** `ba394d7` fix(identity): keep Account status, remove only suspend and reinstate

## What
`bce3e37` removed User suspension from the glossary, but the avoid column of the **Shop suspension** row (CONTEXT.md:32) still reads "Suspension (alone, which is for a User)". That points to a term that no longer exists.

## Root cause
The removal searched for the term's own row, not for references to it in other rows.

## Fix
User Suspension is a term again: the Account status was restored (see the entry on the deleted migration), so the avoid text is correct as it stands. CONTEXT.md's **Account status** row now says the suspend and reinstate endpoints wait for the admin features, and the **Pending email** row no longer claims that a Suspension clears it.

## Lesson
When removing a glossary term, `grep -i` CONTEXT.md for the term. Every hit is a candidate edit.
