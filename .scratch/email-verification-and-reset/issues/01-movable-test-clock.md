# 01: Movable test clock and Awaitility

**What to build:** a test can move the application's time forward, to check that something expires, and can wait for work that runs asynchronously after commit. Every existing test keeps passing unchanged. This is a prefactor for the expiry and email tests in later tickets.

**Blocked by:** None (can start immediately).

**Status:** done

Spec: [Email verification and password reset](../spec.md#a-movable-test-clock-prefactor)

- [x] The shared test infrastructure's fixed `Clock` becomes a test clock that starts at `TestInfrastructure.NOW` and can be advanced by a duration.
- [x] The clock is reset to `NOW` after every integration test, so no test can leak a moved clock into another through the cached context.
- [x] Existing references to `TestInfrastructure.NOW` and `FIXED` keep meaning the start instant. No existing test needs editing.
- [x] Awaitility is a test-scoped dependency at the version Spring Boot manages.
- [x] Tests:
  - advancing the clock changes what the application reads as now;
  - a following test sees `NOW` again;
  - `./mvnw verify` stays green.

## Requirements → tests

| Requirement | Test |
|---|---|
| The clock moves and resets | `TestClockIT.advanceMovesApplicationTime`, `.clockIsResetBetweenTests` |

**Contended writes:** none. Test infrastructure.
