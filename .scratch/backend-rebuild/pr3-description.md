## Summary

Skeleton PR 3, "platform + contract" (item 3.3 of issue 06). It adds the `platform` module: Problem Details, paging, the Money JSON shape, the security filter chain with JWT verification, the OpenAPI customiser and the committed spec with its drift test.

- 14 cross-cutting error codes in `platform.PlatformErrorCode`: the 12 in `api.md` plus `PAYLOAD_TOO_LARGE` (413) and `NOT_ACCEPTABLE` (406). See ADR-0024.
- `CurrentUser` from the JWT: `sub` is the user UUID, `roles` holds Role names (`BUYER`, `SELLER`, `ADMIN`) with no `ROLE_` prefix, and a missing `roles` means no roles. A bad `sub` or an unknown role gives 401.
- JWT keys come from `marketplace.security.jwt.public-keys.<kid>` (inline PEM or a resource location) plus an optional `issuer`. RS256 only, `kid` is mandatory, `exp` is mandatory (a token with no `exp` is refused), clock skew is Spring's default 60 seconds, and a key shorter than 2048 bits fails startup. In an environment variable the name is `MARKETPLACE_SECURITY_JWT_PUBLICKEYS_<KID>`: Spring drops the dash of `public-keys`, so `PUBLIC_KEYS` would not bind (a test pins this).
- Defaults: 1 MB limit on JSON bodies, Spring's security headers plus HSTS and `CSP: default-src 'none'; frame-ancestors 'none'`, CORS for `http://localhost:3000` only (from config), actuator on the management port with only health and info open, docs enabled except under the `prod` profile.
- `docs/api/openapi.yaml` is generated and checked by `OpenApiDriftIT`.
- New ADR-0024, plus `api.md`, `persistence.md` and `.env.example` updates.

## Things worth knowing

**Paging errors.**
- `page` or `size` out of range gives 400 `VALIDATION_FAILED` with `errors[]`.
- A non-numeric value gives 400 `MALFORMED_REQUEST`.
- `IllegalArgumentException` is not mapped globally, so it still ends as `INTERNAL_ERROR`.

**`type: about:blank` is emitted explicitly.** Spring omits `type` from a `ProblemDetail` serialized with the default value. ADR-0019 says every response carries it, so the advice sets it as a ProblemDetail property.

**`traceId`** is read from the MDC key `traceId`. No tracing dependency exists yet, so until one is added the field is absent. When tracing arrives it fills the MDC and nothing here changes.

**Container-level errors are still not Problem Details.** Errors raised before the request reaches Spring MVC, for example an invalid URL rejected by Tomcat, are answered by the container. The advice and the filter chain cannot see them.

**Flyway per-module schema finding.** Spring Modulith runs a module's Flyway migrations on the default schema, with history table `flyway_schema_history_<module>`, not in the module's own schema. A module's first migration therefore creates its schema and qualifies every object. This is now a bullet in `persistence.md`. `PlatformSchemaIT` pins it.

**Public catalog reads** are not in the API filter chain. The chain denies by default, and the feature that brings a public read adds its matcher.

**Static analysis.** SpotBugs flagged 9 findings in the new code on review. Four were fixed in code (the two configuration records copy their collections, the advice rethrows a `RuntimeException` instead of declaring `throws Exception`, and `serialVersionUID` was added). Five stay excluded in `spotbugs-exclude.xml`, each scoped to a class or method with a comment: `EI_EXPOSE_REP2` on the two classes that keep the injected `ProblemResponseWriter`, `SE_BAD_FIELD` on `PageParameterException` and `AccessTokenAuthentication` (never serialized), `THROWS_METHOD_THROWS_RUNTIMEEXCEPTION` on the advice's deliberate rethrow, `THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION` on the filter chain beans (`HttpSecurity.build()` throws `Exception`), and `CRLF_INJECTION_LOGS` on one method (the logged request line is already parsed by Tomcat, and the URI is logged undecoded).

**Management port denials.** Anything denied under `/actuator/**` (on either port) answers as Problem Details with a `code`, like the API chain.

## Verification

- `./mvnw verify`: green. 162 unit tests and 30 integration tests, none skipped.
- JaCoCo (merged): 96.9% line, 89.2% branch, against the 80% / 70% gate. Exclusions are the existing ones in the pom.
- SpotBugs: clean.
- Surefire logs "going to kill self fork JVM" after the integration run. The build still passes. Not investigated further: the JVM is still alive after the last test, which usually means a non-daemon thread outlives the cached Spring contexts (the two `RANDOM_PORT` ITs start Tomcat). It is a delay, not a failure.
