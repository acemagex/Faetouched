---
title: "0005 Model Routing Through a Reusable Plugin"
summary: Route Claude Code subagents by task through model-router configured in .claude/routing.json, adapting strictly to quality signals (never usage pressure).
kind: decision
status: active
updated: 2026-12-20
covers:
  - .claude/routing.json
  - .claude/routing-policy.md
depends_on:
  - knowledge/decisions/0007-shared-mods-repository.md
relates_to:
  - knowledge/maintainer/model-routing.md
---

# 0005 Model Routing Through a Reusable Plugin

## Context

The maintainer wanted Claude Code subagents routed automatically by task complexity while keeping the main delegating session on Opus 5.5 (avoiding mid-session prompt-cache invalidation) and leaving Ultracode disabled.

## Decision

Use the generic `model-router` plugin (from `acemagex/claude-mods`, [ADR 0007](0007-shared-mods-repository.md)) configured per project by `.claude/routing.json` and `.claude/routing-policy.md`:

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

- Archived v1 ADR: [0005-model-routing-mod.md](../archive/decisions-v1/0005-model-routing-mod.md); [Model routing](../maintainer/model-routing.md).
