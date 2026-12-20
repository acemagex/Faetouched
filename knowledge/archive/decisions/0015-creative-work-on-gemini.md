---
title: "0015 Creative Work on Gemini Neon XHigh"
summary: "Retired 2026-12-19 by ADR 0019: previously routed ground-truth-free creative writing, critiques, and art drafts exclusively to Gemini Neon XHigh."
kind: decision
status: superseded
superseded_by: knowledge/decisions/0019-equal-agent-parity.md
updated: 2026-12-20
---

# 0015 Creative Work on Gemini Neon XHigh

> **Retired on 2026-12-19 by [ADR 0019](../../decisions/0019-equal-agent-parity.md):** All standing separation of duties between Gemini and Claude is deprecated in favor of full functional parity across agents. When the author prefers a task on a specific agent or model, the author specifies it explicitly. Kept in `knowledge/archive/decisions/` as historical record.

## Context

In November 2026, the maintainer tested routing ground-truth-free creative writing, proposal critiques, and planned Blockbench art drafts from Claude Code to Gemini 4 Neon XHigh via `tools/agy.js creative`.

## Decision

Routed batch creative writing (`writer`), layered creative proposal critiques (`critic`), and planned true art drafts (`artist`) to `gemini-4-neon-xhigh` via `tools/agy.js creative`, stopping on quota exit `5` rather than falling back silently.

## Consequences

- Retired once both Claude Code and Antigravity adopted equal PR workflow authority and full functional parity ([ADR 0019](../../decisions/0019-equal-agent-parity.md)).

## Sources

- Original v1 snapshot: [archive/decisions-v1/0015-creative-work-on-gemini.md](../decisions-v1/0015-creative-work-on-gemini.md).
