# ADR (draft): An action whose result is not known when it answers returns 202

- Status: Accepted
- Date: 2026-12-05
- Amends: the status-code rules in api.md#methods-and-status-codes (no earlier ADR).

## Context
api.md says an action with no result returns 204. `POST /api/v1/auth/password-reset/request` returns 202 instead: the Reset link is emailed after the response, and the answer must be the same whether or not the email is registered, so a caller cannot learn which emails exist. The user-module review (U3) found the code and the rule disagreeing.

## Decision
- An action whose work finishes after the response, or whose answer must not reveal what the server did, returns **202 with no body**. The Reset link request is the first case.
- An action that has completed and has no result still returns 204.

## Rejected alternatives
- **204 for the Reset link request:** says "done", which is untrue for an emailed link, and reads as a statement about the account.
- **A per-endpoint exception list in api.md:** the same reason will apply to the next async action (an Email change request), so a rule is better than a list.

## Consequences
- api.md gets the 202 rule. The Reset link request keeps its status, and no code changes.
- A 202 gives no way to poll the result. An action that needs one returns the resource it created, and a 201, instead.
