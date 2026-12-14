# The `ImageUrls` bean lived in `media`, so module tests that load `identity` failed to start

- **Date/time found:** 2026-12-13 14:45 (+07:00)
- **Date/time resolved:** 2026-12-13 15:12 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** platform, media / profile-and-avatar ticket 06
- **Related issue / spec:** `.scratch/profile-and-avatar/issues/06-avatar-in-admin-user-detail.md`
- **Related commits:**
  - Introduced by: uncommitted (`AdminUserController` taking `ImageUrls`)
  - Fixed by: uncommitted
- **Related branch / PR:** `feat/profile-and-avatar`

## What occurred
`./mvnw verify` failed with 13 errors after `identity`'s admin detail started building the Avatar with `ImageUrls`. `RecipientDirectoryModuleIT` and `EmailChangeCodeMailModuleIT` (module tests of `notification` that bootstrap `platform` and `identity`) could not load the context. The later `*IT` classes then failed with refused connections. The same run on the unchanged tree was green (445 ITs). `RecipientDirectoryModuleIT` alone reproduces it.

```text
UnsatisfiedDependencyException: Error creating bean with name 'adminUserController' ...
constructor parameter 3: No qualifying bean of type 'com.trinhthanh.marketplace.shared.image.ImageUrls' available
```

## Evidence
- **Failing command:** `./mvnw -Dit.test=RecipientDirectoryModuleIT verify`, before the fix.
- **Logs:** TRACE showed `imageUrls` registered by `ImageUrlsConfiguration`, yet absent from the pre-instantiated bean list. The module test slice drops beans whose type belongs to a module that is not bootstrapped (`shared`).
- **Database state / request / screenshots:** n/a

## Root cause
The only `ImageUrls` bean was declared in `media`'s `MediaStorageConfiguration`. `identity` may not depend on `media`, and no module test of an events-only module loads `media`. Moving the bean to `platform` was not enough on its own, because Modulith's module test also omits beans of types from `shared` unless `shared` is included.

## Risks it brings
Any new module that embeds Images (ADR-0030 says every one does) would break every module test that loads it. Low likelihood of harm in production: the full application context was always fine.

## How we solved it
- `ImageUrls` is now declared once in `platform.internal.config.ImageUrlsConfiguration`, reading `marketplace.media.public-base-url`, and removed from `media`.
- The two module tests add `shared` to `extraIncludes`.
- Rejected: declaring a second bean in `identity` (duplicate bean in the full app), and adding `media` to the module tests (pulls in S3 for no reason).

## Code before
```java
// file: media/internal/config/MediaStorageConfiguration.java
@Bean
ImageUrls imageUrls(MediaProperties properties) { return new ImageUrls(properties.publicBaseUrl()); }
```

## Code after
```java
// file: platform/internal/config/ImageUrlsConfiguration.java
@Bean
ImageUrls imageUrls(@Value("${marketplace.media.public-base-url}") String publicBaseUrl) {
    return new ImageUrls(publicBaseUrl);
}
```

## Prevention / lessons
A module test of an events-only module needs `shared` in `extraIncludes` when a loaded module injects a `shared` bean. `AdminUserDetailIT.avatarMatchesTheUsersOwnProfile` guards the URLs, and the two module tests guard the wiring.

## Verification
`./mvnw -Dit.test='RecipientDirectoryModuleIT,EmailChangeCodeMailModuleIT' verify` green. `./mvnw verify` green: 276 unit and 448 integration tests.
