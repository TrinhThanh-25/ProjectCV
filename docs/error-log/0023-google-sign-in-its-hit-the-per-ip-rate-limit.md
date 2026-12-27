# 0023 — Google sign-in ITs got 429 once the per-IP limit existed

- **Date/time found:** 2026-12-01 13:30 (+07:00)
- **Date/time resolved:** 2026-12-01 13:37 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / Google sign-in rate limit
- **Related issue / spec:** `.scratch/google-sign-in/` (issue 04, rate limit); found while verifying `.scratch/admin-user-management/issues/04-user-detail.md`
- **Related commits:**
  - Introduced by: the Google `google-ip` limit (20 requests per minute), in the working tree while ticket 4 was verified
  - Fixed by: `a8ab301` feat(user): rate-limit Google sign-in per IP (sets `google-ip` to 100000 in `application-test.yml`)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
`./mvnw verify` failed on `GoogleSignInIT` (13 of 26 tests) and `GoogleLinkExistingUserIT` (9 of 11) with status 429 instead of 200. `GoogleSignInIT` also failed when run alone (10 of 26). It was noticed while verifying ticket 4 (user detail), whose code does not touch Google sign-in. I first blamed uncommitted rate-limit edits, then found they were committed as `a8ab301` before the re-run.

```text
java.lang.AssertionError: Status expected:<200> but was:<429>
	at ...GoogleSignInIT.signIn(GoogleSignInIT.java:67)
```

## Evidence
- **Logs:** `/tmp/claude-1000/verify.log` (first run), `/tmp/claude-1000/verify2.log` (green run).
- **Failing test or command:** `./mvnw clean verify` failed in failsafe; `./mvnw -Dit.test=GoogleSignInIT verify` gave `Tests run: 26, Failures: 10`.
- **Stack trace:** see above.
- **Database state:** n/a
- **Request / response:** `POST /api/v1/auth/google` answered 429; all MockMvc calls share one remote address.
- **Screenshots / files:** n/a

```text
[ERROR] Tests run: 26, Failures: 13 ... in GoogleSignInIT
[ERROR] Tests run: 11, Failures: 9 ... in GoogleLinkExistingUserIT
```

## Root cause
Trigger: the `google-ip` limit (20 per minute per IP) was checked in a build whose test profile did not yet raise it. Cause: every MockMvc request comes from one address, so classes that make more than 20 Google calls in a minute exhaust the bucket, and the buckets live as long as the cached application context.

## Risks it brings
Low. A red full gate hides real failures and makes an unrelated change look broken. I also misattributed the cause in my first report. Likelihood: recurs for any new limit that the test profile does not raise.

## How we solved it
Re-ran at HEAD after `a8ab301`, which sets `marketplace.rate-limit.limits.google-ip.requests` to 100000 in `src/test/resources/application-test.yml`. `GoogleRateLimitIT` overrides it to 2 with `@TestPropertySource` and uses its own client address per test. Rejected: changing the production limit or the tests' request counts.

## Code before
```yaml
# file: src/test/resources/application-test.yml
# no google-ip entry: the production 20/min applied
```

## Code after
```yaml
# file: src/test/resources/application-test.yml
google-ip: {requests: 100000, per: 1m}
```

## Prevention / lessons
- A new rate limit ships with its test-profile override in the same commit as the limit.
- Before blaming other work for a red gate, run `git status` and `git log` again: the tree can change between runs.

## Verification
`./mvnw verify` at HEAD: BUILD SUCCESS, 276 integration tests, 0 failures.
