---
title: Worldgen
summary: Overworld biome pipeline, 274 Lithostitched injectors, caves, 10-level tuning ladder, Nether/End/Twilight dimensions, and Fae Glades RFC.
kind: router
status: active
updated: 2026-12-30
relates_to:
  - knowledge/world/index.md
  - knowledge/decisions/0012-disabling-biomes.md
---

# Worldgen

Controls terrain shape, biome placement, climate/visual overrides, cave distribution, and dimension roles across Overworld (Faerie), Nether (Unseelie lands, from the author's notes), End (Veil's edge, proposed), and Twilight Forest (closed).

## Invariants

- **Terrain owner:** Terralith 2.6.2 owns Overworld noise settings, with Underground Rivers layered on top. Tectonic was turned down (2026-11-19). Most cave space is carved by YUNG's Better Caves, and pack files change both ([Caves](caves.md)).
- **Terrain comes later:** the author puts work on the terrain's shape off until the biomes are settled (2026-11-19).
- **165 Overworld biomes disabled:** 82 via mod config toggles (BOP, BWG, RU) and 83 via Lithostitched `replace_fully` / `replace_partially` injectors ([ADR 0012](../../decisions/0012-disabling-biomes.md)).
- **No Biome Replacer; no overwriting injectors with `apply-biome-picks.js`:** After the B-031 retarget, `tools/apply-biome-picks.js` runs `--check` only — edit `biome_injector/` JSON files directly.
- **Explicit host lists for custom biomes:** Each custom biome (such as Fae Glades) names its own explicit host biome list rather than a shared climate tag (author call, 2026-11-24).
- **Performance target:** Small private server running factories later; pregenerate worlds with Chunky and profile with spark.

## Topic Leaves

| File | Kind | Read when you need... |
|---|---|---|
| [Biomes & Injectors](biomes-and-injectors.md) | spec | Live 4-stage TerraBlender + Lithostitched pipeline, priority order, 274 injector files, `pool_*` priority caveat, and tag/ore impacts |
| [Caves](caves.md) | spec | What the caves aim at, which pack file does what, and the traps when tuning them |
| [Worldgen Tuning Ladder](tuning-ladder.md) | reference | 10-level worldgen control reference, Terralith mechanics, existing-world change safety, performance costs, and oversized-zone method |
| [Dimensions](dimensions.md) | spec | Overworld, BetterNether, BetterEnd, and closed Twilight Forest status, applied/pending cuts, and the ruling that BetterNether's and BetterEnd's items stay open |
| [Fae Glades & Wandering NPCs](fae-glades.md) | proposal | Unbuilt draft design for `faetouched:fae_glade`, priority-1100 host injection, glade structure, and seated side-quest NPCs |
