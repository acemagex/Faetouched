---
title: "0009 Session Integrity"
summary: Verify git, plugins, and tool health automatically at session start, treat unknown checks as unknown (never passed), and avoid manual handoff rituals.
kind: decision
status: active
updated: 2026-12-20
covers:
  - knowledge/now.md
  - .claude/knowledge.json
relates_to:
  - knowledge/decisions/0018-knowledge-v2-fractal-architecture.md
  - knowledge/lessons/index.md
  - knowledge/maintainer/knowledge-tools.md
---

# 0009 Session Integrity

> **Amended (2026-12-19, [ADR 0018](0018-knowledge-v2-fractal-architecture.md)):** Active task tracking moved from `knowledge/backlog.md` to **GitHub Issues & Project #1** (`okf-knowledge 0.12.0+`), and monolithic `knowledge/lessons.md` evolved into categorized [`knowledge/lessons/`](../lessons/index.md). All core integrity principles below remain active and govern over older rules.

## Context

In October 2026, `now.md` drifted behind live git/plugin state, unreadable logs looked identical to "no errors", and lessons lived inside a handoff file overwritten every session. The maintainer also wanted **zero manual start/end commands**.

## Decision

- **Unknown is not a pass (Architecture Principle 11):** Every plugin and tool check reports `ok`, `failed`, or `unknown` — never silent pass on missing files, oversized (> 4 MB) logs, empty dumps, or failed git commands. Owners announce mid-session failures once.
- **Automatic session-start verification (`[session]` note):** `okf-knowledge` runs offline parallel git checks (`status`, last commit, `now.md` age, `core.hooksPath`) and plugin status-file checks automatically on first message, after `/clear`, or after 6 hours idle.
- **No end-of-session hook dependency:** Truth is derived at the *next* session start, backed by a same-turn stop nudge if commits landed without updating `now.md`.
- **Short executive `now.md` & dedicated categorized lessons:** `now.md` stays short (≤ 60 lines / ≤ 6 KB) without version lists or changelog dumps; lessons live in [`knowledge/lessons/`](../lessons/index.md), never in tool auto-memory.
- **Separate tag-names dump:** `tools/import-dumps.ps1` emits a compact tag-names file so the ID guard never silently skips an oversized (> 4 MB) `tags.txt`.

## Consequences

- Stale handoffs, unset git hooks, crashed plugins, and silent tool errors surface immediately on session start.
- Parallel sessions share status files safely and edit `now.md` section-by-section rather than overwriting whole files.

## Revisit If

- Automatic session checks generate noisy false-positive warnings or `okf-knowledge` hook APIs change.

## Sources

- Archived v1 ADR (including Oct 2026 build order & live checks): [0009-session-integrity.md](../archive/decisions-v1/0009-session-integrity.md).
