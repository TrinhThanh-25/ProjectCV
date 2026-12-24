# Five Buyer Order list tests had no given / when / then sections

- **Date/time found:** 2026-12-24 16:41 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** order / buyer order history (tests)
- **Found by:** code-review Standards axis on `docs/order-lifecycle` (ticket 03, uncommitted)
- **Fixed by:** `d1325d0` feat(order): list, count and show the Buyer's Orders

## What
In `BuyerOrderListIT`, `unknownStatusIs400`, `sizeAbove100Is400` and `tamperedCursorIs400` had no sections, and `filtersByStatus` and `expiredOnlyUnderItsFilter` merged the action and the assertions under `// when / then`. testing.md says each test has given / when / then sections.

## Root cause
The tests copied the shape of the Wishlist list tests, which are legacy on this point. Code is not a source of conventions.

## Fix
Each test now has a `// given` section. The two filter tests run their requests under `// when` and assert under `// then`. The 400 tests keep `// when / then` with a note, because MockMvc asserts on the request it performs.

## Lesson
Take a test's shape from testing.md, not from the nearest existing test.
