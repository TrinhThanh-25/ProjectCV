# The nightly PIT run mutated nothing and could not run the media tests

- **Date/time found:** 2026-12-05 09:40 (+07:00)
- **Status:** resolved
- **Severity:** low
- **Module / feature:** build / CI (S2)
- **Found by:** the standards review of the tests, build and CI (`.scratch/standards-review/full-review-tests-build-ci.md`), on `feat/accounts-and-auth`
- **Fixed by:** `fa750bc` ci(build): fix the drift check, nightly PIT targets and the coverage and OpenAPI standard tags

## What
The PIT profile targeted only the `order`, `inventory` and `promotion` entity packages, none of which exist, so the nightly run mutated nothing (`failWhenNoMutations` is false, so it never failed). The nightly job also did not install libvips, which `VipsImageProcessorTest` needs.

## Root cause
The profile was written for modules planned for later, and an empty run was made not to fail, so the gap stayed silent.

## Fix
Targets are now the entity and service packages of the `user` and `media` modules, and `nightly-pit.yml` installs `libvips42t64` like the PR jobs. Not run here: PIT runs nightly in CI.

## Lesson
A tool that is allowed to find nothing needs a periodic look at whether it finds anything.
