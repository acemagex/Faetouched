---
title: "0002 Knowledge Base Uses OKF 0.2"
summary: "Superseded 2026-12-19 by ADR 0018: originally adopted flat OKF v0.2 concepts with YAML frontmatter in knowledge/."
kind: decision
status: superseded
superseded_by: knowledge/decisions/0018-knowledge-v2-fractal-architecture.md
updated: 2026-12-20
---

# 0002 Knowledge Base Uses OKF 0.2

> **Superseded on 2026-12-19 by [ADR 0018](../../decisions/0018-knowledge-v2-fractal-architecture.md):** Replaced by Knowledge v2 (bounded-fractal domain folders, uniform 6-field frontmatter, `covers:` drift bindings, categorized `knowledge/lessons/`, and zero grandfathered size exemptions). Kept in `knowledge/archive/decisions/` as historical record.

## Context

Development spans many stateless AI and human sessions. Knowledge needed to live in versioned Markdown files that could be read selectively, cite sources, and distinguish settled decisions from drafts.

## Decision

Adopt the Open Knowledge Format (OKF v0.2) structure in `knowledge/` (settled 2026-10-09): Markdown concepts with YAML frontmatter, an `index.md` router in each folder, and raw non-curated research/dumps outside the bundle under `reference/`.

## Consequences

- Raw dumps, jar disassemblies, and mod source clones stayed in `reference/`.
- Mod knowledge tracked staleness by mod versions rather than calendar expiry.
- Over time, flat OKF folders and YAML `sources:` walls accumulated clutter, motivating [ADR 0018](../../decisions/0018-knowledge-v2-fractal-architecture.md).

## Sources

- Original v1 snapshot: [archive/decisions-v1/0002-okf-knowledge-base.md](../decisions-v1/0002-okf-knowledge-base.md).
