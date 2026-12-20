---
title: "0010 Pack Visualizer"
summary: Build a local React/Vite developer web app fed by KubeJS runtime dumps to inspect recipes, machines, biomes, mobs, commands, and pack design data.
kind: decision
status: active
updated: 2026-12-20
covers:
  - visualizer/README.md
  - visualizer/package.json
  - minecraft/kubejs/server_scripts/zz_dump_visualizer.js
relates_to:
  - knowledge/playbooks/pack-visualizer.md
  - knowledge/lessons/visualizer.md
---

# 0010 Pack Visualizer

## Context

Faetouched combines ~266 mods with heavy recipe, biome, mob, and command customization. Inspecting progression chains, recipe reachability, biome balance, and mob catalogs directly in-game (EMI) or in raw JSON dumps is slow and lacks cross-linking.

## Decision

Build a **local, developer-facing web application** in `visualizer/` (Vite, React 19, TypeScript, TanStack Router/Table/Virtual, React Flow + ELK, Three.js, Zod) fed by a deterministic Node pipeline (`npm --prefix visualizer run data`) reading KubeJS runtime exports (`minecraft/local/visualizer/`, `minecraft/local/dumps/`), `reference/modlist.csv`, and local icon exports:

- **Explicit pack scope:** Pack-authored recipes carry `faetouched:` IDs and goal roots live in `visualizer/scope.json5`, filtering out thousands of irrelevant third-party variants.
- **Single global key model:** Items, fluids, blocks, tags, recipes, recipe types, mods, biomes, and mobs share unified keys (`visualizer/src/shared/keys.ts`) powering cross-tab navigation.
- **Local-only third-party assets:** Exported mod icons (`minecraft/icon-exports-x32/`), local dumps (`minecraft/local/visualizer/`), and `visualizer/dist/` stay git-ignored and are never redistributed publicly (`LICENSE-ASSETS`).
- **Shared JSON sources of truth:** `visualizer/commands.json` drives both the Commands tab and root `COMMANDS.md` (`tools/commands.js`); `visualizer/cast-and-places.json` holds open-book lore notes.

## Consequences

- Fast offline inspection of 23k+ recipes, biome balance/shots, mob 3D models, ratios, commands, and design matrices without launching Minecraft.
- Public GitHub Pages publishes the Markdown Docs Portal and `/llms.txt` separately while the Visualizer stays local (scheduled for a rework).
- Refresh runtime dumps in-game after mod changes ([refresh-reference.md](../playbooks/refresh-reference.md)) to keep local Visualizer data current.

## Revisit If

- The Visualizer rework introduces a clean metadata-only public build excluding third-party jar textures/models that can deploy alongside the Docs Portal.

## Sources

- Operational guide: [Pack visualizer](../playbooks/pack-visualizer.md); Phases 1–6 build diary: [0010-pack-visualizer-build-log.md](../archive/decisions/0010-pack-visualizer-build-log.md).
