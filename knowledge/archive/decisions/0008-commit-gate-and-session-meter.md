---
title: "0008 Commit Gate and Session Meter"
summary: "Superseded by ADR 0019: a local gate that blocked unreviewed commits of 8+ files on main, plus the per-agent usage meter, which is still in use."
kind: decision
status: superseded
superseded_by: knowledge/decisions/0019-equal-agent-parity.md
updated: 2026-12-22
---

# 0008 Commit Gate and Session Meter

> **Superseded by [ADR 0019](../../decisions/0019-equal-agent-parity.md); the gate was removed on 2026-12-22.** `main` moves only through pull requests passing CI, so `tools/commit-gate.ps1`, the review queue and the local merge gate are gone, and `.githooks/prepare-commit-msg` refuses a Claude session's commits on `main`, within the limits listed in [Git, Branches & PRs](../../guides/git-and-prs.md). The session usage meter below is still in use: [Model Routing](../../maintainer/model-routing.md). Kept in `knowledge/archive/decisions/` as a historical record.

## Context

Early multi-file commits on `main` bypassed quality checks while noisy per-message "N files changed" notices were ignored. The maintainer also wanted visibility into which agents consumed subscription usage limits over time.

## Decision

- **Pre-commit hook guard (`tools/commit-gate.ps1`):** Runs inside `.githooks/pre-commit` for Claude sessions (`CLAUDECODE=1`). Blocks commits of 8+ non-ignored files on `main` unless a fresh `model-router:reviewer` PASS is recorded (or the author says "skip the review"), and blocks if a routed repo session launched without plugins loaded (`B-061`). Generated paths in `.claude/commit-gate.json` (`reference/dumps/**`, `reference/modlist.csv`, `minecraft/mods/.index/**`) do not count toward the limit.
- **Debugging norm:** Step-by-step debugging in held context stays in the main session; escalate to an analyst after a failed fix.
- **Session usage meter:** Tracks per-agent share of the subscription percentage limit over session, day, and week views.

## Consequences

- Prevents accidental unreviewed bulk commits on `main` even if a desktop spare process fails to load plugins.
- All normal work flows through feature/task branches and GitHub PRs ([ADR 0019](../../decisions/0019-equal-agent-parity.md)).

## Revisit If

- The local gate blocks legitimate branch commits or the session meter diverges from `.claude/routing-decisions.jsonl`.

## Sources

- Archived v1 ADR: [0008-commit-gate-and-session-meter.md](../decisions-v1/0008-commit-gate-and-session-meter.md); `claude-mods` `ARCHITECTURE.md` sections 9 & 12.
