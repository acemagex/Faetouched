---
type: Decision
title: 0010 Pack visualizer
summary: Build a local React/Vite web app fed by KubeJS runtime dumps to inspect recipes, machines, biomes, mobs, commands, and pack design data.
tags: [tooling, recipes, worldgen, visualizer]
status: stable
date: 2026-10-27
updated: 2026-12-19
files: [../../visualizer/README.md, ../../visualizer/package.json, ../../minecraft/kubejs/server_scripts/zz_dump_visualizer.js]
---

# Context

Faetouched combines ~266 mods with heavy recipe, biome, mob, and command customization. Inspecting progression chains, recipe reachability, biome balance, and mob catalogs directly in-game (via EMI) or in raw JSON dumps is slow and lacks cross-linking.

# Decision

Build a **local, developer-facing web application** in `visualizer/` (Vite, React 19, TypeScript, TanStack Router/Table/Virtual, React Flow + ELK, Three.js, Zod) fed by a deterministic Node data pipeline (`npm --prefix visualizer run data`) reading KubeJS runtime exports (`minecraft/local/visualizer/`, `minecraft/local/dumps/`), `reference/modlist.csv`, and local icon exports.

Key architectural boundaries:
- **Explicit pack scope:** Pack-authored recipes carry `faetouched:` IDs and goal roots live in `visualizer/scope.json5`, letting the recipe graph filter out thousands of irrelevant third-party variants by default.
- **Single global key model:** Items, fluids, blocks, tags, recipes, recipe types, mods, biomes, and mobs share unified keys (`visualizer/src/shared/keys.ts`) powering cross-tab navigation and right-click jump menus.
- **Local-only runtime assets:** Exported third-party mod icons (`minecraft/icon-exports-x32/`), local game dumps (`minecraft/local/visualizer/`), and built bundles (`visualizer/dist/`) stay git-ignored and are **never redistributed publicly** (see [LICENSE-ASSETS](../../LICENSE-ASSETS)).
- **Shared JSON sources of truth:** `visualizer/commands.json` drives both the Commands tab and root `COMMANDS.md` (`tools/commands.js`); `visualizer/cast-and-places.json` holds structured open-book lore notes.

# Consequences

- Fast offline inspection of 23k+ recipes, biome balance/shots, mob 3D models, ratios, commands, and design matrices without launching Minecraft.
- Public GitHub Pages hosts the Markdown knowledge base and `/llms.txt` separately while the Visualizer stays local (scheduled for a dedicated rework).
- Runtime dumps must be refreshed in-game after mod changes (`knowledge/playbooks/refresh-reference.md`) for local Visualizer data to reflect new items or biomes.

# Revisit If

- The Visualizer rework introduces a clean metadata-only public build that excludes third-party jar textures/models and can deploy alongside the Docs Portal.

# References

- Operational guide: [Pack visualizer guide](/playbooks/pack-visualizer.md)
- Historical Phases 1–6 build diary (Oct–Nov 2026): [archive/decisions/0010-pack-visualizer-build-log.md](/archive/decisions/0010-pack-visualizer-build-log.md)
