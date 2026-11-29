# Optimistic locking for profile, password and review updates

The following operations now use entity versions instead of pessimistic write reads:

| Operation | Versioned entity | Read behavior |
| --- | --- | --- |
| `UserServiceImpl.updateUser` | `User` | Ordinary `findById` |
| `UserServiceImpl.changePassword` | `User` | Ordinary `findById` |
| `ReviewServiceImpl.updateReviewForOrderItem` | `Review` | Ownership-scoped query with `LockModeType.OPTIMISTIC` |

Flyway V8 adds `BIGINT NOT NULL DEFAULT 0` version columns to `users` and `reviews`.
Existing rows receive an initial version without changing their business fields.
Hibernate owns version initialization, comparison and increments; callers must not
set these fields manually. Native SQL/bulk updates to these entities must explicitly
participate in the version protocol if introduced later.

Both profile and password updates share the `User` row's version. Overlapping writes
to that row may therefore conflict even when they change different fields. Password
validation still runs against the loaded user before encoding and saving. There is
no automatic retry: a new attempt must load the latest user and validate again.

Review no longer refreshes the entity after reading it. Its optimistic query checks
the loaded version through transaction completion. The owned `images` many-to-many
collection participates in Hibernate's version tracking, including image-only edits.

`GlobalExceptionHandler` already maps Spring's optimistic locking failures to HTTP
409 with the existing `ApiError` contract. A conflict can occur during flush/commit,
after the method body has finished; the transaction must complete before the result
is treated as successful. No API version field or ETag was introduced. This protects
overlapping database transactions, not stale forms edited across separate requests.

`UserRepository.findForUpdateById` remains pessimistic for address/default selection
and missing-cart creation. Other pessimistic locking protocols remain in place.

Verification includes unit tests for normal writes and conflict propagation without
retry, plus PostgreSQL repository tests for stale detached snapshots and image-only
version increments. The repository tests use sequential writes, not parallel workers;
they do not prove broader concurrency behavior or lock ordering.

Verification results: 48 selected unit/controller tests passed (profile/password
updates, review updates, address service regression and HTTP error handling).
Seven PostgreSQL cases were attempted but could not start because Testcontainers
could not find a valid Docker environment. Image-only version increments therefore
remain unverified against PostgreSQL in this environment. The normal Maven test
lifecycle is still blocked by existing references to removed `getUserRoles` and
`getPlatformVoucher` methods in other tests; relevant test sources were compiled
separately and executed through Surefire. No development/production database was
modified, and V8 has not been applied to such a database.
