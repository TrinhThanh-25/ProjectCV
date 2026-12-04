# 14 · Gaps: what, if anything, to add

Type: grilling
Status: resolved
Blocked by: 03

## Question

The audit lists about 10 omissions (S-12, S-13). Which are worth a rule now?

## Evidence and per-item recommendation

| Gap | Evidence | Recommend |
|---|---|---|
| Outbound call timeouts (Google JWKS, S3, mail, later MoMo) | S-12. No rule exists. `transactions.md` only says "no IO in a transaction". There is no incident yet, but an unbounded call holds a permit or thread. | **Add** one rule: every outbound client has an explicit connect and read timeout set in config. Retries and circuit breakers are not standardised (no evidence). |
| Java version guard | Retro 0006 (JDK 21 vs 25 on a fresh machine) | **Add** Maven Enforcer `requireJavaVersion` (config, not a standard). |
| `created_by`/`updated_by` on aggregate roots | `persistence.md:27` requires them; ADR-0009 says "no audit trail". `AuditingConfiguration` and `SecurityContextAuditorAware` exist. | **Ask:** keep (cheap, already wired) or drop. Recommend **keep**, and reword ADR-0009 vs persistence.md so they don't read as contradictory ("who last touched a row" is not an audit trail). |
| Structured logging / MDC / PII masking definition | S-12, S-02b (`security.md:131` "PII masked", undefined). Retro cluster H (0062, 0063, 0068). | **Define** masked fields in one sentence (email, phone, address, tokens) and keep the existing log-capture test pattern. No MDC standard yet. |
| Migration testing | S-12. CI job 6 already migrates a fresh DB, and every IT runs the migrations. | **No rule**: already covered |
| Dependency pinning / upgrade policy | S-13. Dependabot exists. | **No rule** |
| Event publication retry / dead letter | Audit omission | **No rule** until a listener actually fails in practice |
| `@ConfigurationProperties` naming, feature flags | Audit omission | **No rule** |
| Clock usage in production code | `TestClock` exists | **No rule**: existing code already injects `Clock`. Review only. |

## Answer

Accepted as listed (2026-12-04, round 2). Add: explicit connect/read timeouts for every outbound client; Maven Enforcer `requireJavaVersion` 25; a one-sentence PII masking definition (email, phone, address, tokens). Keep `created_by`/`updated_by` and reword ADR-0009/persistence.md so "last modifier" is not confused with an audit trail. No rules for retries or circuit breakers, MDC, dependency pinning, event dead-letters, config-property naming, migration tests or `Clock` usage.
