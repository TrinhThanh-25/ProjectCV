# Standards re-review: decision sheet

- **Date:** 2026-12-04
- **Baseline:** branch `docs/engineering-foundation` at `4588958`. That branch has your Phase 3 updates: ADR-0036 to ADR-0039, `## Planned` sections, named tags, and the standards README. Note that `feat/accounts-and-auth` still has the older standards, with SonarQube and MapStruct.
- **Purpose:** go through every rule once. For each one, decide to keep, change or delete it, and decide which missing rules to add. I then regenerate `CLAUDE.md`, `CONTEXT.md` and every file in `docs/standards/` from your answers, and write the ADR changes they need.

## How to answer

- Tick one box per question (`- [x]`). If a question says **multi**, tick any number.
- ⭐ marks my recommendation. The **Why** line gives the reason.
- If no option fits, tick **Other** and write your decision on the same line.
- **Phase 2** means the question reopens a decision from the foundation work. Tick the "keep" option to leave that decision as it is.
- **Fact** lines come from the code at the baseline commit. I checked them.
- You can skip any question. A section's last question lets you say "keep everything I didn't tick".

**Global shortcut**
- [ ] Accept every ⭐ recommendation, except the questions where I ticked something else.

---

## 0. Global: how every standard is written

### G-01 · Enforcement tags *(Phase 2, decision 1)*
**Now:** every rule ends in `(auto: <check>)`, `(config: <where>)` or `(review)`. More than 150 `(review)` tags in total.
- [x] A. Keep all three tags on every rule. (review tag means need human to check it)
- [ ] B. ⭐ Keep `(auto: …)` and `(config: …)`. Drop `(review)`: an untagged rule is a review rule. Amend ADR-0036.
- [ ] C. Drop all tags.
- [ ] Other: 

**Why:** B gives the reader the same information (an untagged rule means a human has to check it) with much less noise. ADR-0036 rejected removing all tags, which is C, not B.

### G-02 · The word MUST
**Now:** CLAUDE.md says "MUST / MUST NOT and unmarked rules are mandatory", yet many rules still say MUST.
- [ ] A. Keep MUST where it is.
- [x] B. ⭐ Remove MUST from the rules, since every unmarked rule is already mandatory. Mark only the exceptions, with **SHOULD** or **MAY**.
- [ ] Other: 

**Why:** when a word carries no meaning, readers start to think the unmarked rules are weaker.

### G-03 · Feature values inside standards
**Now:** security.md holds feature values: token lifetimes, the rate-limit table, the lockout count of 5 and its 15 minutes, the 6-digit code, the Google linking steps, upload limits. Specs in `.scratch/` are committed.
- [x] A. ⭐ Keep them in the standards, which are the living reference. Specs are planning records (see SP-07).
- [ ] B. Move feature behaviour to the feature spec. Keep only the rules that apply across features.
- [ ] Other: 

**Why:** a spec is not maintained after its feature ships. If the values lived only there, they would drift.

### G-04 · `## Planned` sections *(Phase 2, decision 3)*
- [x] A. ⭐ Keep one `## Planned` section at the end of each standard.
- [ ] B. Move all planned rules into one `docs/standards/planned.md`.
- [ ] C. Delete planned rules, so that only the ADRs hold the intent.
- [ ] Other: 

### G-05 · Length and style of a regenerated standard
- [ ] A. Keep the current style.
- [x] B. ⭐ One rule per bullet, at most one clause of reason, and rationale only through ADR links. No examples, unless the rule is ambiguous without one.
- [ ] Other: 

---

## 1. CLAUDE.md

### CL-01 · Project summary line
**Now:** "deployed with Docker Compose on one AWS VM." **Fact:** the deploy, the Dockerfile and Caddy are all under Planned.
- [ ] A. Keep it.
- [x] B. ⭐ "…built to deploy with Docker Compose on one AWS VM (not deployed yet)."
- [ ] Other: 

### CL-02 · The legacy clause
**Now:** "The existing code in `src/` … predate those standards and are **legacy**." **Fact:** `user`, `media`, `notification` and `platform` were written after the standards and mostly follow them. ADR-0039 names the specific legacy pieces (`AddressMapper`, the `of(...)` factories).
- [ ] A. Keep the blanket statement.
- [x] B. ⭐ Replace it with: "Code is not a source of conventions. Where code and a standard disagree, the standard wins and that code is legacy. Change legacy only as far as the task needs. Migrating it waits until the user asks."
- [ ] C. Keep a named list of legacy areas in CLAUDE.md.
- [ ] Other: 

### CL-03 · "Other docs in `docs/` are legacy"
**Fact:** `docs/` now holds only `adr`, `agents`, `api`, `error-log` and `standards`. Nothing legacy is left there.
- [ ] A. Keep the clause.
- [x] B. ⭐ Delete it. Say that `docs/api/openapi.yaml` is generated and `docs/error-log/` is a history record, not conventions.
- [ ] Other: 

