# ADR-0021: The repository is public, and the legacy refs live in a private repository

- Status: Accepted
- Date: 2026-11-29
- Amended by: [ADR-0038](0038-quality-gate-stack.md) (SonarQube Cloud is dropped; the repository stays public)

## Context
`code-quality.md` makes the SonarQube Cloud quality gate a required PR check (check 4), and the free tier needs a public GitHub repository. The repository is private today. A full-history scan found no credentials on any ref. It did find personal and infrastructure details in `main`'s history: the author email, an old server IP, a Docker Hub username, and a local Windows path. The legacy snapshot (branch `legacy/reference`, tag `legacy-snapshot`) carries the crawler that was moved out of the repo over terms-of-service risk, plus SSH and local-path details. Both are already pushed to `origin`.

## Decision
- The repository is public. SonarQube Cloud's free tier and PR check 4 stay as approved.
- `main`'s history is published as-is, without a rewrite. Before the switch, the old server IP is confirmed released or its instance gone. Commits use a GitHub `noreply` email.
- `legacy/reference` and `legacy-snapshot` move to a separate private repository, and are deleted from `origin` together with the merged `version-1` branch, before the switch. The repository is never pushed with `--mirror`, so local tooling refs stay local.
- Order during bootstrap: remove legacy from `main`, move the legacy refs, check the IP, switch to public, then wire up SonarQube Cloud and check 4.

## Rejected alternatives
- **Stay private:** the paid tier costs money, self-hosted SonarQube needs a server on the single VM, and dropping the gate weakens an approved standard.
- **Rewrite history (`git filter-repo`):** every SHA changes, and it protects nothing secret.
- **Fresh public repository without history:** reverses the decision to keep history on `main`.
- **Publish the legacy refs too:** exposes the crawler and the SSH and local-path details.
