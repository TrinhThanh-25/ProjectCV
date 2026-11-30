# 06: Login lockout

**What to build:** After 5 wrong passwords in a row, an account can't log in for 15 minutes, even with the right password. The User is told how long to wait. A correct password resets the count.

**Blocked by:** 03 (Login)

**Status:** ready-for-agent

Spec: [Accounts and auth](../spec.md), stories 39–42, 44 and 45, decisions 9 and 21.

- [ ] A new expand-only migration adds to each User a count of consecutive failed attempts and a locked-until time.
- [ ] The 5th consecutive failure locks the account for a fixed 15 minutes. Locking also resets the count, so a single failure after the lock ends doesn't lock it again.
- [ ] While the account is locked, login returns 423 `USER_LOGIN_LOCKED` with `Retry-After` (the seconds left, at least 1), even when the password is right. Attempts during the lock aren't counted.
- [ ] A successful login resets the count and clears a lock that has run out.
- [ ] An unknown email changes no counter and still returns 401 `USER_INVALID_CREDENTIALS`.
- [ ] A failed attempt is counted in its own transaction, so the count survives the error that follows. The increment and the lock are atomic updates, so failures sent at the same moment can't undercount ([concurrency.md](../../../docs/standards/concurrency.md)).
- [ ] The Sessions the User already has keep working while the account is locked.
- [ ] Ticket 07 can reuse the operations that check the lock and record a failure.
- [ ] `USER_LOGIN_LOCKED` is declared, and the OpenAPI spec is regenerated.
- [ ] Tests, through the HTTP API with a fixed clock:
  - four failures don't lock the account, and the fifth does;
  - a success resets the count;
  - the lock ends, and the right password then logs in;
  - an unknown email changes no counter;
  - five failures sent at the same moment still lock the account.
