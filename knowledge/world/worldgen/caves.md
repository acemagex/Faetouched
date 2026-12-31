---
title: Caves
summary: What the caves aim at (large, thick pillars, 85% cave biomes, no deep dark), which pack file does what, and the traps when tuning them.
kind: spec
status: active
updated: 2026-12-31
covers:
  - minecraft/kubejs/data/bettercaves/worldgen/configured_carver/better_cave.json
  - minecraft/kubejs/data/minecraft/worldgen/density_function/overworld/caves/pillars.json
  - minecraft/kubejs/data/faetouched/lithostitched/worldgen_modifier/cave_*.json
  - minecraft/kubejs/data/faetouched/lithostitched/biome_injector/cave_zone/**
depends_on:
  - knowledge/world/worldgen/biomes-and-injectors.md
relates_to:
  - knowledge/world/worldgen/tuning-ladder.md
  - knowledge/gameplay/materials/metals-and-ores.md
---

# Caves

## What the Author Wants (November 2026)

- **Large tunnels and chambers.** The caves felt "very very cramped".
- **Thicker pillars and less carving inside chambers,** so that no cut-off pieces of stalactite float in them.
- **Cave biomes in about 85% of the underground,** each with about an equal share.
- **Abyssal Chasm fills the caves under deep oceans.** It is not cut down to an equal share.
- **No deep dark and no ancient cities.** Music disc 5, the Ward and Silence armour trims and Swift Sneak lose their usual chests with them; a new home for them is the author's to choose.
- **Three Alex's Caves biomes are off** because they don't fit the theme: Candy Cavity, Magnetic Caves and Toxic Caves (`minecraft/config/alexscaves_biome_generation/`).

## Who Carves

- **YUNG's Better Caves** carves most of the open space, about 70% when it was measured. It replaces vanilla's cave carvers; ravines stay.
- **Terralith** brings the noise caves: its own large chambers and pillars, with vanilla's thin tunnels.
- **Underground Rivers** wraps the noise at about Y 60 to 68 and has no carver.

## Which File Does What

Paths are under `minecraft/kubejs/data/`. All but the last two are written by `node prototypes/caves/build.js --pack`, whose header lists every option.

| File | What it does |
|---|---|
| `bettercaves/worldgen/configured_carver/better_cave.json` | Better Caves' own file with two `noise_threshold` values 0.03 lower (0.92 and 0.79). Lower carves more |
| `faetouched/lithostitched/worldgen_modifier/cave_cheese.json` | Terralith's chambers, -0.08: larger |
| `.../cave_wrap_minecraft_overworld_caves_spaghetti_2d.json` | The flat noise tunnels, -0.06: thicker |
| `minecraft/worldgen/density_function/overworld/caves/pillars.json` | Terralith's own file with the pillar noise's `xz_scale` at 12 instead of 25: pillars twice as wide and twice as far apart |
| `.../cave_depth.json` | Turns the depth that biomes read, so that no mod places its cave biomes by its own rules and the ground takes the biome above it |
| `faetouched/lithostitched/biome_injector/cave_zone/` (25 files) | Cells of 256 x 96 blocks. 94.5% of them hold a cave biome from a depth of 0.19 down, 24 biomes in even slices, Abyssal Chasm under deep oceans |
| `minecraft/tags/worldgen/biome/has_structure/ancient_city.json` | Emptied, so ancient cities have nowhere to stand |
| `underground_rivers/worldgen/placed_feature/river_lichen.json` | Underground Rivers' own file with 8 attempts in each chunk instead of 64: less lichen, faster new land. Written by hand |

The cave biomes cost about a quarter to a third more time when new land is made (measured in November 2026), very likely through their own plants and structures. Of all the time spent making land, Better Caves took about 12% and the lichen of Underground Rivers about 7%, before it was thinned to an eighth ([profile](../../../reference/research/2026-11-19-chunkgen-profile.md)). The proposal for Streams is in [its note](../../technical/mods/worldgen/streamsreflowing.md).

## Changing and Testing Them

These options give the first six files of the table. Each number but those of `--pillar-xz` and `--zones` is added to or taken from **the mod's own value**, not from what the pack has now:

```bash
node prototypes/caves/build.js --out <new folder> --bc 0.03 --cheese -0.08 --pillar-xz 12 --wrap "minecraft:overworld/caves/spaghetti_2d=-0.06" --zones 256,96,0,0.945
```

- **Direction:** a larger `--bc` carves more. For `--cheese` and `--wrap` a lower number carves more. The last number of `--zones` is the share of cells with a cave biome; the biomes and their weights are in `prototypes/caves/cave-biomes.json`.
- **Run it in the checkout that has the mods:** `--bc` and `--pillar-xz` read the jars in `minecraft/mods/` by file name. `BC_JAR` in the script must name the installed Better Caves jar.
- **Measure a variant** before it goes into the pack: `sh prototypes/caves/sweep.sh <name> "<options>"`. It starts a headless server on a fixed seed with the variant laid over the pack, so give it only what differs. `node prototypes/caves/report.js minecraft/local/cave-tests/<name>` then prints how much is open at each height, and which biomes are there. It is a heavy run ([waiting in line](../../guides/testing/waiting-in-line.md)).
- **Into the pack:** the same options with `--pack` in place of `--out`. With `--zones` it refuses while the `cave_zone/` folder exists: recycle that first.
- **In the game** a change shows only in land made after it, in a world opened anew.

## Traps

- **Thresholds react steeply.** 0.025 lower gave 40% more open space, 0.05 with larger caverns twice as much. Move them in steps of 0.005.
- **Don't widen vanilla's `noodle` tunnels.** They are cut after the pillars and slice through them, which made the floating pieces. A wide tunnel carver beside Better Caves was tried and dropped for the same reason.
- **Three files are whole copies of a mod's file** (`better_cave.json`, `pillars.json`, `river_lichen.json`). Compare them with the jar at each update of Better Caves, Terralith or Underground Rivers. Deleting one changes the caves without a word.
- **`cave_depth.json` must clamp first** (`-max(depth, 0)`). Plain `-depth` puts cave biomes on the ocean's surface.
- **Read the climate's `depth` in an injector, never `minecraft:overworld/depth`:** the second made new land ten times slower ([lessons](../../lessons/worldgen.md)).
- **An ore tied to a surface biome mostly fails underground,** since the ground there belongs to a cave biome ([ores](../../gameplay/materials/metals-and-ores.md#worldgen-151-active-overworld-biomes)).

## Not Yet Seen in the Game

- Whether Alex's Caves' own structures (volcano, dino bowl, ocean trench, forlorn canyon) fit the zones.

## Sources

- Measurements and every variant tried: [caves.md](../../archive/proposals/caves.md) (archived).
- Deep dark, and what goes with it: [research note](../../../reference/research/2026-11-21-deep-dark.md).
