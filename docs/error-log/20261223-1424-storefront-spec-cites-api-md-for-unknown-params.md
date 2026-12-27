# The storefront-browse spec cites api.md for a rule api.md does not have

- **Date/time found:** 2026-12-23 14:24 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** storefront / storefront-browse
- **Found by:** ticket-review of `.scratch/storefront-browse`, confirmed by searching api.md and the code
- **Fixed by:** `4923203` docs: plan storefront-browse with its spec, tickets and ADRs

## What
`.scratch/storefront-browse/spec.md`, API contract, says "Unknown query parameters → 400, as for every list (api.md)". api.md has no such rule (its only line on unknown input is that unknown body properties are ignored), and no code rejects unknown query parameters today. Story 15 is a real requirement (grilling Q6, from legacy), but the citation is false and no ticket says how it is built.

## Root cause
The legacy behaviour was taken for a standard while the spec was written.

## Fix
Not fixed yet. Remove the citation and give ticket 05 the mechanism. Whether the rule applies only to the storefront list or becomes an api.md rule for every list is the user's call.

## Lesson
Check every "(standard)" citation against the standard's text before the spec is called ready.

## Update 2026-12-23
The citation is removed. The rule is the storefront list's own (Q6), and ticket 05 says how it is built: the controller checks parameter names against the list's whitelist.