### CL-04 · "Read before you act" table
- [ ] A. Keep the table as it is.
- [x] B. ⭐ Keep it, and add two rows: [CONTEXT.md](../../CONTEXT.md) before you name a class, endpoint, table, event or error code; and the error-log README before you write an entry.
- [ ] C. Shrink it to a bare list of files.
- [ ] Other: 

### CL-05 · JDK 25 note in Commands
**Fact:** on Linux the default `java` is 21. Error 0006 ("JDK 21 cannot compile release 25") still has the status `workaround`. The Maven Enforcer guard is Planned.
- [ ] A. No note. Wait for the Enforcer.
- [x] B. ⭐ Add one line: "`./mvnw` needs JDK 25: set `JAVA_HOME` to it if `java -version` shows another version."
- [ ] Other: 

### CL-06 · Feedback loop
**Now:** (1) a bug fix starts with a failing test; (2) run the affected class after each edit, and run `./mvnw test` before the next step; (3) run `spotless:apply` and then `verify` before reporting done.
- [x] A. ⭐ Keep all three steps.
- [ ] B. Relax step 2: `./mvnw test` only before a commit.
- [ ] Other: 

### CL-07 · "Done means" checklist, copied in the PR template
- [x] A. ⭐ Keep it. CLAUDE.md is the source, and the template copies it.
- [ ] B. Make the PR template the only copy, and link it from CLAUDE.md.
- [ ] Other: 

### CL-08 · Missing agent rules *(multi)*
- [x] ⭐ Ask before adding a Maven dependency or plugin.
- [x] ⭐ Stop and ask when a spec or ticket contradicts a standard, instead of picking one.
- [x] ⭐ Use the injected `Clock` for time; never call `Instant.now()` (see CQ-08).
- [ ] Don't commit or push unless asked. The harness already enforces this.
- [ ] Other: 

### CL-09 · Size budget
- [ ] A. No limit.
- [x] B. ⭐ Keep CLAUDE.md under about 100 lines. Details live in the standards, and CLAUDE.md links to them.
- [ ] Other: 

### CL-10 · Rest of CLAUDE.md (Commands table, Agent skills section)
- [x] ⭐ Keep everything in this section that I didn't change above.
- [ ] Delete or change these items: 

---

## 2. CONTEXT.md (domain glossary)

### CX-01 · Module names inside definitions
**Now:** "Stock … owned by `inventory`", "Wishlist … owned by `engagement`", "Image … owned by `media`", "Recipient directory: `notification`'s own copy…".
- [ ] A. Keep them.
- [x] B. ⭐ Remove module names from the glossary. Ownership lives in the architecture.md module table, and the glossary stays free of implementation detail.
- [ ] Other: 

### CX-02 · "Not yet specified" fragments
**Now:** Voucher: "Scopes are not yet specified." Review: "Eligibility rules are not yet specified."
- [ ] A. Keep them.
- [x] B. ⭐ Remove them. Open questions belong in the feature spec (OD-12 already points there).
- [ ] Other: 

### CX-03 · "Suspension" means two things
**Now:** **Suspension** is defined for a User only. A Shop also has the status `SUSPENDED`, and architecture.md says "admin suspend and reinstate" for shops. The same word names two different actions.
- [ ] A. Make one generic term: "an Admin blocking a User or a Shop".
- [x] B. ⭐ Keep **Suspension** for the User. Add **Shop suspension**: an Admin hiding a Shop and blocking its selling, with no effect on the owner's account.
- [ ] C. Rename the shop action, for example to "Shop closure".
- [ ] Other: 

### CX-04 · "Confirm" is overloaded
**Now:** **Confirm** is an Image upload step, **Confirm receipt** is a Buyer action, and transactions.md and architecture.md say "COD orders confirm immediately" and "payment succeeded → confirm orders".
- [ ] A. Keep it as it is.
- [x] B. ⭐ Add **Order confirmation** (an Order accepted for fulfilment, after payment or at once for COD). Keep **Confirm** for Images only, and add "Confirm (for an Order)" to its Avoid column.
- [ ] C. Rename the Image step.
- [ ] Other: 

### CX-05 · Missing terms *(multi)*
- [x] ⭐ **Platform voucher** and **Shop voucher**. Cancellation already says "shop voucher usage", but neither term is defined.
- [x] ⭐ **Order item**. Pending review already says "an order item".
- [ ] **Shop visibility**, as its own entry (today it is a sentence inside Shop).
- [ ] Other: 

### CX-06 · Buyer definition
**Fact:** every User gets `BUYER` when the account is created (`User.java:115`, `:123`).
- [ ] A. Keep "A user acting as purchaser."
- [x] B. ⭐ "Every User, in the role of purchaser. Every User holds `BUYER` from registration."
- [ ] Other: 

