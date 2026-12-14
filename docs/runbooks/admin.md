# Runbook: Admins

Operator procedures for the `ADMIN` role. The rules are in [security.md](../standards/security.md#authorization).

## Grant an Admin

1. Add the email to `marketplace.admin.bootstrap-emails` in the environment's configuration.
2. Restart the application. The User is granted `ADMIN` at startup if they are `ACTIVE` with a verified email, otherwise when they complete Email verification or a Password reset.

## Remove an Admin

Removing an email from `marketplace.admin.bootstrap-emails` keeps the role. To remove it:

1. Remove the email from `marketplace.admin.bootstrap-emails`, so a later restart doesn't grant it again.
2. Delete the role row:

   ```sql
   DELETE FROM identity.user_roles WHERE user_id = :userId AND role = 'ADMIN';
   ```
3. There is no way to suspend a User yet ([the draft ADR](../adr/draft-user-suspension-removed-until-the-admin-features.md)); to cut their access, revoke their Sessions by hand.
4. Their access token keeps the `ADMIN` claim until it expires, at most 15 minutes.
