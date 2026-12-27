# ADR-0040: The application entry-point class is excluded from the coverage gate

- Status: Accepted
- Date: 2026-12-05
- Amends: ADR-0038, which names JaCoCo as the only coverage gate with config and DTO packages excluded.

## Context
`pom.xml` has excluded `MarketplaceApplication` from JaCoCo since the build was set up. The standards review found that testing.md#gates did not allow it, and testing.md#test-integrity says coverage gates are met with real tests, not by excluding packages. The class holds only `SpringApplication.run`: there is no logic to test, and every integration test starts it through the context anyway.

## Decision
- The JaCoCo gate may exclude application entry-point classes that contain only framework startup logic. Today that is `MarketplaceApplication`.
- Any class with its own logic stays in the gate.

## Rejected alternatives
- **Remove the exclusion:** the class has no branches, so it adds a few uncovered lines for no signal.
- **Leave it undocumented:** an exclusion the standard does not allow is the kind of mismatch ADR-0036 removes.

## Consequences
- testing.md#gates names the entry-point exclusion.
- A new exclusion of any other class needs its own ADR.
