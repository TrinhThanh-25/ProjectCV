# Decide whether the repository goes public for SonarQube Cloud

Type: grilling
Status: resolved
Blocked by: 02, 04
Map: [Backend rebuild](../map.md)

## Question

This resolves open decision 11 in `docs/standards/open-decisions.md`. `code-quality.md` makes the SonarQube Cloud quality gate a required PR check (PR check 4), and the free tier needs a public GitHub repository.

- Will the repository be public?
- If not, what replaces check 4: a paid tier, self-hosted SonarQube, or dropping the gate in favour of the other analysers and JaCoCo? Dropping or replacing the gate changes an approved standard, so it must be raised with the user explicitly.

It is blocked by [Decide where the rebuild lives in this repo](04-decide-rebuild-placement.md). The committed `.env`, the legacy logs, `certs/` and the existing history must be dealt with before anything is published. The answer feeds which PR checks run from day one in [Define the project bootstrap requirements](06-define-bootstrap-requirements.md).

## Answer

Open decision 11 is closed. The rules now live in `docs/standards/delivery.md` (Repository), recorded in [ADR-0021](../../../docs/adr/0021-public-repository-with-private-legacy-refs.md).

- **Visibility:** the repository becomes public. SonarQube Cloud's free tier and PR check 4 stay as approved, and `code-quality.md` is unchanged.
- **`main`'s history:** published as-is, with no rewrite and no fresh repository. Mitigations: confirm the old server IP is released or its instance gone, and use a GitHub `noreply` commit email from now on.
- **Legacy refs:** `legacy/reference` and `legacy-snapshot` move to a separate private repository. They are deleted from `origin`, together with the merged `version-1`, before the switch. Never use `git push --mirror`, so `refs/codex/*` stay local.
- **When:** during bootstrap, in this order: legacy removal (step one), legacy refs moved, IP checked, switch to public, then the SonarQube Cloud project and check 4 wired up.

### Follow-on edits made

- [ADR-0021](../../../docs/adr/0021-public-repository-with-private-legacy-refs.md): the repository is public, and the legacy refs live in a private repository.
- `docs/standards/delivery.md`: a new Repository section.
- `docs/standards/open-decisions.md`: item 11 deleted. The other items keep their numbers.
- [Decide where the rebuild lives in this repo](04-decide-rebuild-placement.md): a correction comment says the legacy refs move to a private repository.
- [Define the bootstrap requirements](06-define-bootstrap-requirements.md): a comment lists the ordered steps for going public.

## Comments

- From ticket 04 (2026-11-29), facts to account for before going public:
  - No `.env` was ever committed to this repository.
  - `legacy/reference` / `legacy-snapshot` is pushed to `origin` and would become public too. It holds postman collections with demo seed credentials, `data-collector/` crawler source with selectors for Shopee, Lazada and Tiki, and the legacy docs.
  - The pre-`33bbb35` history and `../../.git-projectcv-backup` haven't been inspected yet.
- (2026-11-29) History scan by a subagent, run before round 2. It covered every blob on every ref, the local `refs/codex/*` and `../../.git-projectcv-backup`.
  - **No credentials found:** no keys, tokens, private keys, certificates, `.env` or `.log` files. Config values are `${ENV}` references or dev and test placeholders. Postman holds demo credentials only.
  - **Personal and infrastructure details reachable from `main`:** the author email in every commit, an old server IP in `nginx.conf` history, the Docker Hub username and deploy path in old workflows, and a local Windows path in `CHAT_HANDOFF_OAUTH2.md`.
  - **Only on `legacy/reference` and `legacy-snapshot`:** `data-collector/` (including an SSH user, IP and key-file name in `rollback_cloud_import.py`), about 1,000 local-path leaks in `docs/test-methods.md`, postman, `scripts/` and `tools/`.
  - **`refs/codex/*` and the backup:** both are clean. The backup has no unique commits.
- Grilling log (2026-11-29). There were two rounds, and every answer followed the recommendation:
  - **Round 1:** Q1 chose a public repository over staying private with a replacement for check 4. The history scan ran in parallel.
  - **Round 2:** using the scan, Q2 published `main`'s history as-is with two mitigations. Q3 moved the legacy refs to a private repository. Q4 placed the switch in bootstrap after legacy removal. Q5 recorded it as ADR-0021 plus a `delivery.md` section. The user confirmed the summary.
  - This ticket was worked in the same session as tickets 13 and 14, at the user's request.
