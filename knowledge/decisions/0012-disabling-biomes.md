---
title: "0012 Disabling Biomes"
summary: Disable 165 unwanted Overworld biomes using each mod's native toggle (82) plus Lithostitched replace_fully injectors (83) with zero new mods.
kind: decision
status: active
updated: 2026-12-30
covers:
  - minecraft/config/biomesoplenty/biome_toggles.json
  - minecraft/config/biomeswevegone/world_generation.json
  - minecraft/config/regions_unexplored/common.json
  - minecraft/kubejs/data/faetouched/lithostitched/biome_injector/**
relates_to:
  - knowledge/world/worldgen/biomes-and-injectors.md
---

# 0012 Disabling Biomes

## Context

After reviewing all Overworld biomes (Round 1: 107 biomes on 2026-11-04; Round 2: 58 more across Terralith, vanilla, RU, and BOP wastelands on 2026-11-18), 165 biomes needed to stop generating. Mod toggles alone fail because disabled BOP, BWG, and RU slots fall back to vanilla biomes — many of which were also disabled (~44% of inland slots would remain disabled). Meanwhile, 16 kept Regions Unexplored biomes depend on vanilla target biomes still existing when RU's `replace_partially` pass executes.

## Decision

Combine native mod config toggles with **Lithostitched `replace_fully` data injectors** (already installed for RU — zero new mods added):

1. **Mod config toggles (82 biomes):** Disable BOP (26), BWG (25), and RU (31) biomes in their native configs (including BOP's `wasteland` and `wasteland_steppe`, whose fallbacks avoid polluting river/beach slots).
2. **`lithostitched:replace_fully` injectors (83 biomes):** Rewrite all 30 disabled vanilla biomes, 49 disabled Terralith biomes, and 4 cold mod biomes (2 BOP, 2 BWG kept enabled in config so injectors catch them before vanilla fallback) under `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/`.

Because `replace_fully` executes *after* TerraBlender and *after* RU's `replace_partially` pass, all 16 vanilla-dependent RU biomes preserve their placements cleanly while disabled targets disappear from `possibleBiomes()`.

## Alternatives Rejected

- **Biome Replacer (new mod):** Rewrites parameter lists *upstream* of Lithostitched, starving the 16 RU biomes that target disabled vanilla biomes. Orphan `biome_replacer.properties` config deleted.
- **Trimmed datapack world preset:** Only affects TerraBlender region 0; BOP tables still emit vanilla fallbacks.
- **`vanilla_overworld_region_weight = 0`:** Removes only the vanilla region, not placeholder fallbacks.
- **Deleting RU placement weights in `common.json`:** Incomplete coverage and risked squeezing sibling RU placements; author preferred one uniform method for all vanilla biomes.

## Consequences

- **151 active Overworld biomes** remain; all 165 disabled biomes have 0 occurrences in `/biome share`. 154 of them show `dims: []` in the export; the 11 that are taken out slice by slice still list the overworld, which is no fault ([which](../world/worldgen/biomes-and-injectors.md)).
- **`#c:is_badlands` (cinnabar)** shrank to 5 kept Terralith biomes (~2.75% land), and vanilla `Adventuring Time` is uncompletable; accepted pending B-026 ore work.
- **Living injector pipeline & retargeting:** Subsequent B-031 balancing/retargeting expanded `biome_injector/` to 274 files and locked `tools/apply-biome-picks.js` to `--check` only. See [Biomes & Injectors](../world/worldgen/biomes-and-injectors.md) for current live state and priority order.
- **Historical Round 1/2 tables, superseded draft rows, `/biomeshare` logs, and TerraBlenderFix surface-bug notes** are preserved verbatim in [archive/pilot-v1-world/0012-disabling-biomes.md](../archive/pilot-v1-world/0012-disabling-biomes.md).

## Revisit If

- A major biome mod update adds or renames biomes requiring a new review pass, or Nether/End biome disables hit WorldWeaver toggle bugs (use dimensional `replace_fully` injectors if so).
