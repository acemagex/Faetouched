---
type: Decision
title: 0002 Knowledge base uses OKF 0.2
description: Design and reference knowledge live in an Open Knowledge Format bundle.
tags: [setup, okf, knowledge]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-09T00:00:00Z }
sources:
  - id: spec
    resource: https://github.com/GoogleCloudPlatform/open-knowledge-format
    title: OKF repository (SPEC.md, v0.2)
verified: { by: human:acemagex, at: 2026-10-09T19:31:43Z }
---

# Context

The project spans many Claude Code sessions, and each one starts without memory of the last. Knowledge has to live in files that can be read a section at a time, cite their sources, and record what the author has checked.

# Decision

Use OKF v0.2:[^spec] markdown concepts with YAML frontmatter in `knowledge/`, an `index.md` in each folder, and a `log.md` at the root. Project conventions (types, extension keys, trust rules) are in `CLAUDE.md`.

# Consequences

- Raw material (dumps, decompiled source) stays outside the bundle in `reference/`, because every `.md` inside a bundle needs frontmatter.
- Mod knowledge goes stale when a mod updates, not on a date. Concepts pin versions in a `mods` key instead of using `stale_after`.
- Google's OKF tooling (the BigQuery enrichment agent, Knowledge Catalog) isn't used.

# Revisit if

- The spec changes incompatibly, or the format gets in the way more than it helps.

[^spec]: `SPEC.md`, version 0.2.
