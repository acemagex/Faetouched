---
title: "0006 Knowledge Tooling and Companion as Reusable Plugins"
summary: Enforce registry ID guards, concept pointers, and bookkeeping checks via the project-agnostic okf-knowledge plugin configured by .claude/knowledge.json.
kind: decision
status: active
updated: 2026-12-20
covers:
  - .claude/knowledge.json
depends_on:
  - knowledge/decisions/0007-shared-mods-repository.md
relates_to:
  - knowledge/maintainer/knowledge-tools.md
---

# 0006 Knowledge Tooling and Companion as Reusable Plugins

## Context

Prompt instructions alone ("never invent registry IDs", "keep docs current") fail silently when forgotten. The maintainer wanted automated enforcement plus a reusable companion avatar plugin across future projects.

## Decision

Build `okf-knowledge` and `companion` as project-agnostic Claude Code plugins (hosted in `acemagex/claude-mods`, [ADR 0007](0007-shared-mods-repository.md)), activated per project via `.claude/knowledge.json`:

- **`okf-knowledge`:** Supplies relevant-concept pointers, a write-time registry ID guard (validating namespaces and full IDs against `reference/modlist.csv` and `reference/dumps/`), `/verify-concept` and `/knowledge` commands, GitHub Issues backlog awareness (`0.12.0+`), command checks, and session-start health/staleness checks.
- **`companion`:** Renders an optional animated SVG goat avatar in the Claude Code desktop app (`/companion` toggles it).

## Consequences

- Critical invariants (ID confirmation, dangerous command guards, staleness checks) are enforced mechanically during local Claude Code runs alongside universal CI enforcement in `tools/verify.js`.
- If the ID guard blocks a legitimate new ID, confirm and record it in `reference/dumps/extra-ids.txt` rather than disabling the guard.

## Revisit If

- Guard false-positives become frequent enough to require retuning `guard.paths` or dump coverage.

## Sources

- Archived v1 ADR: [0006-knowledge-and-companion-mods.md](../archive/decisions-v1/0006-knowledge-and-companion-mods.md); [Knowledge tools](../maintainer/knowledge-tools.md).
