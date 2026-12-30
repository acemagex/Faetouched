---
title: Agents, Models & Usage Meter
summary: The Claude Code agents in .claude/agents/, when to use each, choosing a session's model and effort, and model-router's usage meter.
kind: guide
status: active
updated: 2026-12-30
covers:
  - .claude/agents/analyst.md
  - .claude/agents/builder.md
  - .claude/agents/researcher.md
  - .claude/agents/reviewer.md
  - .claude/agents/reviewer-deep.md
  - .claude/agents/scout.md
relates_to:
  - knowledge/decisions/0019-equal-agent-parity.md
  - knowledge/decisions/0021-agent-files-instead-of-routing.md
  - knowledge/maintainer/antigravity-delegation.md
---

# Agents, Models & Usage Meter

Claude Code reads its agents from `.claude/agents/`, one file each with an exact model, an effort and a tool list ([ADR 0021](../decisions/0021-agent-files-instead-of-routing.md)). Nothing changes a session's effort by itself: it runs at the model and effort it was given.

## The Agents (`.claude/agents/`)

| Agent | Model | Effort | Used For |
|---|---|---|---|
| `scout` | Haiku 5.5 | low | Registry ID lookups, config searches, log summaries |
| `researcher` | Sonnet 5.6 | medium | Mod docs, source clones, comparisons |
| `builder` | Sonnet 5.6 | medium | Implementing an approved spec |
| `reviewer` | Opus 5.6 | high | Optional check before a pull request |
| `reviewer-deep` | Opus 5.6 | xhigh | The same check for risky changes |
| `analyst` | Opus 5.6 | xhigh | Fresh-context spec checks, compounding numbers, second bug attempts |

- **Read-only agents:** every agent but `builder` has no Edit or Write tool. They keep a shell for `git` and the project's tools, so "never edit files" is still an instruction there, not a lock.
- **An Agent call's own `model` or `effort` wins** over the file. Leave both out to get the values above.
- **Changing an agent:** edit its file. Running sessions pick a change up within seconds. A session in a worktree reads that worktree's own copy.
- **Fable and `max` effort** run only when the author names them. No agent file uses either.

## When to Use Which

- **Choosing a model:** Opus 5.6 or Sonnet 5.6, with an effort that fits the work. The author's call, 2026-12-30: "picking between opus/sonnet 5.6 and an appropriate effort is what I want now, since those are the latest models." It takes the place of their call of 2026-12-01 about waiting instead of taking a cheaper model ("Drop it for now").
- **Scout:** questions about IDs. It reads `reference/dumps`, which is authoritative.
- **Analyst:** tell the author when calling it. Call it when a builder job touches many files (check the spec first), when numbers compound across the pack (Stock Demand prices, factory ratios, progression gating), or when a bug fix has already failed once. Give it only what the problem needs.
- **Stay in the main session** for step-by-step debugging and checks that build on context already held: a fresh agent would have to rebuild it. After a failed fix, call the analyst with the evidence so far.
- **Game errors** arrive as `[game]` context from game-watch: start from those lines and the log they name.
- **Nested build sessions** (`start_session`) run on Opus 5.6 or Sonnet 5.6 at `high` or `xhigh`. Pass both `model` and `effort`, chosen for each session by how hard its work is, and say which and why (the author's call, 2026-12-08). A session started without a `model` inherits the planner's, Fable included.

## Reviews Before a Pull Request

GitHub Actions CI is the merge gate on `main` ([Git, Branches & PRs](../guides/git-and-prs.md)). A local review is optional, worth running before the pull request of a large or risky change:

- **`reviewer-deep`** for claim-heavy pages (`knowledge/{gameplay,vision,world,technical,decisions}/**`), `reference/research/**`, or 400 or more changed lines. **`reviewer`** for other scripts, configs, guides and tools. Bookkeeping pages and generated files need none.
- Name the repository path in the brief, above all for a worktree.
- A report without a `PASS` or `FAIL` line is no review. Bundle its findings into one fix commit.

## Gas Stub Control

`prototypes/gases/tests/control-par.js` takes about 45 minutes in full. While iterating, run only the mutants of the area touched (`ONLY=<name prefixes>`, a few minutes, up to 40 mutants run at once, outside the queue). Run it in full once, on the final text, before the commit. A full run waits its turn for the whole computer (`--wait <min>`, default 480), uses all workers, never starts while the game runs, and gives the computer back when it ends. Start it in the background; nobody has to approve it (the author, 2026-12-23: "Like all other runs that demand the PC, you are allowed to enforce when they run. I don't want to have to approve. Of course they can run on full, it's all the same to me."). Exit 3 means nothing ran and 4 that it ended without a verdict: neither is a pass. Brief agents the same way.

## Overflow to Antigravity

When the weekly or the 5-hour meter is at 95% or more (`node tools/agy.js status`), `builder`, `researcher`, `scout` and `analyst` jobs go to `node tools/agy.js run <role> <brief.md>` with the same full brief; a builder job needs `--worktree`. Such a run can't build or test, and the guard over it is best effort, so the session that started it always reads the whole diff and runs the checks; that review is not optional. Reviews stay on Claude. Below 95% use the Agent tool, and never pass `--force` unless the author asked for that run. Starting a Gemini run is the author's choice. Details: [Antigravity Delegation & Guard](antigravity-delegation.md).

## Usage Meter & Companion

- **Meter:** the `model-router` plugin runs in meter-only mode, since there is no `.claude/routing.json`. `/route chart [session|day|week|window]` plots account usage and each agent's estimated share; no other `/route` command works. Its records live in the plugin's store under `~/.claude/plugins/store/`, one list per folder: the last 600 records, for the four folders written last, so older worktrees drop off the chart. It draws no live Antigravity runs (use `node tools/agy-watch.js`). The scripts `tools/agy.js`, `tools/ask-claude.js` and `tools/histogram.js` read the newest reading.
- **Companion avatar:** `/companion` toggles the mood avatar (`/companion band` hides only the band above the prompt).
- **Plugin code** lives in `<claude-mods>`: [Knowledge & Session Tools](knowledge-tools.md), "Updating plugins".

## Sources

- Archived v1 snapshot: [model-routing-v1.md](../archive/maintainer/model-routing-v1.md).
