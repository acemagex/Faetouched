---
type: Decision
title: 0005 Model routing through a project mod
description: A project-scoped Claude Code mod keeps the delegator on Opus 5.5 and routes subagents by task, adapting to quality signals (never to usage, since 2026-12-01).
tags: [setup, claude-code, models]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-01T23:37:13Z }
files: [../../.claude/routing.json, ../../.claude/routing-policy.md]
verified: { by: human:acemagex, at: 2026-10-09T19:31:43Z }
---

> Updated by [0007](/decisions/0007-shared-mods-repository.md): the router is now the generic `model-router` from acemagex/claude-mods, and its roster and policy live in `.claude/routing.json` and `.claude/routing-policy.md`.

> Updated 2026-12-01 (the author's call: "I'd much rather wait than get worse results", no toggle): usage no longer changes any route. model-router 0.16.0 removed usage pressure, its recovery and the slack boost ([model routing](/maintainer/model-routing.md)).

# Context

The author wants models and effort chosen automatically per task, with Opus 5.5 as the delegator at medium effort or more, subagents on whatever model fits, and adjustment when output quality or usage becomes a problem (usage dropped as a signal on 2026-12-01, see above). Ultracode is not to be used.

# Decision

A Claude Code mod, `model-router` from acemagex/claude-mods, installed at user scope since 2026-10-16 (project scope before) and configured per project by `.claude/routing.json`. (It began as `faetouched-router` inside this repository; [0007](/decisions/0007-shared-mods-repository.md) moved it and made it generic.) It works like this:

- **Main session:** stays on Opus 5.5. Only its effort varies with the task type (medium to xhigh).
- **Model choice happens in subagents.** The conversation cache is tied to one model, so switching the main conversation to a cheaper model mid-session would discard the cache and can cost more. Subagents start with small, fresh contexts.
- **Adapts to signals:**
  - complaints, `/route worse`, or a failing knowledge check after builder work raise a route one step;
  - five clean uses lower it again;
  - ~~usage pressure lowers routes that have clean records~~ (removed in model-router 0.16.0, 2026-12-01: usage never changes a route).
- **Visible:** every change is logged and shown as a notice.

Ultracode and its keyword trigger are switched off in `.claude/settings.json`.

# Consequences

- The default routes live in `.claude/routing.json`, which the author can edit directly.
- If changing effort turns out to discard the conversation cache, the router keeps effort fixed per session (unless a prefix is used) and logs that it did. So far it doesn't seem to: on 2026-10-09 `/route stats` showed a 94% cache hit rate over 11 turns while effort varied between turns. Observed, not proven.
- Fable 5.1 never runs unless the author asks with `fable:`.

# Revisit if

- The routing log shows routes oscillating, or usage stays high despite the adjustments.
- A Claude Code update changes the mod API. Run `claude plugin validate` and `claude plugin test` on `model-router` in `D:\Modding\claude-mods` after updates.
