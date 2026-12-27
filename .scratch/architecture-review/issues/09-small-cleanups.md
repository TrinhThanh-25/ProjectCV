# 09: Small cleanups from the overengineering audit

**What to build:** remove copies and dead paths. One commit per item.

**Blocked by:** 02 (identity files), 04 (test seams)

**Status:** done

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q10.

- [x] Merge `VerificationEmailService`, `PasswordResetEmailService`, `EmailChangeEmailService` into one `AuthEmailService` (not deployed: no pending publications to migrate).
- [x] Delete interfaces `AccessToken`, `ImageProcessor`, `MailSender`; inject the classes.
- [x] Move `PendingImageService.register` and `StaleImageBatches.deleteBatch` into `ImageRecords`; delete both classes.
- [x] Replace `HeaderParameterException` and `PageParameterException` with one `ParameterException` and one handler.
- [x] Delete `CurrentUserApi.hasRole`, its implementation, and the test cases that cover only it.
- [x] `ProductService.replace`/`publish` use `ProductLocks.lock`.

**Contended writes:** product replace and publish (existing tests).

## Requirements → tests

| Requirement | Test |
|---|---|
| Emails still sent once per event | the three `*EmailServiceIT` |
| Bad header/page parameter → 400 `VALIDATION_FAILED` | `ProblemDetailsAdviceTest`, `PagingArgumentResolverTest`, `OffsetPagingTest` |
| Media register and stale cleanup | `UploadSlotIT`, `PendingImageCleanupIT` |
| Required test: contended write (product) | `CatalogInvariantIT` |

## Notes

- Interfaces deleted by injecting the implementing classes (`JwtAccessTokenIssuer`, `VipsImageProcessor` now public, `SmtpMailSender`), not by renaming.
- `hasRole` tests deleted: `CurrentUserApiTest.hasRole` and two assertions in `SecurityContextCurrentUserTest` covered only it. The `roleNames` test stays.
- `ParameterException` takes the Problem detail, so both responses keep their old text.
