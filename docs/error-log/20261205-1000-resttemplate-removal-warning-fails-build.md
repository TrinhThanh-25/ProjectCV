# The build failed on RestTemplate "marked for removal" under -Werror

- **Date/time found:** 2026-12-05 10:00 (+07:00)
- **Date/time resolved:** 2026-12-05 10:05 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / google-sign-in (JWKS verifier)
- **Related issue / spec:** none
- **Related commits:**
  - Introduced by: uncommitted working-tree change on `feat/accounts-and-auth` (JWKS connect and read timeouts), snapshotted in `c923275`
  - Fixed by: `d01d4da` fix(user): suppress the RestTemplate removal warning so the build compiles
- **Related branch / PR:** `claude/fix-user-module-review-262f09`

## What occurred
The first `./mvnw verify` on the review baseline stopped at compile:

```text
[WARNING] .../JwksGoogleIdTokenVerifier.java:[37,37] org.springframework.web.client.RestTemplate in org.springframework.web.client has been deprecated and marked for removal
[ERROR] COMPILATION ERROR : warnings found and -Werror specified
```

## Evidence
Reproduced with `./mvnw -o compile` on commit `c923275`. `-Werror` turns the deprecation-for-removal warning into an error.

## Root cause
`NimbusJwtDecoder.withJwkSetUri(...).restOperations(...)` takes a `RestOperations`, so setting the JWKS timeouts needs a `RestTemplate`, which Spring 7 deprecates for removal.

## Risks it brings
None at runtime. The build was red, so no change could be verified.

## How we solved it
`@SuppressWarnings("removal")` on the constructor, with a comment saying why. Moving to a `RestClient` needs a different decoder wiring and is a separate change.

## Code before
```java
public JwksGoogleIdTokenVerifier(String jwksUri, Duration connectTimeout, Duration readTimeout) {
```

## Code after
```java
@SuppressWarnings("removal")
public JwksGoogleIdTokenVerifier(String jwksUri, Duration connectTimeout, Duration readTimeout) {
```

## Prevention / lessons
Run `./mvnw verify` before snapshotting uncommitted work. The `RestTemplate` use should move to the Spring Security `RestClient`-based JWK source when one is available.

## Verification
`./mvnw -o compile` and `./mvnw verify` compile cleanly.
