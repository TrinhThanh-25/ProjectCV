# Define the project bootstrap requirements

Type: grilling
Status: resolved
Blocked by: 02, 03, 04, 13, 14, 15
Map: [Backend rebuild](../map.md)

## Question

What must exist before the first feature is built, and in what order? This sets the bar for an empty, standards-compliant skeleton: build and analysers (`code-quality.md`), the Modulith and ArchUnit verification tests, the test split and gates (`testing.md`), Flyway per-module setup (`persistence.md`), local Compose profile (`delivery.md`), which of the eight PR checks run from day one versus later, Problem Details and OpenAPI plumbing (`api.md`), security baseline (`security.md`), and the contents of `shared`.

Requirements only: what "bootstrap done" means, not the code.

Input: [Verify the approved stack works together](03-verify-stack-compatibility.md) lists the version set, the spikes needed (FindSecBugs, MapStruct, PIT) and the JDK 25 build gotchas the bootstrap must handle.

Input: [Decide where the rebuild lives in this repo](04-decide-rebuild-placement.md). Bootstrap step one is a `chore` PR on `main` that does three things:
- removes legacy (`src/`, `pom.xml`, legacy docs, workflows, `Dockerfile`, `compose.*.yml`, `nginx.conf`, `scripts/`, `tools/`, `data-collector/`, `postman/`, `TODOlist.md`, root `*.log`);
- drops `/docs/` from `.gitignore`;
- commits `CLAUDE.md`, `CONTEXT.md`, `docs/{standards,adr,agents}` and `.scratch/`.

Legacy stays readable on `legacy/reference` / tag `legacy-snapshot`.

## Comments

