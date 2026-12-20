---
type: Decision
title: 0008 Commit gate and session meter
description: Big commits by Claude are blocked in the pre-commit hook until a reviewer passes them; the router's change note became accurate, and a session meter pane charts each agent's share of the usage limit over time.
tags: [claude-code, workflow, git, models]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T21:50:21Z }
files: [../../tools/commit-gate.ps1, ../../.githooks/pre-commit, ../../.claude/commit-gate.json, ../../.claude/routing.json, ../../.claude/routing-policy.md]
sources:
  - id: arch
    resource: https://github.com/acemagex/claude-mods
    title: acemagex/claude-mods ARCHITECTURE.md, section 9 (including the analyst's spec check of model-router 0.4.0)
  - id: arch12
    resource: https://github.com/acemagex/claude-mods
    title: acemagex/claude-mods ARCHITECTURE.md, section 12 (model-router 0.5.0 session meter)
---

# Context

In a 29-turn session Claude delegated once (the scout). Most of that work was step-by-step debugging that rightly stayed in the main session, but three code commits and one 58-file commit went in without a review, and a failed fix didn't go to the analyst.[^arch]

The router's per-message note ("N files changed since the last commit: reviews run at max") counted the author's own uncommitted files, so it showed on almost every message and was ignored even when it mattered. Reviews were only a reminder, never enforced.

The author also wanted to see agent and token use over time.

# Decision

- **The per-message change note is gone.** "Changed this session" counts uncommitted files modified since the session began, from git and file times, so a plugin reload changes nothing. Generated files listed in `.claude/commit-gate.json` never count. The count is taken when a reviewer is spawned, for its max-effort rule.
- **Big commits are gated in the pre-commit hook, not in the router.** `tools/commit-gate.ps1` runs after the secret scan.
  - It acts only on Claude's commits (`CLAUDECODE=1`). The router sets `CLAUDE_COMMIT_GATE`, which every shell Claude starts inherits.
  - *Changed 2026-11-24 (B-061):* it used to let a session without `CLAUDE_COMMIT_GATE` through. Now, in a repository with `.claude/routing.json`, such a session (the mods didn't load) has its big commits blocked, since no review can be on record; without `routing.json` nothing is gated.
  - It counts what git is actually committing, minus ignored generated files, and blocks at the limit (8). The exceptions: a reviewer passed that repository's changes after its last commit, or the author said "skip the review" in their current message.
  - A gate error lets the commit through with a warning.
- **Reviews count once they finish and pass.** The reviewer's reply starts with `Repository: <path>` and `PASS` or `FAIL`. The router records a PASS for that repository.
- **The reviewer applies the rules of the repository the change is in,** for example claude-mods' version bumps and tests, not only Faetouched's.
- **Debugging norm:** step-by-step debugging in held context stays in the main session; after a failed fix the analyst gets the evidence.
- **A session meter pane** opens at session start in the desktop app (`/route chart` elsewhere). It shows this session's numbers, one bar per turn for the last 5 sessions, subagent dots per turn, and tokens read.
  - *Changed 2026-10-15 (model-router 0.5.0):* the bars, dots and read line were replaced by one line chart over time, in percent of the usage limit. Each measured rise is shared among the agents that ran, unexplained rises go to an "elsewhere" line, and a dashed line shows the window's level. There are session, day and week views.[^arch12] The author found the bar graph no more useful than the line, and the dots hard to read; what they want to see is which agent consumes the usage limit. A first version in estimated API dollars was dropped before release: the author is on a subscription, so only the percentage matters. Details: [model routing](/maintainer/model-routing.md).

# Alternatives considered

- **Parsing the commit command in the router before it runs.** Rejected after the analyst checked the 39 real commit commands from this project.[^arch] About a third choose the repository through `cd`, `Set-Location` or shell variables, not `-C`. Many carry here-string messages. Some commit to two repositories in one command, and `commit -a` would slip through. Getting it right would need a shell parser for two shells, and it would still miss cases. Git's own hook sees the exact result instead.
- **A marker file shared between the router and the hook.** Rejected: the plugin has no home-folder API, and the hook can't find the session's folder. An environment variable, which `$.env.set` passes to every later shell, needs neither.

# Consequences

- A commit of 8+ files by Claude needs a reviewer run first. The playbook explains how: [model routing](/maintainer/model-routing.md).
- `reference/dumps/**`, `reference/modlist.csv` and `minecraft/mods/.index/**` don't count toward the limit.
- Projects bootstrapped with project-kit get the gate too. It acts where model-router runs and, since B-061, in a repository with `.claude/routing.json` whose session lacks the mods.

# Revisit if

- The gate blocks reviewed work, or lets unreviewed big commits through. Its controls are `tools/test-commit-gate.ps1` in claude-mods' kit.
- The meter's lines don't match `.claude/routing-decisions.jsonl`, the dashed level stays empty on a subscription, or "elsewhere" grows when nothing else is running.

[^arch]: claude-mods `ARCHITECTURE.md`, section 9: the router log of 2026-10-09 and the analyst's spec check.
[^arch12]: claude-mods `ARCHITECTURE.md`, section 12: the 0.5.0 meter, its records and its price table.
