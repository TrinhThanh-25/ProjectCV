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
3. If the person must also lose access as a User, suspend them through the admin API. An Admin can't be suspended, so this works only after step 2.
4. Their access token keeps the `ADMIN` claim until it expires, at most 15 minutes.