- (2026-11-29) From [Place the capabilities the module table doesn't cover](05-place-unhomed-capabilities.md): the rate-limit mechanism, the idempotency store, global Problem Details advice, CORS, ShedLock and the event publication table now belong to the new `platform` module (ADR-0013). Bootstrap should decide how much of `platform` the skeleton ships.
- (2026-11-29) From [Decide the fate of media and cross-cutting platform behaviour](12-dispose-media-and-platform-behaviour.md): `data-collector/` (the crawler, 78 GB locally, gitignored except three scripts) moves out of the backend repository **before** legacy is removed from `main`, so the cleanup doesn't delete it. `tools/import_data.py` is removed with legacy.
- (2026-11-29) From [Decide the error code catalog and Problem Details type scheme](13-decide-error-code-catalog-and-type-scheme.md): the skeleton's Problem Details plumbing needs four things. The `ErrorCode` interface goes in `shared`. `platform` declares the 12 cross-cutting codes in `api.md` and gets the global advice (`type` `about:blank`, `title` the status phrase, `code` on every response). A springdoc customiser publishes every `ErrorCode` constant as the enum of `code` in the committed spec. A convention test asserts unique names, module prefixes, and that only `platform` declares unprefixed codes (ADR-0019).
- (2026-11-29) From [Decide where the committed OpenAPI spec lives](14-decide-openapi-spec-location.md): the skeleton needs four things. Commit `docs/api/openapi.yaml`. Add `OpenApiDriftIT` with its `-Dopenapi.update=true` rewrite mode. Configure springdoc for sorted keys, a fixed `servers` entry and `info.version: v1`. Disable `/v3/api-docs` and Swagger UI in `prod` (ADR-0020).
- (2026-11-29) From [Decide whether the repository goes public for SonarQube Cloud](15-decide-public-repo-for-sonarqube.md): going public is an ordered bootstrap requirement (ADR-0021). 1. Bootstrap step one removes legacy from `main`. 2. Push `legacy/reference` and `legacy-snapshot` to a new private repository, then delete them and `version-1` from `origin`. 3. Confirm the old server IP found in `nginx.conf` history is released or its instance gone. 4. Set a GitHub `noreply` commit email. 5. Switch the repository to public. 6. Create the SonarQube Cloud project and make check 4 required. Never use `git push --mirror`.

## Answer

Resolved with the user (2026-11-29), grilled over three rounds. Every recommendation was accepted.

### Ordered bootstrap steps

0. **Precondition.** Move `data-collector/` (untracked and gitignored, so a `git rm` wouldn't touch it, but deleting the folder would) into its **own new private git repository**. The 78 GB dataset stays gitignored and local. The `demo` loader reads it from a configured path. Confirm `legacy/reference` holds the uncommitted WIP before the working copy is discarded.
1. **Step one**, the `chore` PR from ticket 04: remove legacy, drop the `/docs/` ignore, and commit `CLAUDE.md`, `CONTEXT.md`, `docs/{standards,adr,agents}` and `.scratch/`.
2. **ADR-0021 steps 2–5:**
   - Push the legacy refs to the private repository, then delete them and `version-1` from `origin`.
   - Confirm the old server IP is gone.
   - Set a `noreply` commit email.
   - Switch the repository to public.
3. **Three skeleton PRs**, in order:
   1. **Build and CI**:
      - pom with the version set;
      - compiler and analysers (Spotless/Palantir, `-Xlint:all -Werror`, Error Prone + NullAway via `.mvn/jvm.config`, SpotBugs + FindSecBugs, JaCoCo);
      - the three spikes;
      - the 8-check PR workflow and the nightly PIT workflow;
      - hygiene files (`.editorconfig`, `.gitattributes`, lefthook running `spotless:apply` and gitleaks, commitlint, PR template, Dependabot, release-please, `.env.example`);
      - `compose.yaml`;
      - `MarketplaceApplication`;
      - `ApplicationModules.verify()`, the 20 ArchUnit rules and the test-suffix rule.
   2. **`shared`**: the full type list from the module table (Money, ID types, base exceptions, offset and keyset paging types, `Clock`, `CurrentUser` interface) plus `ErrorCode`, with unit tests.
   3. **`platform` + contract**:
      - global Problem Details advice and the 12 cross-cutting codes;
      - the `Money` Jackson serializer and deserializer in `platform`, with tests that pin the JSON contract (`shared` `Money` stays free of Jackson);
      - paging parameter validation that returns 400 Problem Details, without a global `IllegalArgumentException` mapping;
      - a deny-by-default `SecurityFilterChain`, where the resource server verifies RS256 JWTs by `kid` against configured public keys;
      - the `CurrentUser` implementation;
      - CORS from configuration (local origin only), security headers and request-size limits;
      - `platform` Flyway migrations for the event publication registry and ShedLock (`timestamptz`);
      - the springdoc config (sorted keys, fixed `servers`, `info.version: v1`, off in `prod`) and the `ErrorCode` enum customiser;
      - `docs/api/openapi.yaml` (Problem Details schema, no paths) and `OpenApiDriftIT`;
      - the error-code convention test;
      - the singleton Testcontainers base and a fixed `Clock` bean.
4. **ADR-0021 step 6**, once the first skeleton PR has reported every check: create the SonarQube Cloud project and turn on branch protection on `main` with all eight checks required. This waits for the public switch, because GitHub's free plan can't protect a private repository's branches. Until then the checks run, and merges follow by discipline.

### Decisions

- **Modules in the skeleton:** only `shared` and `platform`. Each business module is born with its first feature, which brings its package, explicit module id (Modulith bug #1962), schema and Flyway location.
- **`platform` scope:** the items in PR 3 above. The **idempotency store** is deferred to the first idempotent feature (checkout, payment or review creation), and **Bucket4j** to the auth feature. Token issuing and key generation belong to `user`.
- **PR checks:** all eight run from the skeleton:
  - check 3 runs at least `OpenApiDriftIT` and a Flyway or context IT;
  - check 4 runs JaCoCo from day one, and SonarQube joins at step 4;
  - check 5 runs against the paths-free spec.
- **Spikes:** done inside the Build and CI PR, with pre-agreed fallbacks:
  - FindSecBugs: pin SpotBugs 4.9.8 if it fails.
  - MapStruct: a test-scope sample mapper proves it compiles under `-Werror` and Error Prone.
  - PIT: the explicit `junit-platform-launcher` workaround. If it still fails, it is logged as a nightly to-do and doesn't block bootstrap done.
- **Versions:** the latest patch releases on the lines ticket 03 aligned (Boot 4.2.x, Modulith 2.2.x, springdoc 3.2.x), with the ticket 03 gotchas re-checked.
- **Coordinates:** `com.trinhthanh:marketplace`, `spring.application.name=marketplace`, main class `MarketplaceApplication`, root package `com.trinhthanh.marketplace`. The folder stays `Backend/demo`.
- **Database:** PostgreSQL 18, one pinned `postgres:18.x` image for Compose, Testcontainers and production. Recorded in `delivery.md`.
- **Local environment:** `compose.yaml` holds Postgres only, through Spring Boot's Docker Compose support. MinIO arrives with `media`, Mailpit with the first email.
- **Conflict found and fixed:** `testing.md` said JUnit 5, but Boot 4.x manages JUnit 6. Amended to "JUnit 6 (as managed by Spring Boot)".

### Bootstrap done means

1. `data-collector/` is in its own private repository, and `legacy/reference` is verified to hold the WIP.
2. `main` holds no legacy, and the source-of-truth docs are committed.
3. The legacy refs and `version-1` exist only in the private repository, the old IP is confirmed gone, commits use a `noreply` email, and the repository is public.
4. The three skeleton PRs are merged.
5. On an empty feature set, all eight checks pass, and PIT runs nightly or is logged as a nightly to-do.
6. The SonarQube Cloud project exists, and `main` is protected with all eight checks required.
7. `docs/standards/` is amended (`delivery.md` with PostgreSQL 18, `testing.md` with JUnit 6). This is already done.

### Not in bootstrap

These go to later milestones, which implementation order places:
- **production delivery** (Dockerfile, ECR push, deploy workflow, Caddy, plus open decisions 5, 7 and 8);
- the idempotency store;
- Bucket4j;
- MinIO and Mailpit;
- every business module.

No ADR: the order is reversible and follows from ADR-0021 and ticket 04. No glossary change.
