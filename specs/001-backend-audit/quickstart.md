# Audit Execution and Validation Guide

Run these steps during the later audit, not during planning. Work from the repository root.
Use [plan.md](plan.md) for risk groups and [contracts/reporting.md](contracts/reporting.md)
for deliverables. Do not implement recommendations or add/modify tests.

## 1. Baseline and prerequisites (G0)

Record actual branch/revision, dirty/untracked paths, and hashes of protected source/tests,
migrations, pom.xml, wrapper configuration, Dockerfile, compose.prod.yml and constitution.
Include untracked application files. Do not reset/stash/revert user work. Save safe evidence
under audit/evidence using a unique baseline/run ID. A later user change is reported, not undone.

Read-only command examples (PowerShell):
~~~powershell
git branch --show-current
git rev-parse HEAD
git status --short
java -version
.\mvnw.cmd -version
docker version
~~~

JDK must match Java 25. Wrapper distribution is Maven 3.9.16 at the inspected baseline.
Version checks may need wrapper download permission/network; report failure honestly.
Do not print environment variables wholesale or read real .env/credentials files.

Inspect pom.xml, effective plugin configuration if available, all test-class annotations and
their inherited support. Source discovery is the initial manifest; actual Maven XML reports
must reconcile what ran. Capture build/dependency failures separately from failing assertions.

## 2. Isolation gate before each selected class

- Verify test profile, ServiceConnection and disposable postgres:18-alpine. Do not supply
  dev/prod JDBC URLs or override Testcontainers with a shared DB. Flyway creates schema;
  ddl-auto remains validate. Existing ServiceIntegrationSupport guarded cleanup operates
  only against its Testcontainers JDBC URL; inspect it, do not reproduce deletion manually.
- Do not start compose.prod.yml or the production application. Existing random-port E2E
  servers are allowed only within the selected isolated test lifecycle.
- Review external calls. application-test.properties sets S3 endpoint localhost:4566, but
  an arbitrary listening service there is not proof of isolation. Presigning/client construction
  and actual get/head/copy/delete are different. Block unsafe classes rather than edit beans,
  security filters, profiles, dependencies or mock setup.
- Supplied OIDC claims and mocked handlers do not call or verify Google. No live provider
  flow or payment gateway is authorized. Storage/network effects require already-controlled
  disposable infrastructure used by the unchanged existing test; absent infrastructure is a gap.
- Exclude concurrency tests by inspected behavior, not filename alone. Do not enable parallel
  test execution. Existing JUnit ResourceLock protects fixture sharing; it is not business
  concurrency verification. Run batches sequentially.
- Do not use global prune/cleanup commands, remove unrelated containers or reset shared data.

A class that fails this gate is listed blocked with its missing prerequisite and source
references. Continue source review and other safe classes.

## 3. Select and run existing tests per group

Create a manifest of exact selected classes/methods and rationale before each run. Every
command below is a pattern/example contingent on the isolation gate, not proof of execution.

Unit/slice example for G1:
~~~powershell
.\mvnw.cmd -B "-Dtest=AuthenticationControllerTest,CookieBearerTokenResolverTest,CustomJwtAuthenticationConverterTest,UserValidatorTest" test
~~~

Repeat with actual inspected class lists for each plan group. Do not invent class names.
Common/converter/validator tests belong to consumer groups and G5. Missing existing tests
are reported; no new tests are written. No tests discovered is a failed selection, not a pass.

Targeted integration example that avoids rerunning every unit test:
~~~powershell
.\mvnw.cmd -B "-Dit.test=AuthServiceIT,AuthenticationControllerIT,MeControllerIT,AddressServiceIT" test-compile failsafe:integration-test failsafe:verify
~~~

G2 candidate examples to inspect/select: CartServiceIT, CartControllerIT, CheckoutServiceIT,
OrderServiceIT, OrderControllerIT, PaymentServiceIT and the existing promotion/catalog
repository/service classes. G4 candidates include existing shop/engagement/shipping tests.
Add exact classes to manifests after reviewing their dependencies and assertions.

Later E2E batch:
~~~powershell
.\mvnw.cmd -B "-Dit.test=UserFlowIT,CheckoutPaymentFlowIT" test-compile failsafe:integration-test failsafe:verify
~~~

Default full verification is appropriate only after every discoverable class is inspected
and cleared for isolation and nonconcurrency:
~~~powershell
.\mvnw.cmd -B verify
~~~

The inspected Failsafe includes only *RepositoryIT.java, *ServiceIT.java,
*ControllerIT.java and *FlowIT.java. For example JwtCookieServiceIT matches *ServiceIT.
Other IT names or tests outside these includes must be explicitly reconciled and selected
with it.test if safe; do not modify pom.xml to broaden discovery. Surefire defaults must be
confirmed from the effective configuration rather than inferred solely from a Test suffix.
Do not suppress fail-if-no-tests errors or silently skip failures.

Save exit code plus report XML and sanitized log references per run. Surefire results are in
target/surefire-reports; Failsafe in target/failsafe-reports. Copy needed per-run evidence before
later runs overwrite it. Distinguish a stale old report from the current run by timestamps/run
manifest. Do not run clean merely to conceal stale evidence; identify the actual run output.
Use a new run ID for justified retries. Do not repeat passing suites without a new evidence need.

## 4. Review scenarios and expected audit outputs

- Pick profile omission/null/avatar and address-default cases from spec F. Trace current
  DTO/deserializer/converter/service behavior and exact assertions. Expected audit outcome:
  documented compliance, confirmed gap, or verification limit with provenance; no production fix.
- Trace login/logout/password/Google stale-cookie processing and linking/verified-email checks.
  Demonstrate source versus tested behavior. A malformed string called expired-token is not
  an executed signed-expiry test.
- Trace cart -> voucher/checkout -> order/payment -> stock, including snapshot/amount formulas,
  repeated requests and failure/rollback paths. Payment SUCCESS is not delivery.
- Trace media completion/expiration -> DB change -> storage copy/delete/after-commit. Report
  isolated versus unverified effects without invoking live S3.
- Reconcile every remaining scope unit, including admin stubs and non-controller shipment
  services. Do not stop after these illustrative scenarios.

## 5. Validate deliverables and finish

Verify all contracts/reporting.md files, IDs/links and matrices; requirement/group coverage
must resolve to inventory IDs. Check every finding against spec C and preserve unresolved
questions without making policy up. Validate confidence/classification/impact independently.

Report the five spec G completion dimensions with explicit counts/denominators and limitations.
Do not count blocked/skipped tests as passed, or unresolved business rules as confirmed.
Source deferrals need owner acceptance; otherwise report partial completion. Compare baseline
hashes/diff of protected files, preserve user changes, and report only authorized documentation
and disposable outputs from this audit. No test, production, migration or deployment edits.

Planning validation only: verify generated document links/structure and protected-file scope.
This plan step does not execute the commands above or claim the audit is complete.
