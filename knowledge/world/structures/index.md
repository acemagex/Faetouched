---
title: Structures
summary: Keep-list invariants (40 kept structures, zero strongholds/End cities), jigsaw/Beardifier terrain physics, placement tools, and custom fae structure candidates.
kind: router
status: active
updated: 2026-12-20
depends_on:
  - knowledge/decisions/0016-structure-keep-list.md
relates_to:
  - knowledge/world/index.md
  - knowledge/guides/structure-dev/index.md
  - knowledge/world/folklore/index.md
---

# Structures

Covers what structures generate in Faetouched, how 1.21.1 jigsaw structures meet terrain without visual jank, and what custom fae structures are planned to replace disabled vanilla/mod structures. For hands-on building commands and NBT export steps, see [Structure Dev](../../guides/structure-dev/index.md).

## Invariants

- **40-structure keep list only:** All other vanilla and mod structures (plus dungeons, desert wells, fossils, Artifacts campsites, Supplementaries urns, Alex's Caves ruins, YUNG's Bridges, BetterEnd crashed ships, and wild Waystones) are disabled ([ADR 0016](../../decisions/0016-structure-keep-list.md)).
- **No Strongholds, End portals, or End cities:** Stronghold structure sets are emptied so Eyes of Ender fail immediately; End access will be player-earned.
- **No disabled biomes re-enabled for keepers:** Four kept BWG structures (`large_cold_lake`, `red_rock_arch`, `rugged_fossil`, `sharpened_rock`) stay inert because their host biomes are disabled ([ADR 0012](../../decisions/0012-disabling-biomes.md)).
- **YUNG's API jigsaw (`yungsapi:yung_jigsaw`) is the default engine** for pack-built structures, with Structurify for coarse pack-wide placement checks and Lithostitched for exact spawn conditions.
- **Lost structure resources get replacement routes** (recipes, quests, spawns, or custom structures; tracked under B-078).

## Topic Leaves

| File | Kind | Read when you need... |
|---|---|---|
| [Placement & Terrain Physics](placement-and-terrain.md) | reference | Chunk generation order, Beardifier kernel maths & 116-block reach cap, heightmaps, water/aquifers, and why structures clip |
| [Tools, Trees & Pack Rules](tools-and-rules.md) | reference | YUNG's API, Lithostitched, Pillar processor, Structurify knobs, Dynamic Trees avoidance, and the 10 Pack Structure Rules |
| [Custom Structure Candidates](candidates.md) | proposal | Pack-specific story/system places, ADR 0016 structure counterparts, 12-item priority shortlist, and open design questions |
