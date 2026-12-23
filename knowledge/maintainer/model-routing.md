---
title: Model Routing & Review Tiers
summary: Claude Code model-router defaults, steering prefixes and natural-language unlocks, review tiers, session meter, and config updates.
kind: guide
status: active
updated: 2026-12-22
covers:
  - .claude/routing.json
  - .claude/routing-policy.md
  - .claude/commit-gate.json
relates_to:
  - knowledge/decisions/0019-equal-agent-parity.md
  - knowledge/maintainer/antigravity-delegation.md
---

# Model Routing & Review Tiers

Documents the local Claude Code `model-router` plugin configuration (`.claude/routing.json` and `.claude/routing-policy.md`). Under [ADR 0019](../decisions/0019-equal-agent-parity.md), Claude Code and Antigravity have full functional parity on `acemagex/Faetouched` — the earlier creative-work separation ([ADR 0015](../archive/decisions/0015-creative-work-on-gemini.md)) is retired, and PR + CI is the universal merge gate.

## Default Claude Code Routes (`.claude/routing.json`)

| Role | Model | Effort | Used For |
|---|---|---|---|
| Main session (chat / research) | Opus 5.6 | medium | Questions, git inspection, small edits |
| Main session (plan / build / debug) | Opus 5.6 | high | Subsystem planning, multi-file edits, debugging |
| `model-router:scout` | Haiku | low | Registry ID lookups, config searches, log summaries |
| `model-router:researcher` | Sonnet 5.6 | medium | Mod docs, source clones, comparisons |
| `model-router:builder` | Sonnet 5.6 | medium | Implementing an approved spec |
| `model-router:reviewer` | By tier | By tier | Optional pre-PR diff audits against `AGENTS.md` / `CLAUDE.md` |
| `model-router:analyst` | Opus 5.6 | xhigh (fixed) | Fresh-context spec checks, compounding numbers, second bug attempts |
| `model-router:escalation` | Fable | high (fixed) | Opt-in only when the user explicitly requests Fable |

- **No automatic `max` effort:** Automatic routing caps at `xhigh` (`scalesWithChange: false`, `maxWhen.tiers: []`). `max` runs only when requested explicitly by the user.
- **Usage never downgrades routes (`model-router 0.16.0+`):** Account utilization never lowers main effort, subagent routes, or review tiers. Only the separate 95% Antigravity overflow check (`tools/agy.js`) reads usage meters.

## Steering & Adaptation

- **Message prefixes:** `quick:` (medium), `deep:` (xhigh), `max:` (max), `fable:` (permits Fable escalation for that turn).
- **Natural-language unlocks (`0.15.0+`):** Naming `Fable` as a whole word unlocks Fable escalation for one turn; an effort phrase (`max effort`, `maximum thinking`, `opus max`, `fable 5.2 max`, `effort: max`, not negated or questioned) raises main-session effort to `max` for one turn (subagent effort stays unchanged unless passed explicitly). Unlocks never carry into notification or scheduled turns.
- **Commands:** `/route` (current routes/offsets), `/route stats` (decision log summary), `/route why` (last 10 route explanations), `/route worse` (bump last route up one step), `/route undo`, `/route reset`.
- **Automatic adaptation:** Complaints at the start of a message raise effort first, then model; 5 clean turns step raised routes back down toward base (never below base). Every change logs to `.claude/routing-log.md`.

## Optional Pre-PR Review Tiers

GitHub Actions CI (`verify` + `gradle`) is the canonical merge gate on `main` ([Git, Branches & PRs](../guides/git-and-prs.md)). Local `model-router:reviewer` is an **optional pre-PR quality check** for large or high-risk changes:

| Tier | Route | Matching Paths (`.claude/routing.json`) |
|---|---|---|
| `light` | Sonnet medium | Bookkeeping & generated manifests (`now.md`, `log.md`, `backlog.md`, `reserve*.md`, `**/index.md`, `routing-log.md`, `reference/dumps/**`, `modlist.csv`, `mod-meta.json`, `minecraft/mods/.index/**`) |
| `standard` | Opus high | Default (scripts, configs, guides, tools) |
| `deep` | Opus xhigh | Claim-heavy v2 domains (`knowledge/{gameplay,vision,world,technical,decisions}/**`), `reference/research/**`, or `>= 400` changed lines |

- Highest tier wins; put `[deep]` or `[standard]` in a reviewer's description to raise the floor (note: router tier sizing inspects the main checkout rather than a worktree, so pass `[deep]` / `[standard]` explicitly for worktree reviews).
- `model-router:*` subagents override custom `effort` parameters on every step; to run a custom effort, spawn a `general-purpose` subagent with the reviewer prompt.
- **What counts as a change (`.claude/commit-gate.json`):** The router skips this file's `ignore` globs (dumps, manifests, generated injectors) when it counts changed files to size a review. The name comes from the retired commit gate; the plugin reads it under that name.
- **A review counts only with a verdict:** Treat a report that lacks an explicit `PASS` or `FAIL` line as no review.

## Session Meter & Companion

- **Session meter ([archived ADR 0008](../archive/decisions/0008-commit-gate-and-session-meter.md)):** `/route chart [session|day|week|window]` plots measured 5-hour or 7-day account usage (dashed ground-truth line), per-agent weighted estimates, and dotted `"elsewhere"` attribution (merging `<claude-mods>` logs via `meterLogs` in the git-ignored `.claude/routing.local.json` and listing `tools/agy.js` / `ask-claude` runs from `.claude/agy-log.jsonl` without double-counting Anthropic usage).
- **Companion avatar:** `/companion` toggles the mood avatar (sits under the meter pane when open, or above the prompt; `/companion band` hides the prompt band only).

## Updating Router Config & Code

- Edit `.claude/routing.json` or `.claude/routing-policy.md` (takes effect on the next session).
- For plugin source changes in `<claude-mods>` (`plugins/model-router`): run `tools\claude.ps1 plugin validate` and `plugin test`, bump version, push, run `tools\update-mods.ps1`, and start a fresh session.

## Sources

- Archived v1 snapshot (including 2026-11-03 routing audit and pre-ADR-0019 history): [model-routing-v1.md](../archive/maintainer/model-routing-v1.md).
