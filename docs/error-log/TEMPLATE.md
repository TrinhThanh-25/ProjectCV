# <NNNN> — <Short error title>

- **Date/time found:** <YYYY-MM-DD HH:MM (+07:00)>
- **Date/time resolved:** <YYYY-MM-DD HH:MM (+07:00)>
- **Status:** open | resolved | workaround
- **Severity:** low | medium | high | critical
- **Module / feature:** <e.g. user / login, platform / auth plumbing>
- **Related issue / spec:** <`.scratch/<feature>/issues/NN-slug.md` or none>
- **Related commits:**
  - Introduced by: `<sha>` <subject>
  - Fixed by: `<sha>` <subject>
- **Related branch / PR:** <branch or PR link>

## What occurred
<Symptom as seen: failing command, test name, HTTP status, behaviour. Say how it was noticed and how to reproduce it.>

```text
<exact error message / stack trace (trim noise, keep the key lines; no secrets or personal data)>
```

## Evidence
<Raw proof the error happened, captured before the fix. Redact secrets and personal data.>

- **Logs:** <application / test / build log lines with timestamps, request or correlation id>
- **Failing test or command:** <test class and method, or the command run, with its output>
- **Stack trace:** <key frames, or "see above">
- **Database state:** <query run and rows returned, migration version, or "n/a">
- **Request / response:** <HTTP method, path, status, body, or "n/a">
- **Screenshots / files:** <path under `docs/error-log/evidence/NNNN/`, or "n/a">

```text
<paste the most telling log or output excerpt here>
```

## Root cause
<Why it happened. Distinguish the trigger from the underlying cause.>

## Risks it brings
<What could go wrong if unfixed or if it recurs: security, data loss or corruption, money, availability, wrong results, hidden test gaps. State likelihood and impact.>

## How we solved it
<Steps taken, alternatives rejected and why, and the test that now guards against it.>

## Code before
```java
// file: path/to/File.java
```

## Code after
```java
// file: path/to/File.java
```

## Prevention / lessons
<What to do differently: a test, a rule in `docs/standards/`, an ADR, a check. Link the ADR or standard if one was changed.>

## Verification
<Commands run and their result, e.g. `./mvnw -Dtest=FooTest test` green; `./mvnw verify` green.>
