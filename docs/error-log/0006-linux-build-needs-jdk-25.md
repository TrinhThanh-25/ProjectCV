# 0006 — Build fails on the Linux machine: JDK 21 cannot compile release 25

- **Date/time found:** 2026-11-30 23:20 (+07:00)
- **Date/time resolved:** 2026-11-30 23:40 (+07:00)
- **Status:** workaround
- **Severity:** medium
- **Module / feature:** platform / build (developer machine, not application code)
- **Related issue / spec:** `.scratch/accounts-and-auth/issues/06-login-lockout.md` (found while running its new test)
- **Related commits:**
  - Introduced by: none (environment problem on the developer machine)
  - Fixed by: none (the JDK was installed and `JAVA_HOME` set; no code change)
- **Related branch / PR:** `feat/accounts-and-auth`, [PR #7](https://github.com/TrinhThanh-25/ProjectCV/pull/7)

## What occurred
The first Maven run on the Linux handoff machine failed before compiling anything. It was the run meant to watch `LoginAttemptServiceIT` fail before the lockout fix. Nothing could be built or tested until a JDK 25 was installed.

```text
[ERROR] Failed to execute goal org.apache.maven.plugins:maven-compiler-plugin:3.16.0:compile (default-compile)
on project marketplace: Fatal error compiling: error: release version 25 not supported -> [Help 1]
```

## Evidence
- **Logs:** see above.
- **Failing test or command:** `./mvnw -q -Dit.test=LoginAttemptServiceIT -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false -Djacoco.skip=true verify`
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
$ java -version
openjdk version "21.0.13.1" 2026-11-17
$ ls /usr/lib/jvm
default-java  java-1.21.0-openjdk-amd64  java-21-openjdk-amd64
$ apt-cache policy openjdk-25-jdk
  Installed: (none)
  Candidate: 25.0.5.1+2-1~24.04.1
```

## Root cause
- **Trigger:** the work moved from the Windows machine to a Linux machine (branch `wip/linux-handoff`).
- **Underlying cause:** the project targets Java 25 (`maven.compiler.release` 25, CLAUDE.md), but this machine only had Ubuntu's default OpenJDK 21. `./mvnw` pins the Maven version and not the JDK, so nothing in the repository catches this before the compiler does.

## Risks it brings
- No local build or test is possible, so changes can't be verified before push (CLAUDE.md "Done means").
- The temptation is to commit unverified work, or to lower the release level to make it compile.
- Likelihood is high on every new machine. The impact is a blocked workflow, with no production effect: CI and the Dockerfile use their own JDK 25.

## How we solved it
- You installed `openjdk-25-jdk` with apt; it is at `/usr/lib/jvm/java-25-openjdk-amd64`.
- Maven runs use `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64`. The system default `java` is still 21.
- Rejected alternatives:
  - Running Maven in an `eclipse-temurin:25-jdk` container: an extra image download, and the Docker socket mount Testcontainers needs.
  - Committing without a build: against CLAUDE.md.

## Code before
```bash
# file: shell environment
./mvnw verify   # java 21 on PATH -> "release version 25 not supported"
```

## Code after
```bash
# file: shell environment
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
./mvnw verify
```

## Prevention / lessons
- Make JDK 25 the machine default with `sudo update-alternatives --config java`, or set `JAVA_HOME` in the shell profile, so it is not a per-command prefix.
- Option to consider: a Maven Enforcer `requireJavaVersion` rule (`[25,)`). It would fail fast with a clear message instead of a compiler error. That is a build change, so it needs a decision and possibly an ADR.

## Verification
- `./mvnw -Dit.test=LoginAttemptServiceIT … verify` with `JAVA_HOME` set compiled and ran. The test failed as intended before the fix (error 0004).
- `./mvnw verify` on the branch head passes: 186 unit tests and 89 integration tests.
