---
title: "0008 Commit Gate and Session Meter"
summary: Local pre-commit guard against accidental direct main commits plus per-agent usage meter; GitHub PRs and CI are now the primary equal merge gate.
kind: decision
status: active
updated: 2026-12-20
covers:
  - tools/commit-gate.ps1
  - .claude/commit-gate.json
relates_to:
  - knowledge/decisions/0019-equal-agent-parity.md
  - knowledge/maintainer/model-routing.md
---

# 0008 Commit Gate and Session Meter

> **Amended (2026-12-19, [ADR 0019](0019-equal-agent-parity.md)):** Direct commits to `main` are retired for all agents; **GitHub Pull Requests passing CI (`Verify` + `Gradle`)** are the primary equal merge gate. `tools/commit-gate.ps1` remains as a local safety guard against accidental direct `main` commits, and `model-router:reviewer` is an optional pre-PR quality check.

## Context

Early multi-file commits on `main` bypassed quality checks while noisy per-message "N files changed" notices were ignored. The maintainer also wanted visibility into which agents consumed subscription usage limits over time.

## Decision

- **Pre-commit hook guard (`tools/commit-gate.ps1`):** Runs inside `.githooks/pre-commit` for Claude sessions (`CLAUDECODE=1`). Blocks commits of 8+ non-ignored files on `main` unless a fresh `model-router:reviewer` PASS is recorded (or the author says "skip the review"), and blocks if a routed repo session launched without plugins loaded (`B-061`). Generated paths in `.claude/commit-gate.json` (`reference/dumps/**`, `reference/modlist.csv`, `minecraft/mods/.index/**`) do not count toward the limit.
- **Debugging norm:** Step-by-step debugging in held context stays in the main session; escalate to an analyst after a failed fix.
- **Session usage meter:** Tracks per-agent share of the subscription percentage limit over session, day, and week views.

## Consequences

- Prevents accidental unreviewed bulk commits on `main` even if a desktop spare process fails to load plugins.
- All normal work flows through feature/task branches and GitHub PRs ([ADR 0019](0019-equal-agent-parity.md)).

## Revisit If

- The local gate blocks legitimate branch commits or the session meter diverges from `.claude/routing-decisions.jsonl`.

## Sources

- Archived v1 ADR: [0008-commit-gate-and-session-meter.md](../archive/decisions-v1/0008-commit-gate-and-session-meter.md); `claude-mods` `ARCHITECTURE.md` sections 9 & 12.
