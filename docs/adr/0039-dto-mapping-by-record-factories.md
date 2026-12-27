# ADR-0039: Response DTOs map themselves with a static `from(...)` factory

- Status: Accepted
- Date: 2026-12-04
- Supersedes: the MapStruct rule in code-quality.md (no earlier ADR).
- Amends: ADR-0012, by removing the `internal.mapper` package from the layer list.

## Context
code-quality.md required MapStruct with `unmappedTargetPolicy = ERROR`, and architecture.md defined a `mapper` layer for MapStruct mappers. In practice only `AddressMapper` uses MapStruct, plus the `ToolchainSample*` test scaffolding. Admin and session responses use static factories on the response record (`AdminUserResponse::of`). No error-log entry was caused by mapping either way.

## Decision
- A response record maps from its source with a static factory on the record itself: `AddressResponse.from(view)`.
- MapStruct, the `mapper` layer, the `*Mapper` suffix and the architecture rule for mappers are removed.
- A record's canonical constructor takes every field, so a factory that misses a field does not compile. That keeps the check MapStruct's `unmappedTargetPolicy` gave.

## Rejected alternatives
- **MapStruct everywhere:** an annotation processor and a layer for mostly one-to-one mappings, and more indirection for a reader to follow.
- **Both, chosen per case by field count or nesting:** a judgement call on every mapping, which is the inconsistency there is today.

## Consequences
- Removing the MapStruct dependency and processor, `AddressMapper`, the `ToolchainSample*` scaffolding and `ArchitectureRulesTest` rule 6 and its mapper naming rules is engineering-foundation Phase 4 work. Until then that code is legacy.
- Larger mappings later (order lines, for example) are typed by hand.
