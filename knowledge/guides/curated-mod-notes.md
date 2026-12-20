---
title: Curated Mod Notes
summary: When and how to write or update curated third-party mod docs under knowledge/technical/mods/ alongside the auto-generated Mod Catalog.
kind: guide
status: active
updated: 2026-12-20
covers:
  - knowledge/technical/mods/index.md
  - tools/gen-docs-index.js
relates_to:
  - knowledge/guides/refresh-reference.md
  - knowledge/generated/mod-catalog.md
---

# Curated Mod Notes

Faetouched tracks third-party mods across two clean tiers ([ADR 0018](../decisions/0018-knowledge-v2-fractal-architecture.md)):

1. **Auto-generated [Mod Catalog](../generated/mod-catalog.md):** Lists every enabled and disabled mod in `reference/modlist.csv` automatically (name, IDs, version, loader, side, status, and links to docs). Regenerated via `node tools/gen-docs-index.js --write` — never edit by hand, and never create stub markdown pages just to mirror `modlist.csv`.
2. **Curated technical notes ([Curated Third-Party Mods](../technical/mods/index.md)):** Dedicated v2 `reference` docs exist **only** for pillar mods, mods with custom pack configs/overrides, or mods with active compatibility/performance diagnostics (**51 mods** across 5 depth-3 groups).

Custom first-party mods live outside this folder: suite mods live in `suite/<mod>/docs/` ([Suite Pack Bridges](../technical/suite-bridges/index.md)) and compatibility patches live in [fixes/docs/](../../fixes/docs/index.md).

## When to Create or Update a Curated Note

Create a curated note under `knowledge/technical/mods/<group>/<mod_id>.md` only when a mod meets at least one condition:

- It is a core gameplay, factory, scripting, or worldgen pillar (e.g., Create, KubeJS, Multiblocked2, Dynamic Trees, Lithostitched).
- The pack maintains non-trivial config overrides, biome/structure removals, recipe integrations, or compatibility workarounds for it.
- It introduces recurring debugging or performance traps that future contributors need before touching pack scripts.

Pick the matching group folder:

- `core-and-tooling/` — Create, KubeJS, EMI, MBD2, Easy NPC, and core pack libraries
- `worldgen/` — Biome overhauls, Dynamic Trees compat, rivers, structures, terrain tools
- `mobs-and-combat/` — Mob packs, combat mechanics, attributes, spawn/AI control
- `content-and-qol/` — Curated content, UI, structure inspection, and VFX mods
- `performance/` — Threading, rendering/shaders, chunkgen acceleration, core compat

## Authoring Rules

- **Uniform v2 frontmatter:** `title`, `summary` (`<= 160` chars), `kind: reference`, `status: active` (or `draft`), `updated`, plus `covers:` globs for any tracked pack configs/scripts it owns. Never use legacy OKF v1 fields (`type: Mod`, `generated:`, or 50-line `sources:` blocks).
- **Stay concise and present-tense:** Target `<= 12 KB` (hard cap `16 KB`). Document what the mod does in Faetouched, non-default configs, integration hooks, known traps, and open questions. Do not duplicate vanilla/upstream changelogs or test-pack tier numbers (`reference/testpack-tiers.json` owns test-pack tiers).
- **Verify every claim:** Confirm versions from `reference/modlist.csv`, IDs from `reference/dumps/`, and behavior from `reference/source/` or `tools/jar.js` ([Reading Mod Jars & Sources](reading-mod-jars.md)).
- **Update indexes & verify:** Add the new file to its group's `index.md`, run `node tools/gen-docs-index.js --write` (which updates the Mod Catalog link automatically), and run `node tools/verify.js --changed` + `node tools/check-knowledge-v2.js`.
- **When a curated mod is disabled or removed:** Move its note to `knowledge/archive/mods-legacy/` (never leave `deprecated` docs in live folders), update the group `index.md`, and re-run `gen-docs-index.js --write`.

## Sources

- Archived v1 OKF mod-concept authoring guide: [mod-concepts-okf-v1.md](../archive/v1-snapshots/playbooks/mod-concepts-okf-v1.md).
