# Changelog

## 1.0.0 (2026-11-30)


### ⚠ BREAKING CHANGES

* **backend:** collection APIs return paged responses and absolute timestamps use UTC Instant values backed by TIMESTAMPTZ. Fresh database setup uses migrations V1 through V5.
* **main:** main no longer contains the Backend directory. Use codex/version-1 for backend development.
* **admin:** Unimplemented admin endpoints return HTTP 501 until their business flows are implemented.
* **admin:** Unimplemented admin endpoints return HTTP 501 until their business flows are implemented.
* **order:** Checkout requires an address and payment method in the request body. Order items no longer expose a per-item discount amount.
* **order:** Checkout requires an address and payment method in the request body. Order items no longer expose a per-item discount amount.
* **product:** ProductResponse is replaced by product card and detail response contracts.
* **product:** ProductResponse is replaced by product card and detail response contracts.
* **auth:** Facebook OAuth2 login is removed. Clients must supply a valid CSRF token for state-changing requests, including login and registration.
* **auth:** Facebook OAuth2 login is removed. Clients must supply a valid CSRF token for state-changing requests, including login and registration.
* **database:** The legacy V1-V7 migration history is replaced with a new baseline. Existing databases require an explicit migration reconciliation before using these files.
* **database:** The legacy V1-V7 migration history is replaced with a new baseline. Existing databases require an explicit migration reconciliation before using these files.

### Features

