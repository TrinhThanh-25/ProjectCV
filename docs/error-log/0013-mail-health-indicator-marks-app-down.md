# 0013 — Adding the mail starter made `/actuator/health` answer 503

- **Date/time found:** 2026-12-01 03:25 (+07:00)
- **Date/time resolved:** 2026-12-01 03:35 (+07:00)
- **Status:** resolved
- **Severity:** medium
- **Module / feature:** notification / Verification code email
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/02-register-sends-verification-code.md`
- **Related commits:**
  - Introduced by: uncommitted work (the `spring-boot-starter-mail` dependency)
  - Fixed by: the commit that adds `management.health.mail.enabled: false`
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
After `spring-boot-starter-mail` was added and a `JavaMailSender` bean existed, the full `./mvnw verify` failed in `ManagementEndpointsIT.healthIsOpen`: `/actuator/health` returned 503 instead of 200. Spring Boot registers a mail health indicator for any `JavaMailSender` with a host, and it reports DOWN when the SMTP server cannot be reached. The 140 other tests passed, so only the full run showed it.

```text
ManagementEndpointsIT.healthIsOpen:41
expected: 200
 but was: 503
```

## Evidence
- **Failing command:** `./mvnw verify`, `Tests run: 140, Failures: 1`.
- **Request / response:** `GET :<management port>/actuator/health` returned 503. The same request returned 200 before the mail dependency.

## Root cause
The trigger was the new dependency. The underlying cause is that an SMTP outage counted toward the application's own health. Production's deploy health gate (delivery.md) rolls a release back when health fails, so a mail provider outage would have rolled back a good release. The app does not need SMTP to be up: a send that fails leaves its event publication incomplete and it is tried again (ADR-0026).

## Risks it brings
Availability. A mail outage, or an unset SMTP host in an environment, would mark the app DOWN and fail the deploy gate. Likelihood is moderate, impact is a blocked or reverted release.

## How we solved it
Set `management.health.mail.enabled: false` in `application.yml`, with a comment. Rejected: giving the test sender a fake host, which would only hide the production risk. The existing `healthIsOpen` test guards it.

## Code before
```yaml
# application.yml: no mail setting, so the mail health indicator ran
```

## Code after
```yaml
management:
  health:
    mail:
      enabled: false
```

## Prevention / lessons
When a new starter arrives, run the whole suite and read what it adds to health. Do not let an external system we retry against decide readiness.

## Verification
`./mvnw verify`: 140 tests, BUILD SUCCESS.
