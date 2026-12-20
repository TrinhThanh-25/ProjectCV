# 09: Small cleanups from the overengineering audit

**What to build:** remove copies and dead paths. One commit per item.

**Blocked by:** 02 (identity files), 04 (test seams)

**Status:** ready-for-agent

Spec: [Architecture review refactor](../spec.md)

Decisions: [decisions.md](../decisions.md) Q10.

- [ ] Merge `VerificationEmailService`, `PasswordResetEmailService`, `EmailChangeEmailService` into one `AuthEmailService` (not deployed: no pending publications to migrate).
- [ ] Delete interfaces `AccessToken`, `ImageProcessor`, `MailSender`; inject the classes.
- [ ] Move `PendingImageService.register` and `StaleImageBatches.deleteBatch` into `ImageRecords`; delete both classes.
- [ ] Replace `HeaderParameterException` and `PageParameterException` with one `ParameterException` and one handler.
- [ ] Delete `CurrentUserApi.hasRole`, its implementation, and the test cases that cover only it.
- [ ] `ProductService.replace`/`publish` use `ProductLocks.lock`.

**Contended writes:** product replace and publish (existing tests).

## Requirements → tests

| Requirement | Test |
|---|---|
| Emails still sent once per event | the three `*EmailServiceIT` |
| Bad header/page parameter → 400 `VALIDATION_FAILED` | `ProblemDetailsAdviceTest`, `PagingArgumentResolverTest`, `OffsetPagingTest` |
| Media register and stale cleanup | `UploadSlotIT`, `PendingImageCleanupIT` |
| Required test: contended write (product) | `CatalogInvariantIT` |
