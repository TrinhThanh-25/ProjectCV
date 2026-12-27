# 0015 — A notification service read FrontendProperties from `config` and broke the layer rule

- **Date/time found:** 2026-12-01 08:10 (+07:00)
- **Date/time resolved:** 2026-12-01 08:20 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** notification / Reset link email
- **Related issue / spec:** `.scratch/email-verification-and-reset/issues/04-password-reset.md`
- **Related commits:**
  - Introduced by: none (found before the commit, in the first `./mvnw verify` of ticket 04)
  - Fixed by: the ticket 04 commit (`feat(user): reset a password with a Reset link`)
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
The first full `./mvnw verify` of the Password reset ticket failed in `ArchitectureRulesTest`. `PasswordResetEmailService` (layer `service`) took `FrontendProperties` (layer `config`) to build the Reset link, and `service` may not depend on `config` (architecture.md#module-structure). The two new ITs were green; only the architecture test caught it.

```text
ArchitectureRulesTest.modulePackagesFollowTheLayeredStructure
Rule 'Module internals follow the layer table in architecture.md#module-structure' was violated (3 times):
Constructor <...notification.internal.service.PasswordResetEmailService.<init>(..., ...config.FrontendProperties, ...)> has parameter of type <...config.FrontendProperties>
Method <...PasswordResetEmailService.on(PasswordResetRequestedEvent)> calls method <...FrontendProperties.baseUrl()>
```

## Evidence
- **Failing test or command:** `./mvnw verify`: `Tests run: 197, Failures: 1`, the rule above.
- **Database state / request / response:** n/a

## Root cause
The trigger was reading the frontend base URL straight from the properties record. The cause was not following the pattern `user` already uses: a class in `service` (`VerificationCodes`) holds the value, and a `config` class builds it from the properties.

## Risks it brings
Low. Behaviour was correct. Left unfixed it would have weakened the layer rule and the gate would have stayed red.

## How we solved it
Added `ResetLinks` in `notification.internal.service`, which builds the link from a base URL it is given. `MailConfiguration` (layer `config`) creates it from `FrontendProperties`. The service depends only on `ResetLinks`. The Reset link content is asserted in `PasswordResetIT.emailContent`.

## Code before
```java
// file: notification/internal/service/PasswordResetEmailService.java
String link = frontend.baseUrl() + "/reset-password?token=" + event.token();
```

## Code after
```java
// file: notification/internal/service/PasswordResetEmailService.java
String link = links.linkFor(event.token());
// file: notification/internal/config/MailConfiguration.java
@Bean ResetLinks resetLinks(FrontendProperties frontend) { return new ResetLinks(frontend.baseUrl()); }
```

## Prevention / lessons
Anything a `service` needs from configuration arrives as a bean made in `config`, as `VerificationCodes` does. Run `./mvnw test` (it includes the architecture test) after adding a class, not only the new ITs.

## Verification
`./mvnw verify` green after the change (see the ticket 04 commit).
