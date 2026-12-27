# `ImageUrlsConfiguration` reads `marketplace.media.public-base-url` with `@Value` instead of a `*Properties` class

- **Date/time found:** 2026-12-13 15:25 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** platform, media / profile-and-avatar
- **Found by:** code-review Standards axis on `feat/profile-and-avatar` (e079c4d...cc31839)
- **Fixed by:** `e706d4d` refactor(platform): bind the image base URL in platform as marketplace.images.public-base-url

## What
delivery.md says: "Every custom configuration property sits under `marketplace.`, bound by a `*Properties` class in the owning module's `config` package" *(review)*. `platform/internal/config/ImageUrlsConfiguration.java:16` reads `@Value("${marketplace.media.public-base-url}")`, but `media/internal/config/MediaProperties.java:25` already binds that property (`publicBaseUrl`). So the property is read in two places, and one of them is in a module that does not own it.

## Root cause
The fix for 20261213-1445 (the `ImageUrls` bean missing from module tests) moved the bean to `platform`. `platform` cannot see `media`'s `MediaProperties`, so the move went around the binding rule.

## Fix
The property is now `marketplace.images.public-base-url`, bound by `platform`'s `ImageProperties` and read by `ImageUrlsConfiguration`. `MediaProperties` no longer has it. `application.yml`, `.env.example`, `MinioTestcontainer`, ADR-0030 and the `shared` row in architecture.md use the new name. The whole `verify` stays green with it.

## Lesson
When a bean moves between modules, check where every property it reads is bound (delivery.md).
