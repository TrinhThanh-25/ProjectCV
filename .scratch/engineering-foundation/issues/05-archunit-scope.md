# 05 · Which architecture rules get automated

Type: grilling
Status: resolved
Blocked by: 01

## Question

How should ArchUnit identify layers, and which new rules earn a check?

## Evidence

- **Verified (Phase 2):** `ArchitectureRulesTest.java:48-59` defines controllers/services/mappers/repositories/DTOs by `simpleNameEndingWith`. Rule 13 forbids `@Transactional` only on controllers. Rule 14 forbids transaction management in `..internal.web..`. No rule forbids `@Transactional` in `..repository..` or `..integration..`.
- A-01: helpers in `user/internal/service` (`AuthRateLimit`, `RefreshTokens`, `AdminUserView`, …) escape the suffix-based rules 3, 6, 7 and 16. The package-based `layeredArchitecture` rule does cover them.
- Retro cluster D: `@Transactional` misplaced 4 times (0020, 0036, 0064, 0065). 0064 itself says "an ArchUnit rule would catch both". Cluster C: `@Configuration` outside `config` (0010), repository fragment naming (0027).
- A-07: the event contract (record, `*Event` name, module root) is review-only.
- A-14: the "no transaction around external IO" pattern lives in Javadoc.
- The S-audit "realistic additions" list has about 12 candidate rules.

## Options

| | Option | For | Against |
|---|---|---|---|
| A | **Package-based layer predicates plus only the rules with recurrence evidence:** (1) `@Transactional` only in `..internal.service..` (and `platform`), never in `repository`, `integration` or `web`; (2) `@Configuration` only in `..internal.config..`; (3) a module root package contains only `*Api`, `*Event`, `*ErrorCode`, `package-info` and records referenced by them; (4) `*Event` classes are records. | Each rule maps to a real recurrence or a headline claim. About 40 lines of test code. | Leaves a few suffix rules (`*QueryService`, `*Request`) unchecked |
| B | Option A plus the audit's full list (all suffixes, readOnly on `*QueryService`, `@SchedulerLock` on `@Scheduled`, no public setters, LAZY associations, …) | Maximum coverage | Rules for problems that have never occurred. Maintenance and false positives grow. This is the overengineering the brief warns about. |
| C | Keep the current rules and fix the tags only | Zero work | The `@Transactional` recurrence stays review-only |

## Recommendation

**A.** Rules 3/6/7/16 switch from suffix to package predicates where that is straightforward. `@SchedulerLock` on `@Scheduled` is the one borderline addition: there are only 2 instances and the risk is double-running a job on a single VM. Recommend skipping it for now.

## Answer

Option A (accepted 2026-12-04, round 2). Package-based layer predicates where straightforward. New rules: (1) `@Transactional` only in `..internal.service..` (and `platform`), never in repository, integration or web; (2) `@Configuration` only in `..internal.config..`; (3) a module root contains only `*Api`, `*Event`, `*ErrorCode`, `package-info` and records they reference; (4) `*Event` classes are records. No `@SchedulerLock` rule. Rule 6 (mappers) is removed with MapStruct (per 12).
Rationale: each rule maps to a recurrence or a headline claim. The rest would be overengineering.
