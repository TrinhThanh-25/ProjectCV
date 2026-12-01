# 05: Recipient directory

**What to build:** every registered User appears in `notification`'s Recipient directory, so later order emails know who to write to. Delivering the same registration twice leaves one entry.

**Blocked by:** 02 (Register sends a Verification code, and the User verifies it).

**Status:** ready-for-agent

Spec: [Email verification and password reset](../spec.md#recipient-directory)

- [x] A Flyway migration in `notification`'s own migration folder and schema creates the directory table: `user_id` (key), `email` and `display_name`.
- [x] A listener on `UserRegisteredEvent` upserts on `user_id`.
- [x] Tests:
  - a `notification` module test (`@ApplicationModuleTest` with the Modulith `Scenario`) delivers the same event twice and finds one row with its values. This is the first module test in the repo, so it sets the pattern;
  - registering through the API leads to a directory row.
