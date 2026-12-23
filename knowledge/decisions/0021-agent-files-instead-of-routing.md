---
title: "0021 Agent Files Instead of Routing"
summary: Claude Code agents live in .claude/agents/ with fixed models and efforts; model-router's routing is off and only its usage meter runs.
kind: decision
status: active
supersedes: knowledge/archive/decisions/0005-model-routing-mod.md
updated: 2026-12-22
covers:
  - .claude/agents/analyst.md
  - .claude/agents/builder.md
  - .claude/agents/researcher.md
  - .claude/agents/reviewer.md
  - .claude/agents/reviewer-deep.md
  - .claude/agents/scout.md
relates_to:
  - knowledge/decisions/0007-shared-mods-repository.md
  - knowledge/decisions/0020-public-project-for-contributors.md
  - knowledge/maintainer/model-routing.md
---

# 0021 Agent Files Instead of Routing

## Context

Under [archived ADR 0005](../archive/decisions/0005-model-routing-mod.md) the `model-router` plugin chose the main session's effort on every message and the model and effort of each `model-router:*` agent. A session started by another session got its work order as a message, which the router classed like any other, so sessions asked to run at `high` or `xhigh` ran at `medium`: the choice made for the work was overruled without notice. Claude Code reads agents with a fixed model and effort from the repository itself, with no plugin.

## Decision

Settled by the author (2026-12-22):

- **Agents are files in `.claude/agents/`:** `scout`, `researcher`, `builder`, `reviewer`, `reviewer-deep` and `analyst`, each naming an exact model id and an effort. Read-only agents get no Edit or Write tool.
- **No routing:** `.claude/routing.json`, `routing-policy.md` and `commit-gate.json` do not exist. A session runs at the model and effort it is given.
- **The meter stays:** without `routing.json`, `model-router` runs in its meter-only mode, which records recent usage and draws `/route chart`.
- **No Fable agent:** Fable runs only when the author names it.

## Consequences

- Contributors get the same agents, with no plugin to install.
- Nothing raises effort after a complaint or a failed fix, sizes a review to the change, or explains a route. Whoever starts the work picks the agent and the effort.
- The meter keeps less history: 600 records per folder, for the four folders written last.
- A new model generation means editing the `model:` line in each agent file.
- `tools/agy.js` takes role instructions from the agent files and usage readings from the plugin's store. `tools/mods-guard.js` tells whether plugins loaded from their status files. It catches the desktop app's spare processes, but not a normal session whose plugins failed while another session in the same folder loaded them later.

## Revisit If

- Choosing efforts by hand proves worse than routing did, or Claude Code gains routing of its own.

## Sources

- [Agents, Models & Usage Meter](../maintainer/model-routing.md); Claude Code's subagent documentation (`code.claude.com/docs/en/sub-agents`, read 2026-12-22).
