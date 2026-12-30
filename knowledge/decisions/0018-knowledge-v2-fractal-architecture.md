---
title: "0018 Knowledge v2 Bounded-Fractal Architecture"
summary: Evolve knowledge/ from flat OKF 0.2 files into bounded-fractal domain bundles, uniform 6-field frontmatter, covers: drift checks, and categorized knowledge/lessons/.
kind: decision
status: active
supersedes: knowledge/archive/decisions/0002-okf-knowledge-base.md
updated: 2026-12-30
covers:
  - tools/check-knowledge-v2.js
  - tools/gen-knowledge-v2-map.js
  - tools/agents-rules.js
  - knowledge/lessons/index.md
  - knowledge/world/index.md
relates_to:
  - knowledge/decisions/0009-session-integrity.md
  - knowledge/decisions/0019-equal-agent-parity.md
---

# 0018 Knowledge v2 Bounded-Fractal Architecture

## Context

Under OKF 0.2 ([archived ADR 0002](../archive/decisions/0002-okf-knowledge-base.md)), knowledge accumulated across flat type folders (`systems/`, `proposals/`, `apis/`, `mods/`) with 40–75 line YAML `sources:` citation walls, multi-home duplicates (custom `suite/` mods duplicated in `knowledge/mods/` and `knowledge/apis/`), monolithic files over 100 KB, a 60-line bottleneck in `knowledge/lessons.md`, and 36 grandfathered over-budget exemptions.

## Decision

Supersede [ADR 0002](../archive/decisions/0002-okf-knowledge-base.md) with **Knowledge v2** (settled 2026-12-19):

- **Bounded-fractal domain bundles (max depth 3):** Organize live docs under clean domain roots inside `knowledge/` (`world/`, `decisions/`, `lessons/`, plus upcoming `vision/`, `gameplay/`, `technical/`, `guides/`, `maintainer/`, `generated/`). Every topic starts as one leaf file and promotes into a folder bundle (`index.md` router + focused aspect leaves) only when it outgrows ~12 KB.
- **One canonical home per topic:** Standalone custom mods live strictly under `suite/<mod>/docs/` (zero pack-lore leaks) and `fixes/docs/`; no duplicate copies under `knowledge/mods/` or `knowledge/apis/`.
- **Strict live-only folders:** Zero `deprecated` or `superseded` documents in live folders — superseded ADRs receive a superseded header and move to `knowledge/archive/decisions/` (indexed from `decisions/index.md` and `timeline.json`).
- **Categorized `knowledge/lessons/` + `lessons/archive/`:** Single canonical source for always-loaded core traps (`load: always`), path-scoped domain traps (`covers:`), and retired lessons (`knowledge/lessons/archive/`). `tools/agents-rules.js` auto-generates both `.agents/rules/` and `.claude/rules/` mirrors from it.
- **Uniform compact frontmatter & `## Sources` footers:** Every live doc uses `title`, `summary` (≤ 165 chars), `kind`, `status` (`active | draft`), `updated`, plus optional `covers:`, `depends_on:`, and `relates_to:`. Citation provenance moves to a compact `## Sources` footer.
- **Mechanical enforcement (`tools/check-knowledge-v2.js` + `tools/gen-knowledge-v2-map.js`):** Enforces kind-specific byte budgets with zero grandfathered exemptions (`router` ≤ 6 KB, `decision` ≤ 6.5 KB, `spec`/`reference`/`guide`/`proposal` ≤ 16 KB, `lexicon` ≤ 24 KB), mandatory folder `index.md` child coverage, live `covers:` globs, hard `used_by` drift alerts, and single-read routing maps.

- **Small by splitting, not by dropping** (the author's call, 2026-12-30): budgets never cost a warning, a doubt or a call of the author. Decisions may be shortened under the same rule: [rule 6 of the knowledge guide](../AGENTS.md).

## Consequences

- Agents locate exact leaf specs in 1–2 reads (50–80% smaller context loads) and receive automatic PR drift alerts when `covers:` code changes.
- Remaining legacy folders migrate domain-by-domain across Waves 2–6 with 100% disposition accounting and an explicit author conflict queue per wave.

## Revisit If

- A domain legitimately needs a new `kind` budget or automated Pages search requires additional frontmatter metadata.
