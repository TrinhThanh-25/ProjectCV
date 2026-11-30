# 01: Movable test clock and Awaitility

**What to build:** a test can move the application's time forward, to check that something expires, and can wait for work that runs asynchronously after commit. Every existing test keeps passing unchanged. This is a prefactor for the expiry and email tests in later tickets.

**Blocked by:** None (can start immediately).

**Status:** ready-for-agent

Spec: [Email verification and password reset](../spec.md#a-movable-test-clock-prefactor)

- [ ] The shared test infrastructure's fixed `Clock` becomes a test clock that starts at `TestInfrastructure.NOW` and can be advanced by a duration.
- [ ] The clock is reset to `NOW` after every integration test, so no test can leak a moved clock into another through the cached context.
- [ ] Existing references to `TestInfrastructure.NOW` and `FIXED` keep meaning the start instant. No existing test needs editing.
- [ ] Awaitility is a test-scoped dependency at the version Spring Boot manages.
- [ ] Tests:
  - advancing the clock changes what the application reads as now;
  - a following test sees `NOW` again;
  - `./mvnw verify` stays green.
