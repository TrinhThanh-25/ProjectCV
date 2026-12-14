# Addresses

Status: living (specs.md#lifecycle). Tickets 02–05 are done. Ticket 01 stays open until the `Location` header removal (commit 7f8fb33 on `claude/fix-user-module-review-262f09`) is merged; then it is done and the spec freezes.
Agreed with the user (2026-11-30) over three rounds of grilling (Q1–Q12). Every recommendation was accepted. The test seams were confirmed separately.
Roadmap: step 10 of [the backend rebuild roadmap](../backend-rebuild/spec.md#6-implementation-order-and-feature-folders). It settles the "default address rules" item.
Blocked by: [Accounts and auth](../accounts-and-auth/spec.md), for sign-in and `/api/v1/me/**`.
Rules: [security.md](../../docs/standards/security.md), [api.md](../../docs/standards/api.md), [persistence.md](../../docs/standards/persistence.md). Terms: [CONTEXT.md](../../CONTEXT.md) (**Address**, **Default address**).

## Problem Statement

A User can sign in but has nowhere to keep the places they want their purchases sent. Checkout (step 11) must copy a recipient name, phone and address onto each Order. Without a saved Address, the Buyer would have to type the address at every checkout, and checkout would have nothing to preselect.

## Solution

Each User keeps up to 10 Addresses under `/api/v1/me/addresses`. Each Address has a recipient name, a phone number and one free-text address line. Exactly one Address is the Default address whenever the User has any. The first Address becomes the default. Choosing another replaces it. Deleting the default passes the role to the newest remaining Address. `user` exposes a lookup so that checkout can copy an Address onto an Order. After that, editing or deleting the Address never changes a placed Order.

## User Stories

1. As a User, I want to save an Address with a recipient name, phone and address line, so that I don't retype it at checkout.
2. As a User, I want my first Address to become my Default address automatically, so that checkout always has something to preselect.
3. As a User, I want to list my Addresses with the default first, so that I can find the one checkout will use.
4. As a User, I want to see one Address, so that the app can open it in an edit form.
5. As a User, I want to edit an Address, so that I can fix a typo or a new phone number.
6. As a User, I want to delete an Address I no longer use, so that my list stays short.
7. As a User who deletes my Default address, I want my newest remaining Address to become the default, so that I'm never left without one.
8. As a User, I want a clear error when my input is invalid (blank name, malformed phone, a line that's too short), so that I can correct it.
9. As a User, I want a clear error when I already have 10 Addresses, so that I know to delete one first.
10. As a User, I want another User's Addresses to be invisible to me, and mine to them, so that my home address stays private.
11. As a User, I want to make any of my Addresses the default, so that checkout preselects the one I use most.
12. As a User, I want to mark a new Address as the default when I create it, so that I don't need a second step.
13. As a User, I want making the current default the default again to simply succeed, so that a double tap does no harm.
14. As a developer of checkout, I want to fetch one of a User's Addresses by ID, so that I can copy it onto the Orders.
15. As an operator, I want address lines never logged and phone numbers masked, so that a log leak doesn't expose where people live.

### Priorities and independent tests

Per [specs.md](../../docs/standards/specs.md#user-stories). A row covers the stories it lists. Each row is checked alone, without the lower-priority rows built.

| Stories | Priority | Independent test |
|---|---|---|
| 1–6 | P1 | Create two Addresses, list them, then get, edit and delete one. Check the response bodies, that the first created is `isDefault`, and the list order. |
| 7 | P1 | Create three Addresses, delete the default, and check that the newest remaining one is now the default. |
| 8, 9 | P1 | Send each invalid field and an eleventh create, then check 400 `VALIDATION_FAILED` and 422 `USER_ADDRESS_LIMIT_REACHED`. |
| 10, 15 | P1 | User B gets, edits, deletes and makes default User A's Address, and every call returns 404. A log capture of a create and an edit holds no address line and no full phone number. |
| 11–13 | P2 | Create two Addresses, `POST …/{id}/make-default` on the second (twice), and check that exactly one default remains. Then create with `isDefault: true` and check it took over. |
| 14 | P2 | Call `AddressApi.find` for the owner (present), another User (empty) and an unknown ID (empty). |

## Non-Functional Requirements

| Area | Requirement | Tested by |
|---|---|---|
| Security | Every endpoint needs authentication. Another User's Address returns 404, never 403, on every method. | API tests, one negative test per endpoint (story 10). |
| Security | Responses never include another User's data, timestamps or the owner's user ID. | Response-shape assertions in the API tests. |
| Limits | At most 10 Addresses per User. The eleventh create returns 422 `USER_ADDRESS_LIMIT_REACHED`, including when creates race. | API test, plus a concurrency IT with twelve parallel creates at 9 Addresses. |
| Limits | Recipient name 1–100, phone `^0[0-9]{9}$`, line 12–255 characters, all after trimming. | API tests on each boundary. |
| Limits | No rate limit beyond the cap. | none |
| Concurrency | A User with any Address has exactly one Default address, even under concurrent writes. The database enforces at most one (partial unique index), and the service enforces at least one. | Concurrency IT: two parallel make-default calls leave one default. A DB test shows a second default row is rejected. |
| Concurrency | Edits are last-write-wins. The client sends no `version`. | none (stated so it isn't added by accident) |
| Performance | none: the cap bounds every query to 10 rows. | none |
| Retention | Deleting an Address is a hard delete. Orders keep their own copy. | Repository IT: the row is gone after delete. |
| Observability | Address lines are never logged. Phone numbers are masked (security.md). | Log-capture test (story 15). |

## Implementation Decisions

### Modules
- Only `user` changes, plus the `AddressId` type, now in the `user` module (identity-module ticket 04, which also extracted the module). No events. `order → user` already exists for checkout's lookup.
- `user` gains a public `AddressApi` with `find(UserId, AddressId)` (`AddressId` in the `user` root package), which returns an optional copy record (`recipientName`, `phone`, `line`). An unknown ID or another User's Address comes back empty. Checkout (step 11) decides what an empty result means for it.

### Address rules
- Fields: `recipientName`, `phone`, `line`, each trimmed before it's checked and stored. The phone is stored exactly as validated. The server doesn't strip spaces.
- **Default address:**
  - The first Address a User creates is the default, whatever `isDefault` says.
  - `isDefault: true` on create makes the new Address the default and clears the old one. `false` or absent leaves the default where it is, except for the first Address.
  - `POST /api/v1/me/addresses/{id}/make-default` makes that Address the default. It's idempotent and returns 204. It is a `POST` sub-resource named after the action (api.md#url-space).
  - The default can't be unset directly. The edit body has no `isDefault`.
  - Deleting the default promotes the remaining Address with the latest `created_at`, ties broken by the higher ID (UUIDv7). Deleting the last Address leaves the User with none.
- **Serialising writes:** create, make-default, edit and delete lock the owning User's row (`SELECT … FOR UPDATE` on `users`, through `identity`'s `UserLockApi`) before counting or moving the default. That keeps the cap of 10 and the single default correct under concurrency. Edit takes the lock only so that it never meets a make-default on the same row and fails the `@Version` check. The partial unique index is the backstop: `AddressService` maps a violation to 409 `USER_ADDRESS_DEFAULT_CONFLICT` (concurrency.md: a unique violation maps to a domain error), without logging the database's message.

### Schema
- A new `user` migration creates table `addresses`.
  - Columns: `id uuid` PK, `user_id uuid NOT NULL` FK to `users` with `ON DELETE CASCADE`, as every other child table of `users`, `recipient_name varchar(100)`, `phone varchar(10)`, `line varchar(255)`, `is_default boolean NOT NULL`, and the aggregate-root auditing columns and `version` (persistence.md).
  - CHECK constraints mirror the length and phone rules.
  - A partial unique index on `(user_id) WHERE is_default`.
  - An index on `user_id` for the list.
- Expand-only: nothing else reads the table.

### API contract

| Method and path | Body | Success | Errors |
|---|---|---|---|
| `GET /api/v1/me/addresses` | — | 200, array, default first, then newest created first. Unpaged: the cap bounds it. | 401 |
| `POST /api/v1/me/addresses` | `recipientName`, `phone`, `line`, optional `isDefault` | 201 with the Address (no `Location` header, api.md#methods-and-status-codes) | 400 `VALIDATION_FAILED`, 422 `USER_ADDRESS_LIMIT_REACHED` |
| `GET /api/v1/me/addresses/{id}` | — | 200, the Address | 404 `USER_ADDRESS_NOT_FOUND` |
| `PUT /api/v1/me/addresses/{id}` | `recipientName`, `phone`, `line` (full replace) | 200, the Address | 400, 404 |
| `DELETE /api/v1/me/addresses/{id}` | — | 204 | 404 |
| `POST /api/v1/me/addresses/{id}/make-default` | — | 204 | 404, 409 `USER_ADDRESS_DEFAULT_CONFLICT` |

- An Address in a response is `id`, `recipientName`, `phone`, `line`, `isDefault`.
- New codes in `UserErrorCode`: `USER_ADDRESS_NOT_FOUND` (404), `USER_ADDRESS_LIMIT_REACHED` (422) and `USER_ADDRESS_DEFAULT_CONFLICT` (409).
- No idempotency key (create was dropped from the idempotent set by roadmap ticket 12).
- The committed OpenAPI spec is regenerated.

## Testing Decisions

### What a good test is here
Tests check behaviour through HTTP and the public `AddressApi`, not the entity or repository internals. The exceptions are the database constraint test and the row-gone check.

### Seams
Agreed with the user. There's one main seam, plus two narrow ones.

1. **HTTP API (existing, main seam).** `@IntegrationTest` classes sign a User in with `AuthSupport` and call `/api/v1/me/addresses` through MockMvc, as `SessionsIT` does. Tables are truncated between tests (testing.md#infrastructure), and each test still registers its own User. This seam covers:
   - every endpoint, list order, validation, the cap, and default promotion;
   - the 404 when another User touches an Address;
   - concurrency: twelve parallel creates from none (more than the cap, concurrency.md#conditional-updates), and two parallel make-default calls, both released together;
   - the 409 when a writer that skipped the User-row lock already moved the default;
   - log masking: Spring Boot's `OutputCaptureExtension`, which is new to this repo but ships with Boot.
2. **`AddressApi.find` (new, at the module's public boundary).** No caller exists until checkout (step 11), so an integration test calls it directly.
3. **Database (existing, through `IdentityDb`).** One test inserts a second default row and expects the partial unique index to reject it. The concurrency test can't prove the index exists, because it can pass by luck.

There's no unit test for the promotion choice: the HTTP test "delete the default and the newest becomes default" covers it at a higher seam.

### Modules tested and prior art
`user` only. Prior art: `SessionsIT` for `/me` calls and ownership 404s, `LoginLockoutIT` for concurrent writes on the User row, and `IdentityDb` for direct database checks.

## Out of Scope

- **Structured addresses** (province or ward pickers, administrative-unit reference data). Rejected: the shipping fee is flat and there are no carriers, so nothing reads the parts.
- **Using an Address at checkout** and copying it onto Orders. Owned by `order-lifecycle` (step 11), through `AddressApi`.
- **Admin access to a User's Addresses.** Rejected: admin user management doesn't need it.
- **Address events.** Rejected: nothing listens. `notification` doesn't email addresses.
- **Soft delete.** Rejected: Orders keep their own copy.
- **Optimistic locking on edit** (client-sent `version`). Rejected: last-write-wins on a personal address book is acceptable.
- **Unsetting the default** with no replacement. Rejected: a User with Addresses always has a default.
- **Email verification gate.** Rejected: checkout already blocks unverified Users.
- **Demo Addresses.** Owned by the demo seeder milestone.

## Issues

| # | Issue | Blocked by |
|---|---|---|
| 01 | [Save and list Addresses](issues/01-save-and-list-addresses.md) | — |
| 02 | [Read, edit and delete an Address, with default promotion](issues/02-read-edit-delete-address.md) | 01 |
| 03 | [The cap of 10 Addresses](issues/03-address-cap.md) | 01 |
| 04 | [Choose the Default address](issues/04-choose-default-address.md) | 02 |
| 05 | [Address lookup for checkout](issues/05-address-lookup-for-checkout.md) | 01 |

Issues 01–03 cover every P1 story before the P2 issues 04 and 05 (specs.md).

Every issue is done when the "Done means" list in `CLAUDE.md` holds.

## Further Notes

- Legacy kept the same four default rules, with "highest id" for promotion. With UUIDv7 IDs, "newest created" is the same rule stated without depending on the ID format.
- The `AddressApi` lookup ships here, before its caller exists, so that `order-lifecycle` can design against a fixed contract. It has its own test (story 14).
