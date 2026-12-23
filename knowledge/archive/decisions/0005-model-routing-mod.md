---
title: "0005 Model Routing Through a Reusable Plugin"
summary: "Superseded by ADR 0021: the model-router plugin picked effort and agent models per message from .claude/routing.json."
kind: decision
status: superseded
superseded_by: knowledge/decisions/0021-agent-files-instead-of-routing.md
updated: 2026-12-22
---

# 0005 Model Routing Through a Reusable Plugin

> **Superseded on 2026-12-22 by [ADR 0021](../../decisions/0021-agent-files-instead-of-routing.md):** routing is off, agents live in `.claude/agents/`, and only the plugin's usage meter runs. Kept in `knowledge/archive/decisions/` as a historical record.

## Context

The maintainer wanted Claude Code subagents routed automatically by task complexity while keeping the main delegating session on Opus 5.5 (avoiding mid-session prompt-cache invalidation) and leaving Ultracode disabled.

## Decision

Use the generic `model-router` plugin (from `acemagex/claude-mods`, [ADR 0007](../../decisions/0007-shared-mods-repository.md)) configured per project by `.claude/routing.json` and `.claude/routing-policy.md`:

- **Main session:** Stays on Opus 5.5, varying effort (medium–xhigh) by task class; model changes occur only in fresh subagent contexts.
- **Quality-only adaptation (amended 2026-12-01):** Complaints, `/route worse`, or post-builder verification failures escalate a route; five clean runs step it down. Usage-pressure throttling was removed permanently in `model-router 0.16.0` (*"I'd much rather wait than get worse results"*).
- **Explicit escalation:** Fable 5.1 runs only when explicitly requested via `fable:`; Ultracode stays disabled in `.claude/settings.json`.
- **Visibility:** Every routing change is logged and surfaced via notice.

## Consequences

- All project routing defaults stay cleanly editable in `.claude/routing.json`.
- External contributors without `acemagex/claude-mods` are unaffected.

## Revisit If

- Routing logs show persistent oscillation or a Claude Code API change requires updating `model-router` in `D:\Modding\claude-mods`.

## Sources

- Archived v1 ADR: [0005-model-routing-mod.md](../decisions-v1/0005-model-routing-mod.md).
