# ADR-0011: Self-service seller registration

- Status: Accepted
- Date: 2026-11-29
- Changes: the role-granting rule recorded during the interview ("a user gains `SELLER` once an admin approves their shop")

## Context
A user needs the `SELLER` role before they can run a shop. The interview had tied the grant to an admin approving the shop, which would have made `shop` call into `user` or publish an event for it.

## Decision
- Any authenticated user can call a seller registration API and is granted `SELLER` immediately.
- The API belongs to the `user` module, which owns roles.
- `shop` gains no dependency on `user`.
- Rules: [security.md](../standards/security.md#authorization).

## Rejected alternatives
- **Role granted on admin approval of the shop:** an approval workflow and a cross-module dependency, with no benefit at demo scale.
