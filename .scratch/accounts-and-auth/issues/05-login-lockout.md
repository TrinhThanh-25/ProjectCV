# Login lockout

Status: ready-for-agent
Blocked by: 01
Spec: [Accounts and auth](../spec.md)

## What

After 5 consecutive wrong passwords, an account can't log in for 15 minutes.

## Acceptance criteria

- [ ] `identity.users` keeps a count of consecutive failed attempts and a locked-until time, added in a new migration.
- [ ] The 5th consecutive failure locks the account for a fixed 15 minutes. A successful login resets the count.
- [ ] While the account is locked, login returns 423 `USER_LOGIN_LOCKED` with `Retry-After` (the seconds left), even when the password is right.
- [ ] After the lock ends, the right password logs in and resets the count.
- [ ] An unknown email changes no counter and still returns 401 `USER_INVALID_CREDENTIALS` after a dummy hash.
- [ ] The failure-counting operation is exposed inside `user`, so change password (issue 04) can reuse it.
- [ ] Concurrent failed logins can't undercount: the increment is an atomic update ([concurrency.md](../../../docs/standards/concurrency.md)).
- [ ] `USER_LOGIN_LOCKED` is declared, and the OpenAPI spec is regenerated.
- [ ] Tests, using a fixed clock:
  - the lock happens on the 5th failure, not the 4th;
  - a success resets the count;
  - the lock expires;
  - a locked account rejects the right password.
