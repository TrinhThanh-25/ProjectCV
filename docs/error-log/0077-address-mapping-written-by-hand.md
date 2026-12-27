# 0077 — Address entity-to-DTO mapping was written by hand instead of with MapStruct

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** 2026-12-04 15:45 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / addresses
- **Related issue / spec:** none (code-quality.md#mapping)
- **Related commits:**
  - Introduced by: `9ff2c5e` feat(user): save and list addresses; `a6fecea` feat(user): look up an address for checkout
  - Fixed by: `7003373` fix(user): bring the addresses feature in line with its review
- **Related branch / PR:** fix/addresses-review (from feat/accounts-and-auth)

## What occurred
The Standards review found hand-written mapping in `AddressQueryService.view`, the `AddressCopy` lambda in `AddressLookupService`, and `AddressController.response`. code-quality.md#mapping requires MapStruct with `unmappedTargetPolicy = ERROR`. The command service also called the query service's static `view` (Feature Envy).

Found by the `code-review` skill (addresses, `b34743c...HEAD`, commits 9ff2c5e, fbc8b86, e27a986, c5dd206, a6fecea).

```text
AddressQueryService.java:35  static AddressView view(Address address) { return new AddressView(...); }
```

## Evidence
- **Logs:** n/a (found in review)
- **Failing test or command:** see below
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

`grep -rn '@Mapper(' src/main/java` returned nothing: no module had a mapper yet.

## Root cause
The layer table allows a mapper to reach only entities and web DTOs, so a service-layer view could not be the target of a mapper. Hand-mapping looked like the only way round it.

## Risks it brings
Low. A field added to `Address` could be silently left out of a response, which MapStruct's ERROR policy would catch at compile time.

## How we solved it
Added `user.internal.mapper.AddressMapper` (`toView`, `toCopy`, `toResponse`) with `MarketplaceMapperConfig`. `AddressView` moved into the `mapper` package so both services and the controller can reach it within the layer table. `isDefault` needs an explicit `@Mapping(source = "default")`, because Lombok names the getter `isDefault()`. The first compile without it failed with `Unmapped target property: "isDefault"`, which is the safety net working.

## Code before
```java
// file: AddressController.java
private static AddressResponse response(AddressView view) {
    return new AddressResponse(view.id(), view.recipientName(), view.phone(), view.line(), view.isDefault());
}
```

## Code after
```java
// file: AddressMapper.java
@Mapper(config = MarketplaceMapperConfig.class)
public interface AddressMapper {
    @Mapping(target = "isDefault", source = "default")
    AddressView toView(Address address);
    AddressCopy toCopy(Address address);
    AddressResponse toResponse(AddressView view);
}
```

## Prevention / lessons
Service-to-web views live in the module's `mapper` package next to their mapper.

## Verification
`./mvnw -Dit.test='Address*IT' verify`: 222 unit and architecture tests and 39 address ITs green. Full `./mvnw verify` green: 308 integration tests, BUILD SUCCESS.

## Update 2026-12-04
[ADR-0039](../adr/0039-dto-mapping-by-record-factories.md) reverses the rule this entry enforced: response records now map with a static `from(...)` factory, and MapStruct, the `mapper` package and `AddressMapper` are removed (engineering-foundation Phase 4). Hand-written mapping is no longer an error.
