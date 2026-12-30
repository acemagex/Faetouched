---
title: Biomes & Lithostitched Injectors
summary: Live Overworld biome pipeline — TerraBlender regions, Lithostitched 4-stage injector order, 165 disabled biomes, priority stack, and tag impacts.
kind: spec
status: active
updated: 2026-12-30
covers:
  - minecraft/kubejs/data/faetouched/lithostitched/biome_injector/**
  - minecraft/config/biomesoplenty/biome_toggles.json
  - minecraft/config/biomeswevegone/world_generation.json
  - minecraft/config/regions_unexplored/common.json
  - tools/biome-replacements.json
depends_on:
  - knowledge/decisions/0012-disabling-biomes.md
relates_to:
  - knowledge/world/worldgen/tuning-ladder.md
  - knowledge/world/worldgen/fae-glades.md
---

# Biomes & Lithostitched Injectors

## Invariants

- **151 active Overworld biomes** remain after disabling **165** biomes (82 by mod toggle, 83 by Lithostitched injectors; [ADR 0012](../../decisions/0012-disabling-biomes.md)).
- **`tools/apply-biome-picks.js` is `--check` only:** Do not write through it — doing so would strip `priority: 900` from the retargeted injectors and flag B-031 balancer files as stale. Edit JSON files under `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/` directly.
- **No self-chaining `replace_fully` targets:** `replace_fully` executes in a single pass (first match wins), so a `replace_fully` replacement must be an enabled biome and not also a `replace_fully` target.
- **Keep `TerraBlenderFix` disabled:** Its `SurfaceRuleManager` mixin flattens namespaced surface rules into one sequence, letting Climate Rivers' unguarded grass rule turn deserts and badlands into grass.
- **Always register new biome IDs** in `reference/dumps/extra-ids.txt` before referencing them in pack files.

## What the Layout Aims At

The author's goals, set in November 2026. The files below carry them out.

- **About equal shares for every land biome, for now.** Each is to have half to twice an equal share; 102 of 109 did at the last measurement at the surface. Rarity can be tuned later. The `balance_*` and `retarget_*` files do this.
- **Sizes from small to massive on a bell curve.** Five router wraps (`worldgen_modifier/size_*.json`) stretch the climate noise in some zones, so that massive patches, about three times the usual width, cover about a quarter of the land. A stretch beyond that needs a change of terrain. Design and tests: [biome size](../../../prototypes/biome-size/README.md).
- **Small pools of a completely random biome inside larger ones,** whatever the climate, for interesting zones: the `pool_*` files ([biome pools](../../../prototypes/biome-pools/README.md)). They also cover rivers and rename the stretch they cover.
- **Kept rare:** Terralith's three floating-island skylands, `terralith:mirage_isles` and `minecraft:mushroom_fields`. `biomeswevegone:eroded_borealis` is cut to about a tenth (`rare_borealis_*`, never measured); `tools/biome-replacements.json` still names it as a replacement.
- **Every wood and tree kind of a disabled biome grows in a kept one** ([Dynamic Trees](../../technical/mods/worldgen/dynamictrees.md)).

## Live Overworld Selection Pipeline

For every biome sample point in `minecraft:overworld`, Lithostitched's `InjectorBiomeSource` resolves the biome in strict order:

1. **Base resolver (TerraBlender + Terralith):** Picks a region — vanilla/Terralith (region 0, weight 6), YUNG's Cave Biomes (weight 3), BOP (10, 8, 2), or BWG (8, 8, 8) — and looks up climate. Disabled BOP/BWG entries already fall back toward vanilla here; RU's disabled entries simply register no placement.
2. **`force_placement`** (lowest `priority` first; first match returns immediately):
   - **25 cave-zone injectors** (`alexscaves_abyssal_chasm.json` at priority `890`; 24 others at `900`).
   - **104 biome-pool injectors** (`pool_*.json`, written by `prototypes/biome-pools/build.js` with equal slices of `faetouched:pool/pick`). **Caveat:** pool files carry no `priority` field, so they run at Lithostitched's default `1000` (behind cave zones).
3. **`dispatch_alternate_layout`** (swaps biome and continues).
4. **`replace_partially`** (lowest `priority` first; first match kept):
   - **Pack injectors at `priority: 900`:** `balance_*` (43), `retarget_*` (33), `rare_borealis_*` (2), `twilight/` (12: clearing, dark forest, dense forest, dense mushroom forest, enchanted forest, fire swamp, firefly forest, forest, mushroom forest, spooky forest, stream, swamp).
   - **Regions Unexplored placements at default `1000`** (29 active placements; 16 kept RU biomes depend on vanilla targets still existing before step 5).
   - **Reserved for future custom biomes (`1100`):** Runs after pack and RU patches so custom glades sit only inside visible hosts.
5. **`replace_fully`** (runs last, single pass; removes targets from `possibleBiomes()`):
   - Rewrites the disabled vanilla and Terralith biomes that step 4 leaves (23 and 45), and selected cold mod biomes (`priority: 900` on retargeted files). The 11 that `retarget_*` files take out slice by slice (vanilla desert, forest, old growth spruce taiga, plains, savanna, snowy plains, taiga; Terralith brushland, forested highlands, highlands, yellowstone) stay in `possibleBiomes()`.

In total, the pack loads **274 injector JSON files** under `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/` alongside **29 RU placements** (303 Overworld injectors logged at startup).

## Per-Namespace Disable Mechanism

| Namespace | Disabled | Route | Config / Folder |
|---|---:|---|---|
| `biomesoplenty` | 28 | Config toggle (26) + injector (2) | `minecraft/config/biomesoplenty/biome_toggles.json` |
| `biomeswevegone` | 27 | Config toggle (25) + injector (2) | `minecraft/config/biomeswevegone/world_generation.json` |
| `regions_unexplored` | 31 | Config toggle (`"enabled": false`) | `minecraft/config/regions_unexplored/common.json` |
| `minecraft` | 30 | `lithostitched:replace_fully` (23) + sliced `retarget_*` `replace_partially` (7) | `kubejs/data/faetouched/lithostitched/biome_injector/` |
| `terralith` | 49 | `lithostitched:replace_fully` (45) + sliced `retarget_*` `replace_partially` (4) | `kubejs/data/faetouched/lithostitched/biome_injector/` |

BOP's two wastelands (`wasteland`, `wasteland_steppe`) are disabled via toggle (falling back to vanilla desert/badlands and thus into `joshua_desert` / dry replacements) rather than direct rows, by the author's call: river and stony shore slots go back to vanilla, while hot beaches become `joshua_desert` too.

## Switching Off One More Biome

A Biomes O' Plenty, Oh The Biomes We've Gone or Regions Unexplored biome has a toggle in its config above. A vanilla or Terralith biome has none and needs a replacement. Write one file into `biome_injector/`, or add the biome to the `targets` of the file that already has the replacement you want:

```json
{
  "type": "lithostitched:replace_fully",
  "dimension": "minecraft:overworld",
  "priority": 900,
  "targets": ["terralith:jungle_mountains"],
  "replacement": "terralith:amethyst_rainforest"
}
```

- **`priority`:** every `replace_fully` file of the pack has `900`.
- **Each biome is a target once** in all `replace_fully` files. Search the folder for its ID first, also as a `replacement` in other files. What `balance_*` and `retarget_*` place is overwritten by the new file; what a pool or cave-zone file places (`force_placement`) is not, since those return before this step.
- **Which biomes stay is the author's choice,** kept in `visualizer/biome-picks.json`. A biome marked `disable` there that has no toggle also needs its row in `tools/biome-replacements.json`.
- **`node tools/apply-biome-picks.js --check`** compares those two files. It needs the visualizer's data (`visualizer/public/data/`, not in git), and always reports injector files as changed or stale, for the reason given under Invariants.
- **Its trees go with it.** Run `node tools/tree-inventory.js` after a new export, then `node tools/apply-tree-hosts.js --check`: it names a tree kind that has lost its last biome, and nothing runs it by itself. Give that kind a new home in `tools/tree-hosts.json`.
- **The files are read as a world opens,** not by `/reload`. Land that is already generated keeps its biomes.

## Active Consequences & Tag Impacts

- **Cinnabar (`#c:is_badlands`):** `faetouched:ore_cinnabar` targets `#c:is_badlands`, which now matches only 5 kept Terralith biomes (`white_mesa`, `snowy_badlands`, `savanna_badlands`, `red_oasis`, `painted_mountains` — ~2.75% of surface samples). Accepted until the B-026 ore rebalance.
- **Below the surface the biome is a cave biome:** cave biomes hold about 86% of the space of the noise caves, so an ore bound to a surface tag (cinnabar, mountain nickel) mostly fails its biome check down there. Read from the files, not seen in the game.
- **Thinned vanilla resources:** Bog iron (swamps) and nickel (mountains) thinned; cactus, sweet berries, and melons remain in fewer biomes; terracotta/red sand sources depend on kept Terralith mesa biomes.
- **Advancements:** Vanilla `Adventuring Time` is uncompletable due to disabled vanilla biomes.
- **Pools extend underground:** `cave_depth.json` rewrites depth as `-max(depth, 0) - 0.01`, so pool guards (`depth <= 0.15`) pass at every Y until a cave-zone injector takes over.

## Verification Workflow

- Generate a fresh test world with fixed seed; pregenerate with Chunky and profile with spark.
- Confirm Lithostitched startup log reports zero codec/registry errors and 154 of the 165 disabled biomes show `dims: []` in visualizer exports. The 11 taken out slice by slice (step 5 above) still list the overworld there: judge those by their share in `/biome share`, which is 0.
- Run `/biome share` (grid sample without chunk generation) to measure real land shares into `minecraft/local/visualizer/biome-share.json`. Every run rewrites the file, so rerun before citing. Shares by mod from the run of 2026-11-20 (Y 64) are older than the balancing: don't use them.

## Open Questions

- Whether malformed `biome_injector` JSON hard-fails world load or logs silently.
- Whether `dtbop` / `dtbwg` Dynamic Trees addons inspect disabled biome lists cleanly at runtime.
- Whether pool (`depth <= 0.15`) and cave-zone (`depth <= -0.2`) overlap causes any unintended cell swaps at priority `900` vs `1000`.
- Which bog biomes host future bog-iron ore features (B-026).

## Sources

- Archived v1 snapshots: [0012-disabling-biomes.md](../../archive/pilot-v1-world/0012-disabling-biomes.md), [worldgen.md](../../archive/pilot-v1-world/worldgen.md), [fae-glades.md](../../archive/pilot-v1-world/fae-glades.md).
- Jar evidence & tables: `reference/research/2026-11-04-biome-disable.md`, `visualizer/biome-picks.json`.