### CX-07 · Engineering terms in the glossary
Terms such as "contended write path", orchestrator/writer and "Planned" are engineering vocabulary.
- [x] A. ⭐ Keep them out of CONTEXT.md. They are defined in the standard that uses them.
- [ ] B. Add a second table to CONTEXT.md for engineering terms.
- [ ] Other: 

### CX-08 · Rest of the glossary
- [x] ⭐ Keep every other term as it is.
- [ ] Change or delete these terms: 

---

## 3. Governance: standards README and ADRs

### GV-01 · When an ADR is needed *(Phase 2, decision 2)*
**Now:** "a real rejected alternative **or** a lasting trade-off."
- [ ] A. Keep it.
- [x] B. ⭐ Use the domain-modeling skill's test: all three must hold. The decision is hard to reverse, it would surprise a reader without context, and it came from a real trade-off.
- [ ] C. Go back to one ADR per change.
- [ ] Other: 

**Why:** B is stricter and matches the skill you use. A lets through small calls that only have a trade-off.

### GV-02 · ADR numbering *(Phase 2, decision 10)*
- [x] A. ⭐ Keep `draft-<slug>.md`, numbered when it merges into the base branch.
- [ ] B. Number the ADR when you create it, and renumber it at merge if two collide.
- [ ] Other: 

### GV-03 · ADR format and amendments
**Now:** sections Context, Decision, Rejected alternatives and Consequences. An ADR changed in part gets an `Amended by` line and a dated `## Note`. ADR text is never rewritten.
- [x] A. ⭐ Keep it.
- [ ] B. Allow in-place edits, since git history keeps the old text.
- [ ] Other: 

### GV-04 · One-line ADRs (0024, 0025, 0033, 0034, 0035)
- [x] A. ⭐ Leave them as history.
- [ ] B. Mark the edge-only ADRs (0025, 0033) `Superseded by ADR-0037`.
- [ ] C. Delete them.
- [ ] Other: 

### GV-05 · One commit per decision
**Now:** the commit that makes a decision updates every document it invalidates.
- [x] A. ⭐ Keep it.
- [ ] B. Relax it to "the same PR".
- [ ] Other: 

---

## 4. open-decisions.md: decide now, or keep open?

### OD-04 · Seller registration endpoint
- [x] A. ⭐ Keep it open until the `shop` spec is written, because the shape depends on whether the Shop is created in the same call.
- [ ] B. `POST /api/v1/me/seller-registration` with an empty body. It is idempotent: a User who is already a `SELLER` gets 200 again.
- [ ] C. Same path, with the Shop's name and slug in the body, so the Shop is created in the same call.
- [ ] Other: 

### OD-05 · Rate limits for review creation, checkout and Caddy
- [x] A. ⭐ Keep it open until those features are specified.
- [ ] Other (give the values): 

### OD-07 · CORS production allowlist
- [x] A. ⭐ Keep it open until the frontend domain is known.
- [ ] Other (give the origins): 

### OD-08 · Production email provider
- [ ] A. Keep it open.
- [x] B. ⭐ Amazon SES over SMTP. It is in the same AWS account, so the existing `spring-mail` setup works.
- [ ] C. Resend or Postmark.
- [ ] Other: 

### OD-09 · How a new `SELLER` role reaches the token
- [x] A. ⭐ The seller-registration response returns new tokens with the role in them.
- [ ] B. The client calls refresh.
- [ ] C. Keep it open together with OD-04.
- [ ] Other: 

### OD-10 · Demo seeder profile
- [ ] A. Run it under `local`.
- [x] B. ⭐ A separate `demo` profile, combined as `local,demo`, so that a normal local start doesn't seed 1,500 products.
- [ ] Other: 

### OD-11 · The "OD-11: no record" line
- [x] A. ⭐ Keep it, because IDs are stable.
- [ ] B. Delete it.
- [ ] Other: 

---

## 5. architecture.md

### AR-01 · Planned modules in the module table
- [x] A. ⭐ Keep all 17 rows, with the Status column.
- [ ] B. Move the planned rows under `## Planned`.
- [ ] C. Drop the planned modules and keep only their ADRs.
- [ ] Other: 

