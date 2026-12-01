# 0048 — Media tickets 04-08 still say `ready-for-agent` with unchecked boxes

- **Date/time found:** 2026-12-01 19:10 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** media / issue tracker
- **Related issue / spec:** `.scratch/media-upload/issues/04..08`
- **Related commits:**
  - Introduced by: `3e7753f`..`3bb875e` (tickets implemented without updating their files)
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The Spec review found that the code for tickets 04-08 is committed, but the ticket files were never updated. Only 03 is ticked.

Found by the `code-review` skill (media-upload, `d6ae9e1...HEAD`).

```text
.scratch/media-upload/issues/05-media-api-require-usable.md:7  **Status:** ready-for-agent
... (06, 07, 08 likewise, all boxes `- [ ]`)
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** n/a (found in review)
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

`grep -n Status .scratch/media-upload/issues/0[4-8]*.md`

## Root cause
The implementation flow committed code without closing the ticket.

## Risks it brings
Low. The tracker shows done work as open, and an agent could pick a ticket up and redo it.

## How we solved it
Not fixed. Proposed fix: tick the boxes that are met, set the status to done, and leave unmet boxes (see 0040, 0045) unticked with a note.

## Code before
```java
**Status:** ready-for-agent
```

## Code after
```java
**Status:** done   // proposed
```

## Prevention / lessons
Close the ticket in the same commit as the code.

## Verification
Not yet verified: open.
