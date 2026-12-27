# 0055 — The 503 for a Google key outage may cover too much and too little

- **Date/time found:** 2026-12-01 13:45 (+07:00)
- **Date/time resolved:** —
- **Status:** open (unconfirmed)
- **Severity:** low
- **Module / feature:** user / Google sign-in (key outage)
- **Related issue / spec:** `.scratch/google-sign-in/issues/04-rate-limit-and-key-outage.md`
- **Related commits:**
  - Introduced by: `36cf272` feat(user): sign in with a Google ID token
  - Fixed by: —
- **Related branch / PR:** feat/accounts-and-auth

## What occurred
Found by the Spec axis of the `code-review` skill. This rests on the reviewer's knowledge of Spring Security's `NimbusJwtDecoder`. It has not been checked against version 7.2.0 or proven by a test. `JwksGoogleIdTokenVerifier.verify` turns every `JwtException` that is not a `BadJwtException` into `GoogleKeysUnavailableException` (503). The spec promises 503 only when the keys cannot be fetched and none are cached for the token's `kid`.

```java
} catch (BadJwtException e) {
    throw new GoogleTokenRejectedException("signature");
} catch (JwtException e) {
    throw new GoogleKeysUnavailableException("Google's signing keys cannot be fetched", e);
}
```

There are two suspected gaps:
1. **Too broad.** Other `JwtException` causes, such as a `JOSEException` during verification or a claim-conversion failure, may also become 503 instead of 401.
2. **Too narrow.** Once the decoder's JWK-set cache expires, a fetch failure may refuse even a `kid` that was cached before. `GoogleKeysUnavailableIT` only covers keys that were never cached.

## Evidence
- **Logs:** n/a (review finding).
- **Failing test or command:** none yet.
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** n/a
- **Screenshots / files:** n/a

```text
JwksGoogleIdTokenVerifier.java:46-49 (above); spring-security-oauth2-jose 7.2.0
```

## Root cause
Unconfirmed. If real, the catch relies on the exception type alone, not on the cause (for example a `RemoteKeySourceException`), and relies on the decoder's default cache behaviour.

## Risks it brings
Case 1: a malformed but well-signed token answers 503 instead of 401, and the client may retry. Case 2: a short outage at Google refuses every Google sign-in, not only those with a new `kid`. Low impact either way.

## How we solved it
Not solved yet. First confirm both cases against `NimbusJwtDecoder` 7.2.0 with tests: a token whose claims fail conversion, and an outage after the cache TTL with a known `kid`. Then match on the cause and configure the JWK-set cache if needed. Close this entry as invalid if neither case reproduces.

## Code before
```java
// see above
```

## Code after
```java
// pending
```

## Prevention / lessons
Map a library's exceptions by their documented cause, not by a broad supertype, and test each mapped case.

## Verification
Pending.