* **backend:** add media uploads and pagination ([27433b2](https://github.com/TrinhThanh-25/ProjectCV/commit/27433b24557bded3b42172c3b3d12e8ede5abc7a))
* **config:** add dev and prod environment profiles ([4491f4f](https://github.com/TrinhThanh-25/ProjectCV/commit/4491f4fdb6547abbe297250f940bba525b71c971))
* **config:** add dev and prod environment profiles ([bcf3e25](https://github.com/TrinhThanh-25/ProjectCV/commit/bcf3e25ced00aa86d6190b2f3248c94187f96293))
* **error:** centralize domain exception responses ([d891f40](https://github.com/TrinhThanh-25/ProjectCV/commit/d891f40a095a2d6ee799dd44a45efb34c04b9835))
* **error:** centralize domain exception responses ([f0abe58](https://github.com/TrinhThanh-25/ProjectCV/commit/f0abe58adf62128b6cb4e6b5c769af6f1b414e67))
* **order:** implement checkout and payment flows ([37a71da](https://github.com/TrinhThanh-25/ProjectCV/commit/37a71da05d02cdce085282ea4e5668a702ed3d0e))
* **order:** implement checkout and payment flows ([46e8601](https://github.com/TrinhThanh-25/ProjectCV/commit/46e86015e4eac4049015309e2b8050d06a12863d))
* **platform:** add Problem Details, paging, Money JSON and the security chain ([3a9e7ae](https://github.com/TrinhThanh-25/ProjectCV/commit/3a9e7ae58fc855aadf75eecb193113c8e054364b))
* **platform:** add the event publication and ShedLock tables ([56a0c5c](https://github.com/TrinhThanh-25/ProjectCV/commit/56a0c5cbc41cf5ab0b61a7a98b19f108acd699c4))
* **platform:** add the platform module and the API contract ([a55898d](https://github.com/TrinhThanh-25/ProjectCV/commit/a55898d2d652336c5cf9194bc131fc221835aeb6))
* **platform:** delete completed event publications ([816e506](https://github.com/TrinhThanh-25/ProjectCV/commit/816e5068fdb290117ef648602a7c73c23c1968eb))
* **shared:** add the shared kernel types ([cf8ccd3](https://github.com/TrinhThanh-25/ProjectCV/commit/cf8ccd331bea9bd98a63e049d5ff790d370f6c99))
* **shared:** add the shared kernel types ([17e650b](https://github.com/TrinhThanh-25/ProjectCV/commit/17e650b71958dca33c4af3cf00678ae27c64cbbd))
* **user:** add accounts and auth ([92adebb](https://github.com/TrinhThanh-25/ProjectCV/commit/92adebbcb4d68dcfe95258ebf122306e9674067c))
* **user:** add accounts and auth ([b5322e5](https://github.com/TrinhThanh-25/ProjectCV/commit/b5322e57ce1311fac59b55e5097a82064757ebb9))


### Bug Fixes

* **auth:** enforce CSRF and retain Google login ([61e349e](https://github.com/TrinhThanh-25/ProjectCV/commit/61e349e4edc569109f1fc937c6d1e8b2c04024c0))
* **auth:** enforce CSRF and retain Google login ([e0356d1](https://github.com/TrinhThanh-25/ProjectCV/commit/e0356d197bfd1da7cda8756db85f7ee4bf4c67b8))
* **platform:** add summary line to JwtKeyRing Javadoc ([5f497c7](https://github.com/TrinhThanh-25/ProjectCV/commit/5f497c7dd76e0bf30ec066bc6f15dd57f1e1676f))
* **platform:** expect completed event publications to be deleted ([62aedbd](https://github.com/TrinhThanh-25/ProjectCV/commit/62aedbdf677f98cbb6dc512e44bcd5aa771fb0ff))
* **platform:** state why CSRF protection is off for the stateless chains ([10242f4](https://github.com/TrinhThanh-25/ProjectCV/commit/10242f4e112fa493923decd8a6a9149ba4fc9d21))
* **user:** keep recently revoked Sessions past expiry in cleanup ([ea36b1d](https://github.com/TrinhThanh-25/ProjectCV/commit/ea36b1d2b42c7d5615670f73a0fa8c1820db2092))
* **user:** serialise a browser's refreshToken as null ([f82d298](https://github.com/TrinhThanh-25/ProjectCV/commit/f82d298e0299b35067caf914319cac22b7c58231))
* **user:** stop counting failed logins while the account is locked ([e6e6833](https://github.com/TrinhThanh-25/ProjectCV/commit/e6e68337e65352e54847ddc12b02265405ec809f))


### Documentation

* add ADR-0024 and update the API and persistence standards ([fac5af4](https://github.com/TrinhThanh-25/ProjectCV/commit/fac5af446a04cc49ec788b7a61282b5a175db5b9))
* add the error log rule to CLAUDE.md ([ca51b72](https://github.com/TrinhThanh-25/ProjectCV/commit/ca51b724d4c795a29741423ab6ef1be530e8cc98))
* allow module-less and bot commit scopes ([3f90a6f](https://github.com/TrinhThanh-25/ProjectCV/commit/3f90a6f8d580c81711842d7ba6e9d9f9571175b5))
* **backend:** add conventions and feature specs ([d274bae](https://github.com/TrinhThanh-25/ProjectCV/commit/d274baeb29c69b5628d4b53b23e641d11cad157c))
* **backend:** replace outdated notes with conventions ([6acd121](https://github.com/TrinhThanh-25/ProjectCV/commit/6acd121cd1e52d60a1e716f26c264b28d3ae95a3))
* **backend:** replace outdated notes with conventions ([3b32685](https://github.com/TrinhThanh-25/ProjectCV/commit/3b32685bd29392865f8e9e06fd54d1b9c559d1c4))
* log errors 0006 to 0011 ([d90683f](https://github.com/TrinhThanh-25/ProjectCV/commit/d90683f6e4afb3f981588d0f002ea7d0637af188))
* **platform:** update error 0002 after reboot ([53f3e89](https://github.com/TrinhThanh-25/ProjectCV/commit/53f3e8937953861cd437e39ce651c04a527860bb))
* **platform:** update error 0002 with loopback diagnosis ([efc8057](https://github.com/TrinhThanh-25/ProjectCV/commit/efc80578b547f6712c965c108b6b6b06053e2658))
* record the shared review decisions ([0afc620](https://github.com/TrinhThanh-25/ProjectCV/commit/0afc62039ff0ddf64b75045d507e0444f102c262))
* resolve error 0007 ([1091f81](https://github.com/TrinhThanh-25/ProjectCV/commit/1091f8171f8cdd061dd6fb18dbfd43f05dc782a1))
* **standards:** add spec structure and test integrity rules ([f919b52](https://github.com/TrinhThanh-25/ProjectCV/commit/f919b5279e3350be61a0b45ae38647a858d44894))
* **standards:** require conditional updates to carry their guard ([87729a2](https://github.com/TrinhThanh-25/ProjectCV/commit/87729a263340add05433e8ce12d74fbb620cf383))
* **user:** add the addresses spec and tickets ([b34743c](https://github.com/TrinhThanh-25/ProjectCV/commit/b34743cc248e1c2b472522b6d54339c6e278e68b))
* **user:** add the admin user management spec and tickets ([4a5b912](https://github.com/TrinhThanh-25/ProjectCV/commit/4a5b9120c5154ec278a2f8f5ac9ddfc0ea408712))
* **user:** add the email verification and reset spec and tickets ([f2b5fc3](https://github.com/TrinhThanh-25/ProjectCV/commit/f2b5fc310187d3bb5ee3556141b34d9c6d16295a))
* **user:** add the Google sign-in spec and tickets ([f463732](https://github.com/TrinhThanh-25/ProjectCV/commit/f463732e04ea0e4f07d53165f507770c41a190c1))
* **user:** point error log entries at the rewritten commits ([143460b](https://github.com/TrinhThanh-25/ProjectCV/commit/143460b68a59fcfdc365c3c4fee0f6b242d3b3d8))
* **user:** renumber the accounts-and-auth tickets and update the spec ([75a68e9](https://github.com/TrinhThanh-25/ProjectCV/commit/75a68e9fda34700b38f5790b5784e15013854d7d))


### Miscellaneous Chores

* **main:** move backend to the version branch ([f340bc5](https://github.com/TrinhThanh-25/ProjectCV/commit/f340bc5901e0051f2c0d6ba0d9a73e84f3c2c682))


### Code Refactoring

* **admin:** expose explicit pending endpoints ([aaefdd1](https://github.com/TrinhThanh-25/ProjectCV/commit/aaefdd1df429501562d5790d1cb2f9e09dfa993a))
* **admin:** expose explicit pending endpoints ([669ede1](https://github.com/TrinhThanh-25/ProjectCV/commit/669ede19ef920c577643d4ed47013eb35bc7652a))
* **database:** replace legacy schema migrations ([42fc41c](https://github.com/TrinhThanh-25/ProjectCV/commit/42fc41c09f9ad4c061fdbb8cb4f8848249c133d9))
* **database:** replace legacy schema migrations ([df494ed](https://github.com/TrinhThanh-25/ProjectCV/commit/df494ede2edd5753048d8a12815897e4948251c7))
* **product:** split product cards and details ([fdb95db](https://github.com/TrinhThanh-25/ProjectCV/commit/fdb95dba145e2ab8c16abf7d91f21c788c064d32))
* **product:** split product cards and details ([7280971](https://github.com/TrinhThanh-25/ProjectCV/commit/7280971108a5aa51b7253507ea3384afaa6a8621))
