# Antigravity Notes

[AGENTS.md](AGENTS.md) holds the universal rules for every agent. Antigravity and Claude Code have **equal workflow authority**: both claim issues with `node tools/task.js gh-new <issue#>` (`task/gh-<N>-<slug>` in `.tasks/gh-<N>`), run `node tools/verify.js --changed`, push feature branches, manage GitHub Issues/Projects via `gh`, and open Pull Requests via `node tools/task.js gh-pr <issue#>`.

- **Asking the author (their rule, 2026-12-22):** use a selector menu where the app has one, one question after the other, with "other" as the last option. Otherwise number the questions and letter the options, so they can answer `1. A, 2. B, 3. A`.
- **Reviews & merging:** GitHub Branch Protection + CI (`checks.yml`: `verify` + `gradle`) enforce the merge gate uniformly (`required_approving_review_count: 0` for solo-maintainer parity; external fork PRs still require maintainer merge). Never commit directly to `main`.
- **Commits:** End commit messages with `Co-Authored-By: Antigravity <model name> <noreply@antigravity.invalid>`.
- **Verification:** Run `node tools/verify.js --changed` (or `--ci`) before pushing or opening a PR. Confirm every Minecraft/mod registry ID with `node tools/id-check.js`.
- **Universal safety guard (`tools/agy-guard.js`):** Blocks secret-file reads, force-pushes/history rewrites, `--no-verify` hook skips, destructive `reset --hard` / `clean -f`, direct commits to `main`, and direct pushes to `main`. Feature-branch commits, feature-branch pushes, `git pull`, merging `main` into a feature branch, and `gh` issue/PR commands are all permitted.
- **Shell (Windows):** PowerShell 5.1 by default (no `&&`, no Python — use Node.js; delete files with `tools/recycle.ps1`; read mod jars with `node tools/jar.js`).
- **Maintainer-only local automation** (`.board/`, delegated runs): see `knowledge/maintainer/`.
- **Generated stamps (when used):** `generated: { by: antigravity/<model slug>, at: <UTC ISO timestamp> }`.
