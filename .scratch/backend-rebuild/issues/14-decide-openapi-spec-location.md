# Decide where the committed OpenAPI spec lives

Type: grilling
Status: resolved
Blocked by: 02, 04
Map: [Backend rebuild](../map.md)

## Question

This resolves open decision 3 in `docs/standards/open-decisions.md`. It asks for the path and format (YAML or JSON) of the committed springdoc-generated spec that the OpenAPI drift test (PR check 5, part of `./mvnw verify`) compares against from day one.

It is blocked by [Decide where the rebuild lives in this repo](04-decide-rebuild-placement.md), because the handling of the `.gitignore` `/docs/` rule limits which paths can be committed. Once decided, the answer moves into `api.md` and the item is deleted from `open-decisions.md`.

## Answer

Open decision 3 is closed. The rules now live in `docs/standards/api.md` (OpenAPI contract), recorded in [ADR-0020](../../../docs/adr/0020-committed-openapi-spec-and-drift-test.md).

- **Path and format:** `docs/api/openapi.yaml`, as one YAML file covering every audience (no springdoc groups). It isn't packaged into the jar.
- **Drift test:** `OpenApiDriftIT` (full context, Testcontainers) fetches `/v3/api-docs.yaml` in a test profile and compares it with the committed file as parsed YAML.
- **Regenerating:** `./mvnw -Dit.test=OpenApiDriftIT -Dopenapi.update=true verify` rewrites the file. It's listed in `CLAUDE.md`'s commands.
- **Deterministic output:** keys are sorted (`springdoc.writer-with-order-by-keys=true`), the `servers` entry is fixed, and `info.version` is `v1` (the URI version), not the release version.
- **Runtime exposure:** `/v3/api-docs` and Swagger UI are on in `local` and test profiles, and off in `prod`.

### Follow-on edits made

- [ADR-0020](../../../docs/adr/0020-committed-openapi-spec-and-drift-test.md): one committed YAML spec, checked by an integration test.
- `docs/standards/api.md`: the OpenAPI contract section gains the path, drift test, regeneration command, determinism and exposure rules.
- `docs/standards/security.md`: Transport and exposure says the API docs are disabled in `prod`.
- `CLAUDE.md`: the regeneration command is added to the command table.
- `docs/standards/open-decisions.md`: item 3 deleted. The other items keep their numbers.
- [Define the bootstrap requirements](06-define-bootstrap-requirements.md): a comment lists what the skeleton needs.

## Comments

Grilling log (2026-11-29). There were two rounds, and every answer followed the recommendation:
- **Round 1:** Q1 chose `docs/api/openapi.yaml` over `src/main/resources` and a top-level folder. Q2 chose YAML. Q3 chose one file over per-audience groups, so the ADR-0019 code enum appears once. Q4 chose an `*IT` with a rewrite flag over `springdoc-openapi-maven-plugin`, with a parsed comparison and deterministic output. Q5 turned the API docs off in `prod`.
- **Round 2:** Q6 fixed `info.version` to `v1`, so release bumps don't fail drift. The user confirmed the summary.
- This ticket was worked in the same session as [Decide the error code catalog and Problem Details type scheme](13-decide-error-code-catalog-and-type-scheme.md), at the user's request.
