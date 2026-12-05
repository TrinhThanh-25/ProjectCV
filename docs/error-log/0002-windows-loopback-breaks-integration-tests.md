# 0002 — Windows loopback failure breaks the full integration test run

- **Date/time found:** 2026-11-30 (afternoon, +07:00; first full `./mvnw verify` after ticket 9)
- **Date/time resolved:** not resolved
- **Status:** open
- **Severity:** medium
- **Module / feature:** platform / test infrastructure (developer machine, not application code)
- **Related issue / spec:** `.scratch/accounts-and-auth/issues/09-session-cleanup-job.md` (found while verifying it)
- **Related commits:**
  - Introduced by: none (environment problem on the developer machine)
  - Fixed by: none yet
- **Related branch / PR:** chore/dependabot-manual

## What occurred
`./mvnw verify` failed four times in a row with the same result: 86 tests, 11 failures, 41 errors, in 9 classes. Running `SessionCleanupIT`, `RegisterAndLoginIT`, `LoginLockoutIT`, `RefreshIT`, `SessionsIT` and `ChangePasswordIT` one at a time passed every test.

The first failure is `ManagementEndpointsIT` (and `ChunkedBodyLimitIT`), the tests that start Tomcat on a random port. Tomcat cannot open a Selector. When that Spring context fails and closes, the shared Testcontainers Postgres container is stopped. Every later class then fails with `Connection refused` or a missing `$['accessToken']` (login got no response from the dead database).

A standalone three-line Java program calling `Selector.open()` fails the same way, so the project code is not involved.

```text
java.io.IOException: Unable to establish loopback connection
	at java.base/sun.nio.ch.PipeImpl$Initializer.init(PipeImpl.java:96)
	at java.base/sun.nio.ch.WEPollSelectorImpl.<init>(WEPollSelectorImpl.java:78)
Caused by: java.net.SocketException: Invalid argument: connect
```

## Evidence
- **Logs:** `target/verify3.log` and `target/verify4.log` (since cleaned): Tomcat `Connector failed to start` in `ManagementEndpointsIT`; later `Connection to localhost:<port> refused` and Hikari timeouts after 30 s in `SessionCleanupIT`.
- **Failing command:** `./mvnw verify` (full); `java S.java` with `Selector.open()` in a loop.
- **Stack trace:** see above.
- **Database state:** no `postgres:18.7` container left after the run, even with `TESTCONTAINERS_RYUK_DISABLED=true`.
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
Connection to localhost:52215 refused. Check that the hostname and port are correct and that the postmaster is accepting TCP/IP connections.
HikariPool-1 - Connection is not available, request timed out after 30002ms (total=0, active=0, idle=0, waiting=0)
```

## Root cause
Trigger: the JDK on this Windows machine cannot make a loopback TCP connection for its Selector wake-up pipe. Underlying cause is not confirmed. Tried and ruled out: Ryuk (same failure with it disabled), port exhaustion (about 200 sockets in TIME_WAIT, default dynamic range), Radmin VPN adapter disabled, one reboot (check still failed after it). Not yet tried: `netsh winsock reset`, antivirus or firewall checks, other JDK build.

## Risks it brings
The full gate cannot go green on this machine, so a real regression in a later class could hide behind the cascade. Likelihood is high until the machine is fixed. Impact is a blind spot, not a defect in shipped code.

## How we solved it
Not solved. Workaround: run integration test classes one at a time with `./mvnw -Dit.test=<ClassIT> verify`.

## Code before
n/a (no code change)

## Code after
n/a (no code change)

## Prevention / lessons
Run CI as the source of truth for the full gate. Consider failing fast when the shared container stops, so one broken context does not turn into 50 misleading errors.

## Verification
Per-class runs of the six classes above passed. Full `./mvnw verify` not green.

## Update 2026-11-30 (after reboot and Winsock steps)
- After a reboot the standalone `Selector.open()` check still fails. The machine had been up 7 minutes, so it is unclear whether `netsh winsock reset` ran before that boot.
- Plain loopback TCP works: PowerShell `TcpClient` to 127.0.0.1 connects, and in Java a blocking `Socket` and a `SocketChannel` on loopback connect fine. The Windows firewall is on for all profiles. No VPN process is running (Radmin VPN adapter is Disabled).
- A Unix-domain socket in the user temp dir (`C:\Users\TRINHT~1\AppData\Local\Temp`) fails at `connect` with `Invalid argument: connect`, the same error as the Selector, and the leftover `.sock` file cannot be deleted ("The file cannot be accessed by the system"). The same test in `C:/Windows/Temp` connects fine. So the likely cause is AF_UNIX socket files in the user profile misbehaving (a filter driver or similar), and the JDK Selector uses that path on Windows.
- Setting `-Djava.io.tmpdir=C:/Windows/Temp` did not fix `Selector.open()` on its own, so the Selector's socket location is not simply the temp dir. Not yet resolved.

## Update 2026-11-30 (after elevated Winsock reset and reboot)
- The assistant's own `netsh winsock reset` was refused (needs an elevated shell). The user then reported a reboot, after which the standalone `Selector.open()` check still failed with the same `Unable to establish loopback connection`. It is unknown whether the reset itself was run elevated before that reboot.
- Next candidates: antivirus or filter driver on AF_UNIX files in the user profile, a different JDK build, or running the suite in CI or WSL/Docker.

## Update 2026-12-01 (Linux machine)
- On the Linux handoff machine (Ubuntu 24.04, OpenJDK 25.0.5, Docker with Testcontainers), the full `./mvnw verify` passed twice on `feat/accounts-and-auth`: 186 unit tests and 89 integration tests. CI on PR #7 also passed the integration job. This confirms the failure is specific to the Windows machine, not the code or the test setup.
- Status stays open for the Windows machine. Until it is fixed, run the full gate on Linux or in CI (the "WSL/Docker" candidate above).
