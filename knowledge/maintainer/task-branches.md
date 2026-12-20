---
type: Playbook
title: Task branches and Pull Request workflow
summary: Unified worktree and GitHub Pull Request workflow for Claude Code, Antigravity, and contributors, plus optional pre-PR reviews and KubeJS linting.
tags: [git, workflow, review, kubejs]
status: active
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T02:37:09Z }
files: [../../tools/task.js, ../../tools/verify.js, ../../tools/kubejs-lint.js, ../../.githooks/pre-commit]
---

# Overview

Every agent (Claude Code, Antigravity, or external contributor) follows the same branch-and-PR workflow on `acemagex/Faetouched`. Direct commits and local merges into `main` are retired; GitHub Branch Protection and GitHub Actions CI (`verify` + `gradle`) enforce the merge gate uniformly.

> For the pre-GitHub local review-queue and `task.js merge` build history (B-048 through B-153), see [archive/playbooks/task-branches-legacy.md](/archive/playbooks/task-branches-legacy.md).

# A task, step by step

1. **Claim an issue and create a worktree:**
   ```bash
   node tools/task.js gh-new <issue#>
   ```
   This fetches `origin/main`, creates `.tasks/gh-<N>` on branch `task/gh-<N>-<slug>`, labels the GitHub Issue `status:in-progress`, and syncs Project #1 (`Status` and `Readiness` → `In Progress`). For un-issued maintenance, branch `feat/`, `fix/`, `docs/`, `chore/`, or `refactor/` from `main`.
2. **Work inside the worktree without `cd`:**
   Use absolute paths or `git -C <worktree>` so your shell session never holds a directory handle on `.tasks/gh-<N>` and never leaks edits into the live Prism instance (`main`).
3. **Verify before pushing:**
   ```bash
   node tools/verify.js --changed
   ```
   When editing `suite/` or `fixes/`, also run `./suite/gradlew -p suite build` or `./fixes/gradlew -p fixes build`.
4. **Push and open a Pull Request:**
   ```bash
   node tools/task.js gh-pr <issue#>
   ```
   This verifies the worktree is clean, runs `tools/verify.js --changed`, pushes the branch, and opens a PR with `Closes #<issue#>`.
5. **Reviews & merging:**
   - GitHub Actions runs both required checks (`Verify docs, IDs, lint, schemas & hygiene` and `Build & test suite + fixes (JDK 21)`).
   - `main` uses `required_approving_review_count: 0` so the solo maintainer can merge verified agent PRs cleanly without GitHub's self-approval block; external fork PRs still require maintainer merge.
   - Local `model-router:reviewer` and `tools/review-queue.js` remain available as **optional pre-PR quality checks** for large or risky changes, no longer as a hard merge gate.
6. **Clean up after merge:**
   Pull `main` in the main instance, then remove the merged worktree and local branch safely:
   ```bash
   node tools/task.js gh-remove <issue#> --yes
   ```

Check active worktrees, open PRs, and `status:in-progress` / `agent-ready` issues anytime with `node tools/task.js gh-status`.

# The KubeJS linter

`tools/kubejs-lint.js` catches vanilla method calls that KubeJS 7 renames or hides (using the table in `reference/kubejs-remaps.json`, rebuilt via `node tools/kubejs-lint.js --build-table` after a KubeJS update).

- Runs automatically in `.githooks/pre-commit` on staged scripts (warnings only) and in `node tools/verify.js`.
- Silence verified false positives with `// kubejs-lint-ignore <name>: <why>`.

# Limits and open questions

- **Ignored runtime files exist only in the main Prism folder:** Mod jars (`minecraft/mods/`), `reference/source/`, and `node_modules` live in the main instance, not in `.tasks/` worktrees. `tools/jar.js` falls back to the main folder's `minecraft/mods/` automatically; Gradle builds in `suite/` and `fixes/` resolve dependencies from Modrinth Maven without local jars.
- **Run a worktree's own tools:** Execute `<worktree>/tools/verify.js` (or `<worktree>/tools/suite.js`) by absolute path so you test the branch's code rather than `main`'s.
- **Legacy local commands:** `tools/task.js merge` and `tools/commit-lines.js` on `main` refuse on `acemagex/Faetouched` by default and direct callers to Pull Requests (`--legacy` / `--allow-main` remain only for offline tests).
