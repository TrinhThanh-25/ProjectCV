# Compile the roadmap

Type: task
Status: resolved
Blocked by: 18
Map: [Backend rebuild](../map.md)

## Question

Write `.scratch/backend-rebuild/spec.md` from the resolved tickets: the feature inventory and its dispositions, the project-wide engineering decisions and where each open one is settled, module responsibilities and dependencies, bootstrap requirements, implementation order, and the feature-level planning boundaries. Then get the user's approval (HITL). The spec gists each decision and links to its ticket rather than restating it.

## Answer

Done (2026-11-29). The roadmap is at [spec.md](../spec.md), compiled from tickets 01–18 and approved by the user as written. It has eight sections:

1. the starting point;
2. the dispositions by area;
3. the engineering decisions, settled and open, with the owner of each open one;
4. the modules and ADRs;
5. bootstrap;
6. the implementation order with feature folders and what each must settle;
7. how a feature is planned;
8. out of scope.

It gives the gist of each decision and links to the ticket or ADR that holds it.
