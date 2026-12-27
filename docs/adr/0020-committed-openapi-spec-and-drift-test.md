# ADR-0020: One committed YAML spec, checked by an integration test

- Status: Accepted
- Date: 2026-11-29
- Amended: 2026-12-04, see the note below

## Context
`api.md` requires the springdoc-generated spec to be committed, with a drift test in `./mvnw verify` (PR check 5) from day one. Since ADR-0019, the spec is also the published error code catalog. Open decision 3 left the spec's path open. Nothing said how drift is checked, how the spec is regenerated, or whether the live spec endpoints are exposed in `prod`.

## Decision
- The spec is one YAML file at `docs/api/openapi.yaml`, covering every audience.
- `OpenApiDriftIT` (full context, Testcontainers) fetches `/v3/api-docs.yaml` and compares it with the committed file as parsed YAML. Run with `-Dopenapi.update=true`, it rewrites the file instead of failing.
- The output is deterministic. Keys are sorted (`springdoc.writer-with-order-by-keys=true`), the `servers` entry is fixed, and `info.version` is the URI API version (`v1`), not the release version.
- `/v3/api-docs` and Swagger UI are on in `local` and test profiles, and off in `prod`.

## Rejected alternatives
- **Spec in `src/main/resources`:** ships in the jar, which the running app doesn't need.
- **JSON:** harder to read in PR diffs.
- **One spec per audience (springdoc groups):** repeats the shared schemas, including the error code enum, in three files.
- **`springdoc-openapi-maven-plugin`:** has to start the app and a database inside the Maven lifecycle, separately from the existing Testcontainers setup.
- **Release version in `info.version`:** every release bump would fail drift with no API change.
- **Live spec endpoints in `prod`:** the committed file is already the published contract, and the endpoints map the attack surface.

## Note (2026-12-04)
"Open decision 3" is [OD-03](../standards/open-decisions.md) in the renumbered list. This ADR decided it.
