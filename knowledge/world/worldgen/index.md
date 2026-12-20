---
title: Worldgen
summary: Overworld biome pipeline, 274 Lithostitched injectors, 10-level tuning ladder, Nether/End/Twilight dimensions, and Fae Glades RFC.
kind: router
status: active
updated: 2026-12-20
relates_to:
  - knowledge/world/index.md
  - knowledge/decisions/0012-disabling-biomes.md
---

# Worldgen

Controls terrain shape, biome placement, climate/visual overrides, cave distribution, and dimension roles across Overworld (Faerie), Nether (Unseelie lands), End (Veil's edge), and Twilight Forest (closed).

## Invariants

- **Terrain owner:** Terralith 2.6.2 owns Overworld noise settings and cheese caves, with Underground Rivers layered on top. Tectonic was turned down (2026-11-19).
- **165 Overworld biomes disabled:** 82 via mod config toggles (BOP, BWG, RU) and 83 via Lithostitched `replace_fully` / `replace_partially` injectors ([ADR 0012](../../decisions/0012-disabling-biomes.md)).
- **No Biome Replacer; no overwriting injectors with `apply-biome-picks.js`:** After the B-031 retarget, `tools/apply-biome-picks.js` runs `--check` only — edit `biome_injector/` JSON files directly.
- **Explicit host lists for custom biomes:** Each custom biome (such as Fae Glades) names its own explicit host biome list rather than a shared climate tag (author call, 2026-11-24).
- **Performance target:** Small private server running factories later; pregenerate worlds with Chunky and profile with spark.

## Topic Leaves

| File | Kind | Read when you need... |
|---|---|---|
| [Biomes & Injectors](biomes-and-injectors.md) | spec | Live 4-stage TerraBlender + Lithostitched pipeline, priority order, 274 injector files, `pool_*` priority caveat, and tag/ore impacts |
| [Worldgen Tuning Ladder](tuning-ladder.md) | reference | 10-level worldgen control reference, Terralith mechanics, existing-world change safety, performance costs, and oversized-zone method |
| [Dimensions](dimensions.md) | spec | Overworld, BetterNether, BetterEnd, and closed Twilight Forest status, applied/pending cuts, and unresolved BetterNether/BetterEnd item conflict |
| [Fae Glades & Wandering NPCs](fae-glades.md) | proposal | Unbuilt draft design for `faetouched:fae_glade`, priority-1100 host injection, glade structure, and seated side-quest NPCs |
