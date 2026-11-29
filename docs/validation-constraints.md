# Validation and integrity constraints

This change completes the concrete gaps found when comparing current request DTOs,
entity validation and Flyway V1â€“V6. Existing field constraints and business validators
remain in place; HTTP controllers already activate request validation with `@Valid`.

## Added application constraints

| Area | Constraint | Implementation |
| --- | --- | --- |
| Login/register/change password | At most 72 UTF-8 bytes, matching the existing BCrypt/domain limit | `@Utf8Size(max = 72)`; register inherits the login field constraint |
| Refresh sessions | Expiration strictly after creation; optional revocation at or after creation | Repeatable class constraint `@TimeOrder` |
| Refresh tokens | Expiration strictly after creation; optional usage at or after creation | Repeatable class constraint `@TimeOrder` |
| Image upload | Expiration strictly after creation | `@TimeOrder` |
| Image upload | Status is PENDING, COMPLETED or EXPIRED | Standard `@Pattern` |
| Completed image upload | A nonblank final key is required | Standard `@AssertTrue` |

`@TimeOrder` compares readable `Instant` properties and reports the error on the end
property. It permits null values so that `@NotNull` remains responsible for required
fields. It compares the stored values, not the current clock: expired sessions/uploads
must remain valid historical entities. Incorrect annotation property configuration
raises a constraint declaration error rather than silently accepting data.

`@Utf8Size` permits null, with requiredness handled by `@NotBlank`. Existing character
minimums are retained. It applies to plaintext request passwords, never stored hashes.
Uniqueness and persisted-state checks remain in domain validators and the database;
they are not implemented as repository calls from Bean Validation annotations.

## Added database constraints

`V7__complete_integrity_constraints.sql` adds eight CHECK constraints:

- Order item: `line_total = unit_price_snapshot * quantity`.
- Order: discount does not exceed merchandise; payable covers shipping and does not
  exceed merchandise minus discount plus shipping. The inequality preserves the
  existing platform voucher allocation behavior.
- Payment: SUCCESS requires `paid_at`.
- Upload: known status, positive lifetime, nonblank staging key/content type and a
  nonblank final key when COMPLETED.

These are additive `NOT VALID` checks: PostgreSQL enforces them for new inserts and
updates without scanning or changing historical rows. Updating a historically invalid
row can therefore fail even when the changed field is unrelated. Existing rows must
be audited and corrected through an authorized data migration before running
`ALTER TABLE ... VALIDATE CONSTRAINT ...`. No migration was applied to a development
or production database during this change.

The migration does not impose upload MIME restrictions on imported historical media.
API upload content verification remains owned by `ImageUploadValidator`.

## Verification

- Production compilation passed.
- 84 selected unit/controller tests passed, including 26 constraint tests covering
  Unicode byte boundaries, inherited request validation, temporal boundaries/nulls
  and upload states.
- The normal Maven test lifecycle is blocked during test compilation by existing
  references to removed `getPlatformVoucher`/`getUserRoles` service methods in other
  tests. Selected tests were executed directly through `surefire:test` after their
  classes had been compiled.
- Ten PostgreSQL integration cases are provided in `IntegrityConstraintRepositoryIT`.
  Execution was attempted through Failsafe but Testcontainers could not find a valid
  Docker environment; the database assertions have not run.

Cross-table rules (ownership, voucher/shop matching, shipment quantities, aggregate
sums) still belong to the existing domain services/validators. Neither a field
annotation nor a same-row CHECK proves those rules or their concurrency behavior.
ERD and logical design under `Database-Design` have been regenerated for V1â€“V7.


## Recipient phone constraints — 2026-11-21

V9 adds `ck_addresses_recipient_phone_format` and
`ck_orders_recipient_phone_snapshot_format`: exactly ten ASCII digits starting with
0, including order delivery snapshots. `char_length = 10` also rejects trailing
newlines. These CHECKs use `NOT VALID`: existing rows are left unchanged; new
inserts and updates are checked immediately, even if an update changes another
field. Invalid historical order snapshots must not be rewritten without an
approved data policy.

Before validating on an existing database, an authorized rollout should audit the
IDs below and decide how to handle invalid legacy rows. These statements are
provided for manual review; they have not been run against dev/production.

```sql
SELECT id FROM addresses
WHERE NOT (char_length(recipient_phone) = 10 AND recipient_phone ~ '^0[0-9]{9}$');
SELECT id FROM orders
WHERE NOT (char_length(recipient_phone_snapshot) = 10
           AND recipient_phone_snapshot ~ '^0[0-9]{9}$');

-- Run only after the historical data has been reviewed and the rollout approved.
ALTER TABLE addresses VALIDATE CONSTRAINT ck_addresses_recipient_phone_format;
ALTER TABLE orders VALIDATE CONSTRAINT ck_orders_recipient_phone_snapshot_format;
```

No existing migration was edited and no live database was migrated by this change.

Verification for V9: `IntegrityConstraintRepositoryIT` passed all 21 cases on
PostgreSQL 18 Testcontainers, including invalid address/snapshot SQL writes,
newline rejection, valid snapshot updates and NOT VALID metadata. V1–V9 applied
successfully to disposable databases. This supersedes the older infrastructure
limitation above for this selected repository suite; it is not a production rollout.
