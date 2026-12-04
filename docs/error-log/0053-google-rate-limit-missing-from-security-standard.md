# 0053 — security.md and ADR-0028 do not describe Google sign-in's rate limit

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** —
- **Status:** open
- **Severity:** low
- **Module / feature:** user / Google sign-in (rate limit), docs
- **Related issue / spec:** `.scratch/google-sign-in/issues/04-rate-limit-and-key-outage.md`; spec decision 13
- **Related commits:**
  - Introduced by: `a8ab301` feat(user): rate-limit Google sign-in per IP
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Found by the Standards axis of the `code-review` skill. `a8ab301` adds the `google-ip` limit (20 requests per minute, per IP only). The standard's list of rate-limited endpoints does not mention Google sign-in. ADR-0028 says the endpoint shares rate limiting with login, but login is limited per IP and per account, while Google sign-in is limited per IP only, as spec decision 13 chose.

```text
security.md:68  Application rate limits: … per IP and per account, on login, register, password reset, refresh, …
ADR-0028:31     The Google endpoint shares the token response, cookie handling, Session creation and rate limiting with login.
application.yml google-ip: {requests: 20, per: 1m}  (no per-account limit)
```

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none. `GoogleRateLimitIT` covers the per-IP limit as built.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
grep -n "google" docs/standards/security.md → only the login-method lines 35-37, none in the rate-limit section
```

## Root cause
The ticket followed the spec's decision, but the standard and the ADR were not updated in the same change. CLAUDE.md requires a change to a standard to come with an ADR, and a decision that narrows an ADR to be recorded.

## Risks it brings
The documentation drifts from the code. A reviewer reading security.md would expect a per-account Google limit and might add one, or might miss that the Google endpoint is limited at all. No runtime risk.

## How we solved it
Not solved yet. Add Google sign-in (per IP only, with the reason from spec decision 13) to security.md's rate-limit section. Correct ADR-0028's line with a superseding ADR, or an amendment if the repo allows one for wording.

## Code before
```text
security.md:68 — no Google sign-in
```

## Code after
```text
pending
```

## Prevention / lessons
When a ticket implements a spec decision that differs from what a standard or ADR says, update that document in the same commit.

## Verification
Pending: review of the doc change.
