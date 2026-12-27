# 12 · One way to map to DTOs

Type: grilling
Status: resolved
Blocked by: none

## Question

`code-quality.md:37` mandates MapStruct, but only `AddressMapper` uses it. Admin and session responses use static `of(...)` factories. Which idiom is the rule?

## Evidence

- A-06: MapStruct in `user/internal/mapper/AddressMapper.java` only (plus `ToolchainSample*` test scaffolding). Static factories, for example `AdminUserResponse::of`, are used elsewhere.
- `code-quality.md:37` "(auto: compile fails on an unmapped field)" holds only for MapStruct mappers.
- `architecture.md:52,109` defines a `mapper` layer as "MapStruct mappers". ArchUnit rule 6 applies to `*Mapper`.
- Retro: there are no errors caused by mapping either way.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **Static factory on the response record** (`XResponse.from(view)`). Remove MapStruct and the `mapper` layer. | Plain Java, one idiom, no annotation processor. A record's canonical constructor already forces every field, so the safety MapStruct gives is kept. Shallow but trivially readable. | Refactor `AddressMapper` (small). Bigger hand-written mappings later (order lines?) are more typing. |
| B | **MapStruct everywhere** (convert the factories) | Matches the current standard. Unmapped-field check. | An annotation processor and a layer for mostly 1:1 mappings. More indirection for agents to follow. |
| C | Both, with a criterion (for example MapStruct when there are more than N fields or nested graphs) | Flexible | A judgement call every time. This is the inconsistency we have now. |

## Recommendation

**A**, a mild preference. B is also defensible because it is the documented rule, while A matches what most code already does. This is a taste call, so it's yours.

## Answer

Option A (accepted 2026-12-04, round 1). A static `from(...)` factory on the response record is the single idiom. Remove MapStruct, the `mapper` layer, `AddressMapper` and the `ToolchainSample*` scaffolding. Update `code-quality.md:37` and `architecture.md:52,109` (layer table, rule 6).
Rationale: one idiom, plain Java. The record's canonical constructor keeps the every-field safety.
