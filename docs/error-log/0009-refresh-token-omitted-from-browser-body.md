# 0009 — `refreshToken` was left out of a browser's token response, against api.md

- **Date/time found:** 2026-11-30 23:05 (+07:00)
- **Date/time resolved:** 2026-11-30 23:49 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** user / token response (register, login, refresh)
- **Related issue / spec:** `.scratch/accounts-and-auth/issues/02-register.md`, `03-login.md`, `04-refresh-rotation-and-reuse.md`
- **Related commits:**
  - Introduced by: `b5322e5` feat(user): add accounts and auth
  - Fixed by: `f82d298` fix(user): serialise a browser's refreshToken as null
- **Related branch / PR:** `feat/accounts-and-auth`, [PR #7](https://github.com/TrinhThanh-25/ProjectCV/pull/7)

## What occurred
Found by the Standards axis of the two-axis code review of `08db8f2...HEAD`. For a browser client, the token response left the `refreshToken` key out entirely, because of `@JsonInclude(NON_NULL)`. api.md#payloads says: "Null fields are serialised as `null`, never omitted." The Javadoc admitted the exception, but there was no ADR. CLAUDE.md says changing a standard needs a superseding ADR.

```text
Browser register/login/refresh body:  {"accessToken":"…","tokenType":"Bearer","expiresIn":900}
Expected by api.md:                   {"accessToken":"…","tokenType":"Bearer","expiresIn":900,"refreshToken":null}
```

## Evidence
- **Logs:** n/a
- **Failing test or command:** none failed. The tests asserted the non-standard behaviour:
  - `RegisterAndLoginIT` lines 61 and 189: `jsonPath("$.refreshToken").doesNotExist()`
  - `RegisterAndLoginIT` line 66: `doesNotContain("refreshToken")`
  - `RefreshIT` line 75: `jsonPath("$.refreshToken").doesNotExist()`
- **Stack trace:** n/a
- **Database state:** n/a
- **Request / response:** `POST /api/v1/auth/register` with no `X-Client-Type` returns 201 with the body above, with no `refreshToken` key.
- **Screenshots / files:** n/a

```java
@JsonInclude(JsonInclude.Include.NON_NULL) @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Nullable String refreshToken
```

## Root cause
- **Trigger:** the wish to keep the browser body free of any refresh-token trace.
- **Underlying cause:** a deviation from a mandatory API standard was written down only in Javadoc and not taken through an ADR, so the review couldn't tell whether it was approved. The tests then encoded the deviation, so nothing would ever fail.

## Risks it brings
- Clients that follow the API contract see a different shape for browsers than for mobile. Generated clients may treat the key as optional on one path and required on the other.
- Unrecorded deviations become precedent for others.
- No security risk either way: the value is never in a browser body.

## How we solved it
- You chose to keep the field in the body. `@JsonInclude` and `@Schema(NOT_REQUIRED)` were removed, so a browser now gets `"refreshToken": null`.
- The tests now assert `jsonPath("$.refreshToken").value(nullValue())`. That fails if the key is missing, so it is stricter than before. The body is also checked not to contain the cookie's token value.
- security.md's token delivery section now says "The body's `refreshToken` is `null`".
- The committed OpenAPI did not change: the project marks no `required`/`nullable` fields, so `refreshToken` was already a plain optional string. The drift test passes.

## Code before
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/web/buyer/TokenResponse.java
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        @JsonInclude(JsonInclude.Include.NON_NULL) @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Nullable String refreshToken) {}
```

## Code after
```java
// file: src/main/java/com/trinhthanh/marketplace/user/internal/web/buyer/TokenResponse.java
public record TokenResponse(String accessToken, String tokenType, long expiresIn, @Nullable String refreshToken) {}
```

## Prevention / lessons
- A deviation from a MUST or unmarked rule needs an ADR before it lands, not a Javadoc note. A SHOULD deviation goes in the PR description (CLAUDE.md).
- A test should assert the standard's shape (`value(nullValue())`), not whatever the code happens to do.

## Verification
- `./mvnw -Dit.test='RegisterAndLoginIT,RefreshIT' verify`: passes (21 + 7 tests).
- `./mvnw verify` on the branch head passes: 186 unit tests and 89 integration tests.