### AR-02 · Scope of the planned modules *(multi: tick a module to DROP it from the plan)*
- [ ] `demo` (seed data through the modules' APIs)
- [ ] `recommendation` (its algorithm is undecided)
- [ ] `engagement` (wishlist and follows)
- [ ] `storefront` (an event-fed read model)
- [x] ⭐ Drop none of them.
- [ ] Other: 

### AR-03 · Module edges *(Phase 2, decision 4)*
**Now:** the table is the source of truth until Phase 4. After that, `allowedDependencies` in `package-info.java` is.
- [x] A. ⭐ Keep it.
- [ ] Other: 

### AR-04 · Web package per audience
**Now:** `web.buyer`, `web.seller` and `web.admin`. **Fact:** signed-out `/api/v1/auth/**` controllers live in `web.buyer`.
- [x] A. ⭐ Keep the three packages. Signed-out and public endpoints go in `web.buyer`, and the rule says so.
- [ ] B. Add `web.auth` for signed-out flows and `web.public` for public reads.
- [ ] Other: 

### AR-05 · Non-`*Service` classes in `service`
**Fact:** about 25 classes in `service` have no suffix rule: `ImageRecords`, `RefreshTokens`, `VerificationCodes`, `SessionView`, `AdminUserSearch`, `UploadSlotSettings` and others.
- [ ] A. Leave them unspecified, as today.
- [x] B. ⭐ A record a service returns ends in `View`. A `@ConfigurationProperties` class ends in `Properties` and lives in `config`. Anything else is named for what it is.
- [ ] C. A full suffix catalogue. Phase 2 rejected this.
- [ ] Other: 

### AR-06 · Naming the writer in the orchestrator/writer pattern
**Now:** "Existing names stay as they are" (`AccountService`, `ImageRecords`).
- [ ] A. No naming rule.
- [x] B. ⭐ A new writer is named `*Writer`, for example `SessionWriter`. Existing names stay.
- [ ] C. Both halves end in `*Service`.
- [ ] Other: 

### AR-07 · Feature sub-packages in `service` (at about 15 files)
- [x] A. ⭐ Keep it.
- [ ] B. Make them mandatory per feature.
- [ ] C. No sub-packages.
- [ ] Other: 

### AR-08 · Numbered layering rules 1–20
- [x] A. ⭐ Keep the numbers, because they match the `ArchitectureRulesTest` method names. Retire rule 6 in Phase 4 and never reuse its number.
- [ ] B. Collapse the rules that the layer table already implies (1, 3, 4, 5, 13, 14).
- [ ] Other: 

### AR-09 · Missing rule: changing an event record
**Why ask:** pending events are stored as JSON in the publication registry. If a deploy renames or removes a field, a pending publication can no longer be read, and that delivery is lost.
- [ ] A. No rule.
- [x] B. ⭐ Once an `*Event` record is merged into `main`, it changes only by adding fields. A breaking change is a new event type.
- [ ] Other: 

### AR-10 · Rest of architecture.md
This covers: `shared` is OPEN; the public API lives in the root package; the cross-module rules (synchronous `*Api` calls, events, idempotent listeners, no broker); exceptions to rules 17 and 18 need an ADR; rule 19 (only `platform` reads `SecurityContextHolder`); typed IDs in `shared.id`; caching (none by default, Caffeine only when a measurement justifies it, no Redis).
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 6. api.md

### API-01 · Path prefixes
**Fact:** `/api/v1/auth/**` exists (register, login, refresh, password reset), but the prefix list doesn't mention it.
- [x] A. ⭐ Add `/api/v1/auth/...` for signed-out authentication flows.
- [ ] Other: 

### API-02 · Plural nouns in paths
**Fact:** `/me/password`, `/me/email-verification` and `/auth/password-reset` are singular.
- [x] A. ⭐ Use plural kebab-case for collections, and singular for a singleton the caller has exactly one of (`/me/password`, `/me/profile`).
- [ ] B. Plural everywhere.
- [ ] Other: 

### API-03 · Slug addressing for product and shop pages (catalog and shop are not built)
- [ ] A. Keep it as an in-force rule.
- [x] B. ⭐ Move it to `## Planned`.
- [ ] Other: 

### API-04 · Missing rule: status codes by kind of call
**Fact:** the code returns 201 twice and 204 ten times, but no rule covers this.
- [ ] A. No rule.
- [x] B. ⭐ A create returns 201 with the body. An update returns 200 with the body. A delete, or an action with no result, returns 204. No `Location` header.
- [ ] C. Same as B, plus a `Location` header on 201.
- [ ] Other: 

### API-05 · Missing rule: PUT and PATCH
**Fact:** there is one `@PutMapping` and no `@PatchMapping`.
- [x] A. ⭐ PUT replaces the whole editable resource. PATCH is not used until a real partial-update need appears.
- [ ] B. Use PATCH with JSON Merge Patch for partial updates.
- [ ] C. No rule.
- [ ] Other: 

### API-06 · Pagination
**Fact:** offset pagination is built and tested. Keyset pagination is for buyer feeds, which are not built.
- [x] A. ⭐ Keep the offset rules, `size` (default 20, at most 100) and the sort whitelist in force. Move keyset to `## Planned`.
- [ ] B. Keep both in force.
- [ ] Other: 

### API-07 · Unknown JSON properties in requests
- [x] A. ⭐ Ignore them (the Spring default), and write this down.
- [ ] B. Reject them with 400 `MALFORMED_REQUEST`.
- [ ] Other: 

### API-08 · Table of cross-cutting error codes
- [x] A. ⭐ Keep the table. Agents read it while they code.
- [ ] B. Delete it and point to `PlatformErrorCode` and the OpenAPI enum.
- [ ] Other: 

### API-09 · Rest of api.md
This covers: URI versioning; nesting one level deep; state transitions as `POST …/cancel`; separate DTOs per audience; no envelope; camelCase fields; ISO-8601 UTC timestamps; the Money shape; enums in `UPPER_SNAKE`; nulls written out, not omitted; Problem Details, with `code` as the identity; the error-code catalog rules; Bean Validation at the controller; the OpenAPI drift rules.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 7. persistence.md

### PE-01 · What "merged" means for editing a migration
**Now:** a migration is frozen once it is merged into `main`. **Fact:** `feat/accounts-and-auth` is a long-lived integration branch, and `fix/*` branches build on its migrations.
- [ ] A. Frozen once it is in `main`.
- [x] B. ⭐ Frozen once it is merged into any shared branch (`main`, or an integration branch that other branches build on).
- [ ] Other: 

### PE-02 · Expand/contract before any production exists
- [ ] A. ⭐ Keep it in force, because `main` is always deployable.
- [x] B. Move it to `## Planned` until the first production deploy.
- [ ] Other: 

### PE-03 · Audit columns `created_by` and `updated_by` *(Phase 2, decision 14)*
- [x] A. ⭐ Keep them on aggregate roots.
- [ ] B. Drop them. Keep `created_at`, `updated_at` and `version`.
- [ ] Other: 

### PE-04 · Rules about unbuilt things
These are the `Money` `@Embeddable`, full-text search with `unaccent` and `pg_trgm`, the variant-option tables, and the product and shop statuses in Deletion.
- [x] A. ⭐ Move them to `## Planned`. Keep the general deletion rules in force.
- [ ] B. Keep them in force.
- [ ] Other: 

### PE-05 · Lombok on entities
**Fact:** all 9 entities use `@Getter` and `@NoArgsConstructor(PROTECTED)`. None uses `@RequiredArgsConstructor`. All carry `@SuppressWarnings("NullAway.Init")` with a comment.
- [ ] A. Keep the current list.
- [x] B. ⭐ Allow only `@Getter` and `@NoArgsConstructor(access = PROTECTED)`, created through a static factory or an explicit constructor. Write down the `NullAway.Init` suppression as the standard pattern.
- [ ] Other: 

### PE-06 · Missing rule: index every foreign key
**Why ask:** PostgreSQL doesn't index a foreign-key column by itself. Today only cross-schema UUID references are required to have an index.
- [x] A. ⭐ Add: every foreign-key column inside a schema has an index (`ix_…`), unless a unique or primary key already covers it.
- [ ] B. No rule.
- [ ] Other: 

### PE-07 · Missing rule: string column lengths
**Fact:** `email varchar(254)` matches `@Size(max = 254)`.
- [x] A. ⭐ A length-limited string is `varchar(n)` with the same `n` as the DTO's `@Size(max)`. Unlimited text is `text`.
- [ ] B. Always `text`, with a `CHECK` on the length.
- [ ] C. No rule.
- [ ] Other: 

### PE-08 · Rest of persistence.md
This covers: a schema per module; no cross-schema foreign keys; migration file naming and location; reference data shipped as migrations; `ddl-auto=validate`; plural snake_case names; constraint prefixes; UUIDv7 keys; the types table (`timestamptz`, `varchar` with `CHECK` instead of PG enums, `jsonb` only for opaque data); no generic soft delete; orders, payments and reviews never deleted; no audit trail; all associations `LAZY`; ID-based `equals`; one repository per aggregate; `findAll` only with paging; explicit fetch plans; fragments for dynamic queries; open-in-view off; batch size.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 8. security.md

### SE-01 · Refresh-token reuse with no grace window
**Now:** two concurrent refreshes with the same token count as reuse and revoke the Session. Clients must refresh one at a time.
- [x] A. ⭐ Keep it: simpler and stricter.
- [ ] B. Add a short grace window (about 10 s) in which the same old token returns the same new pair. This forgives browser tabs that race each other.
- [ ] Other: 

### SE-02 · Operator SQL inside the admin bootstrap rule
**Now:** the rule includes `DELETE FROM identity.user_roles WHERE …`.
- [ ] A. Keep it.
- [x] B. ⭐ Keep the rule. Move the operator steps to `docs/runbooks/admin.md` and link to it.
- [ ] Other: 

### SE-03 · "Seller shop ID comes from the principal" (shop is not built)
- [x] A. ⭐ Move it to `## Planned`.
- [ ] B. Keep it in force.
- [ ] Other: 

### SE-04 · Masking PII in logs
**Now:** "A log line carries PII only masked." **Fact:** no masking helper exists, and the current logs carry only IDs and counts.
- [ ] A. Keep it as it is.
- [x] B. ⭐ "Logs identify a User by ID, never by email, phone or address. If a value really must appear, it is masked as `t***@example.com`." This removes the need for a masking helper.
- [ ] Other: 

### SE-05 · Missing rule: password policy
**Fact:** the code enforces 8 to 128 characters (`RegisterRequest`), but no standard says so.
- [x] A. ⭐ Add: 8 to 128 characters, no composition rules (as NIST SP 800-63B recommends), and the same limits on register, change and reset.
- [ ] B. Leave it to the spec.
- [ ] Other: 

### SE-06 · Rest of security.md
This covers: the access token (15 minutes, RS256, `kid`, no PII); the refresh token (30 days sliding, stored hashed, rotated); delivery by `X-Client-Type`; Google sign-in by ID-token exchange; Email verification; HMAC-stored codes and SHA-256 reset tokens; Argon2id; secrets in events; roles; deny-by-default URL rules; `@PreAuthorize` for roles only; ownership by query scoping with a 404; the rate-limit table; client IP through `RemoteIpValve`; the login lockout and its accepted risks; the 1 MB body limit; secrets (gitleaks, JWT keys); the upload pipeline and its limits; CORS, headers, actuator and API docs; outbound timeouts; the Planned items (Caddy, SSM, MoMo IPN).
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 9. transactions.md

### TX-01 · The contradiction in QueryService
**Now:** "`*QueryService` classes are annotated `@Transactional(readOnly = true)` at class level. Command methods override it per method." A query service has no command methods.
- [x] A. ⭐ Delete the second sentence. A `*QueryService` is read-only throughout.
- [ ] B. Keep it.
- [ ] Other: 

### TX-02 · Slow CPU work inside a transaction
**Now:** the rule bans only network I/O. The orchestrator pattern already moves password hashing out.
- [x] A. ⭐ Widen the rule: no network I/O and no slow CPU work (password hashing, image processing) inside a transaction.
- [ ] B. Keep it to network I/O only.
- [ ] Other: 

### TX-03 · Event listeners that send email *(a conflict found in the code)*
**Fact:** `@ApplicationModuleListener` runs in its own transaction (`REQUIRES_NEW`). `VerificationEmailService` and `PasswordResetEmailService` send mail inside that listener, so the email goes out from inside a database transaction. That breaks "no network I/O inside a transaction".
- [ ] A. Add an explicit exception for listeners whose only database work is the event registry's own bookkeeping.
- [x] B. ⭐ Write it down as an exception with its reason: the listener holds no row locks, and the transaction exists only so the publication is marked complete. Any listener that writes business rows still follows the orchestrator/writer split.
- [ ] C. Keep the rule as it is and refactor the listeners (Phase 4).
- [ ] Other: 

**Why B:** sending the email inside the registry's transaction is what gives at-least-once delivery. A refactor would gain nothing.

### TX-04 · Rest of transactions.md
This covers: `@Transactional` only on service methods; no self-invocation; the commit, call, record pattern; orchestrator and writer; `REQUIRED` and `READ_COMMITTED`, with a comment for anything else; no `SERIALIZABLE`; unchecked exceptions; never swallow; no `@Transactional` tests; checkout under Planned.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 10. concurrency.md

### CC-01 · `FOR UPDATE SKIP LOCKED` for scheduled jobs
**Fact:** neither job (`SessionCleanupService`, `PendingImageCleanupService`) uses it. Both delete by a cutoff in one statement, or in batches.
- [ ] A. Keep "jobs claim batches with SKIP LOCKED". The current jobs break it.
- [x] B. ⭐ Narrow it: a job that claims rows and then works on them one by one claims them with `FOR UPDATE SKIP LOCKED`. A single set-based statement needs nothing more.
- [ ] C. Delete it, since ShedLock already runs a job only once at a time.
- [ ] Other: 

### CC-02 · Optimistic-lock conflicts in general
**Now:** `@Version` and the 409 `CONCURRENT_MODIFICATION` rule are under Planned, "Order". **Fact:** every aggregate root has `version`, and `ProblemDetailsAdvice` already maps optimistic-lock failures.
- [x] A. ⭐ Move it into force as a general rule: any optimistic-lock conflict returns 409 `CONCURRENT_MODIFICATION`. Only system actors retry automatically. Keep the Order state machine under Planned.
- [ ] B. Leave it as it is.
- [ ] Other: 

### CC-03 · Virtual threads
**Fact:** `spring.threads.virtual.enabled` is not set. The rule is under Planned.
- [x] A. ⭐ Keep it under Planned.
- [ ] B. Turn them on now (a config change, plus the pinning rule).
- [ ] C. Drop it: platform threads are fine at this scale.
- [ ] Other: 

### CC-04 · Rest of concurrency.md
This covers: the database is the source of truth; conditional updates carry their guard; the row count decides; idempotent state transitions and listeners; ShedLock on every `@Scheduled` job; the Planned inventory, voucher, idempotency and IPN rules.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 11. testing.md

### TE-01 · Module integration tests
**Now:** the test-types table names `@ApplicationModuleTest` as the tool. **Fact:** 1 of 92 test classes uses it. The integration tests are full-context `@SpringBootTest`.
- [ ] A. Keep it, and require it for new module tests.
- [x] B. ⭐ Describe what is true: full-context ITs are the default, and `@ApplicationModuleTest` is optional.
- [ ] Other: 

### TE-02 · Required tests
These are: bug fix, ownership 404, secured endpoint 401, contended write race test, idempotent listener, N+1 guard, pagination limits.
- [x] A. ⭐ Keep all seven.
- [ ] Drop these: 

### TE-03 · Test style
**Fact:** 89 of 92 test classes use `@DisplayName`.
- [x] A. ⭐ Keep `@DisplayName` sentences, given/when/then sections, and classes that mirror the production package.
- [ ] B. Drop `@DisplayName` and use descriptive method names.
- [ ] Other: 

### TE-04 · Coverage gate (80% line, 70% branch; config and DTO packages excluded)
- [x] A. ⭐ Keep it.
- [ ] B. Change it to: 

### TE-05 · Missing test rules *(multi)*
- [x] ⭐ Asynchronous assertions use Awaitility, never `Thread.sleep`. Awaitility is already in `pom.xml`; `Bucket4jRateLimiterTest` sleeps.
- [x] ⭐ Assertions use AssertJ only: no Hamcrest, no JUnit `assertEquals`.
- [ ] Each test creates its own data and never depends on test order.
- [ ] Other: 

### TE-06 · Rest of testing.md
This covers: the `*Test`/`*IT` split; most coverage from integration and API tests; Mockito only at module boundaries; Postgres only, no H2; test integrity (never delete, skip or weaken a test); singleton containers; truncation, not `@Transactional`; `TestClock`; PIT for information only; the Planned items.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 12. specs.md (and docs/agents/issue-tracker.md)

### SP-01 · Is a spec living or frozen after delivery?
- [ ] A. Living: every later behaviour change updates the spec.
- [x] B. ⭐ Living until its last ticket closes, then frozen as a record. Later changes update the standards and CONTEXT.md, and a new spec if needed.
- [ ] Other: 

**Why:** this matches G-03 A. Today the README's "one commit updates spec and ticket" doesn't say for how long.

### SP-02 · The Requirements → tests table in every ticket *(Phase 2, decision 9)*
- [x] A. ⭐ Keep it: one row per story, NFR and required test.
- [ ] B. Require it only for P1 stories and the required tests.
- [ ] Other: 

### SP-03 · Rest of specs.md
This covers: the 9 sections in order; P1/P2/P3 with an independent test; group tables; measurable NFRs, with "none" stated; out of scope with its owner or a reason; P1 stories cut into tickets first; the "Contended writes" line.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 13. code-quality.md

### CQ-01 · Lombok policy
**Fact:** the code uses only `@Slf4j` (in 6 files), `@Getter` and `@NoArgsConstructor(PROTECTED)`. There is no `@RequiredArgsConstructor` anywhere.
- [ ] A. Keep the ban list (`@Data` and `@SneakyThrows` banned, everything else allowed).
- [x] B. ⭐ Switch to an allow list: `@Slf4j` anywhere; `@Getter` and `@NoArgsConstructor(access = PROTECTED)` on entities. Nothing else.
- [ ] C. Remove Lombok entirely, with explicit loggers and getters.
- [ ] Other: 

### CQ-02 · DTO mapping *(Phase 2, decision 12)*
**Now:** a static `from(...)` factory on the response record; `of(...)` is legacy.
- [x] A. ⭐ Keep it.
- [ ] B. Accept both `from` and `of`.
- [ ] Other: 

### CQ-03 · Missing code rules *(multi)*
- [x] ⭐ `Optional` only as a return type, never as a field or parameter. No `Optional` field exists today.
- [x] ⭐ Javadoc on every public `*Api` type and method. Elsewhere, only when the *why* isn't obvious. Every Javadoc starts with a summary sentence (error 0003).
- [x] ⭐ Log levels: `ERROR` only for unexpected failures (the 500 path); `WARN` for recoverable abnormal states; `INFO` for one line per significant background or state event; never log and rethrow.
- [ ] Comments explain *why*, not *what*.
- [ ] Other: 

### CQ-04 · Rest of code-quality.md
This covers: Spotless with Palantir; `.editorconfig`; `-Xlint:all -Werror`; Error Prone with NullAway and `@NullMarked`; SpotBugs with FindSecBugs; no PMD, Checkstyle or Sonar; a reason comment on every suppression; DTOs and events as records; constructor injection.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 14. git.md

### GI-01 · Branch name prefixes
**Now:** `feat/`, `fix/` and `chore/` only. **Fact:** `docs/engineering-foundation` and `ticket-4-default-address` exist.
- [ ] A. Keep the three prefixes.
- [x] B. ⭐ The prefix is a Conventional Commit type (`feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `build`, `ci`, `chore`), then `/<slug>`.
- [ ] Other: 

### GI-02 · Feature integration branches
**Now:** "GitHub Flow, short-lived branches." **Fact:** `feat/accounts-and-auth` is a long-lived feature branch. `fix/*` branches merge into it, with merge commits.
- [ ] A. Strict GitHub Flow: every ticket branch is a PR to `main`.
- [x] B. ⭐ Allow one integration branch per feature spec (`feat/<feature>`). Ticket branches merge into it, and it squash-merges into `main` as one Conventional Commit.
- [ ] C. Same as B, but it merges into `main` with a merge commit, which gives up linear history.
- [ ] Other: 

### GI-03 · Missing rule: commit granularity
**Why ask:** error 0011 was a docs commit that also changed runtime config.
- [x] A. ⭐ Add: one logical change per commit, and a `docs` commit changes no runtime code or configuration.
- [ ] B. No rule.
- [ ] Other: 

### GI-04 · Rest of git.md
This covers: `main` always deployable; the intended branch protection; a worktree per parallel session; draft ADR numbering; Conventional Commits with module scopes; types; breaking-change markers; squash merge; release-please; `.gitattributes`; lefthook; the PR checklist link.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 15. delivery.md

### DE-01 · Time zone line
**Now:** "Data is stored in UTC. Clients display `Asia/Ho_Chi_Minh`." How clients display time is a client concern, and api.md already says UTC `Instant`.
- [ ] A. Keep it.
- [x] B. ⭐ Delete the line: persistence.md and api.md already cover UTC.
- [ ] Other: 

### DE-02 · Missing rule: configuration property prefix
**Fact:** 8 properties classes use `marketplace.*`, but `media.*` and `user.admin.*` don't. Phase 2 rejected a naming rule, so this question reopens it.
- [ ] A. No rule.
- [x] B. ⭐ Every custom property sits under `marketplace.<module>.*`. Rename `media.*` and `user.admin.*` in Phase 4.
- [ ] C. Use `<module>.*` instead, and rename the `marketplace.*` ones.
- [ ] Other: 

### DE-03 · Nightly PIT
- [x] A. ⭐ Keep it, for information.
- [ ] B. Delete the workflow, since no rule depends on it.
- [ ] Other: 

### DE-04 · Rest of delivery.md
This covers: a public repository with the legacy code in a private one; no `--mirror`; `noreply` emails; the 8 PR checks; the pinned Postgres 18; `traceId` on Problem Details; the profiles table; no secrets in profile files; the Planned items (Dockerfile, ECR, the OIDC and SSM deploy, the health gate, Caddy, backups, logs, tracing, metrics, the demo seeder).
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 16. Error log (the CLAUDE.md rule and docs/error-log/README.md)

### EL-01 · What gets logged *(Phase 2, decision 11)*
- [x] A. ⭐ Keep the current scope: the full template for real failures, the short template for review findings, and any entry the user asks for.
- [ ] B. Log only real failures.
- [ ] Other: 

### EL-02 · Which review findings are logged
**Now:** every finding is logged before it is reported.
- [ ] A. Every finding, before the report.
- [x] B. ⭐ Only verified findings (confirmed by a second look or by a failing test), before the report. Unverified ones are reported, not logged.
- [ ] C. Log only after the user has triaged the report.
- [ ] Other: 

**Why:** unverified review findings are sometimes wrong, and a permanent log should not keep false positives.

### EL-03 · Error-log index
- [x] A. ⭐ Keep the plan for a generated index (Phase 4), and add rows by hand until the script exists.
- [ ] B. Drop the index: the directory listing is the index.
- [ ] Other: 

### EL-04 · Rest of the error-log rules
This covers: timestamped names; entries 0001–0082 keep their names; the system clock for the time and real short SHAs; evidence captured before the fix; no secrets; history is never rewritten (`## Update <date>`); commit the entry with its fix.
- [x] ⭐ Keep it all.
- [ ] Change or delete these items: 

---

## 17. Anything else

### X-01 · New open decisions to add to open-decisions.md
- [x] None.
- [ ] Add these: 

### X-02 · Rules you want that this sheet doesn't cover
- Write them here: 

---

## After you answer

1. I read the ticked boxes, and ask only where an answer is unclear or two answers conflict.
2. On `docs/engineering-foundation` I regenerate CLAUDE.md, CONTEXT.md, the standards README and all 12 standards in one commit per file. I write the ADR changes the answers need, as drafts or amendments. Expected: an amendment to ADR-0036 if you choose G-01 B or GV-01 B, and new ADRs only where an answer meets the ADR test from GV-01.
3. Code changes the answers imply, such as renaming properties or removing the `Thread.sleep`, go into the Phase 4 list. They don't go into this docs change.
4. I present every regenerated file together with a short diff summary before anything is merged.
