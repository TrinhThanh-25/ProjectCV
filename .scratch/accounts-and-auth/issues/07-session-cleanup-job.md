# Session cleanup job

Status: ready-for-agent
Blocked by: 01
Spec: [Accounts and auth](../spec.md)

## What

A daily job deletes Sessions that can no longer be used, so the sessions list and the token tables stay small.

## Acceptance criteria

- [ ] It's a scheduled job in `user`, runs daily, and is guarded by ShedLock ([concurrency.md](../../../docs/standards/concurrency.md)).
- [ ] It deletes Sessions whose expiry has passed, and Sessions revoked more than 30 days ago, along with their refresh tokens.
- [ ] It doesn't delete a Session revoked less than 30 days ago, because reuse detection still needs its tokens.
- [ ] Tests, using a fixed clock:
  - an expired Session is deleted;
  - a Session revoked 29 days ago is kept and one revoked 31 days ago is deleted;
  - an active Session is kept.
