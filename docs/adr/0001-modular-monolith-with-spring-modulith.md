# ADR-0001: Modular monolith with Spring Modulith

- Status: Accepted
- Date: 2026-11-29

## Context
This is a solo portfolio project at demo scale. It runs on one AWS VM under Docker Compose. The domain is a multi-vendor marketplace with several bounded areas: catalog, inventory, orders, payments, reviews.

## Decision
- One deployable Spring Boot application (Java 25, Spring Boot 4.x, Maven, single Maven module).
- Modules are top-level packages, and Spring Modulith verifies their boundaries.
- Each module keeps a small public API and an `internal` package.
- JPA entities never leave their module.
- Rules: [architecture.md](../standards/architecture.md).

## Rejected alternatives
- **Microservices:** operational cost far beyond a solo, single-VM project.
- **Maven multi-module:** heavier build and slower refactoring, for boundaries Modulith already enforces.
- **ArchUnit-only boundaries:** more hand-written rules for what Modulith provides.
- **Full hexagonal architecture** with separate domain and persistence models: too much mapping boilerplate for one developer.
