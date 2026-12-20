---
type: Proposal
title: Caves
description: Adopted (option A, 2026-11-21) and applied, then revised. Option A made caves about 50% larger and cave biomes an even tenth of cave space (11.0%), and disables three Alex's Caves biomes (Magnetic Caves, Toxic Caves, Candy Cavity): Better Caves' cave threshold lowered by 0.03 took open space below the surface from 15.4% to 23.5%, and clamping and flipping the climate's depth stops every mod's own cave-biome placement, so force_placement injectors on 3D cells place them instead. The revision (2026-11-21/22) adds larger cheese chambers, thicker 2D spaghetti tunnels and wider, sparser pillars (26.5% open), after trying a wide tunnel carver (gt2) and thicker noodles; since 2026-11-22 whole cells give cave biomes 86% of noise-cave space, evenly spread, with Abyssal Chasm filling the caves under deep oceans, at about a quarter to a third more generation time. The deep dark and ancient cities are removed (2026-11-22).
tags: [worldgen, caves, biomes]
status: draft
verdict: adopted
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
files: [../../../minecraft/kubejs/data/bettercaves/worldgen/configured_carver/better_cave.json, ../../../minecraft/kubejs/data/faetouched/lithostitched/worldgen_modifier/cave_cheese.json, ../../../minecraft/kubejs/data/minecraft/worldgen/density_function/overworld/caves/pillars.json, ../../../minecraft/kubejs/data/faetouched/lithostitched/worldgen_modifier/cave_wrap_minecraft_overworld_caves_spaghetti_2d.json, ../../../minecraft/kubejs/data/faetouched/lithostitched/worldgen_modifier/cave_depth.json, ../../../minecraft/kubejs/data/faetouched/worldgen/density_function/cave_zone/, ../../../minecraft/kubejs/data/faetouched/lithostitched/biome_injector/cave_zone/, ../../../minecraft/config/alexscaves_biome_generation/, ../../../prototypes/caves/build.js, ../../../prototypes/caves/overlay/kubejs/server_scripts/zz_cave_share.js, ../../../prototypes/caves/report.js, ../../../prototypes/caves/compare-surface.js, ../../../prototypes/caves/cave-biomes.json, ../../../prototypes/caves/sweep.sh]
mods: { bettercaves: "1.21.1-NeoForge-3.1.7", alexscaves: "2.0.4", lithostitched: "1.8.1", terralith: "2.6.2", regions_unexplored: "0.6.3", biomesoplenty: "21.1.0.14", yungscavebiomes: "1.21.1-NeoForge-3.1.1", underground_rivers: "1.0.3", c2me: "0.4.0-alpha.0.124+1.21.1" }
sources:
  - id: runs
    resource: ../../../minecraft/local/cave-tests/
    title: Headless runs, 2026-11-21 and 2026-11-22, seed 7637826658531608882 (git-ignored; each run's caves/*.json, biome-share.json, summary.json and report)
  - id: survey
    resource: ../../../reference/research/2026-11-20-alexscaves.md
    title: Alex's Caves Neo 2.0.4 survey (placement by mixin on MultiNoiseBiomeSource, per-biome configs)
  - id: bcjar
    resource: ../../../minecraft/mods/YungsBetterCaves-1.21.1-NeoForge-3.1.6.jar
    title: YUNG's Better Caves 3.1.6, data/bettercaves/worldgen/configured_carver/better_cave.json, neoforge/biome_modifier/*.json and CaveCarver.class (javap)
  - id: tjar
    resource: ../../../minecraft/mods/Terralith_1.21.1_v2.6.2_Neoforge.jar
    title: Terralith 2.6.2, data/minecraft/worldgen/noise_settings/overworld.json and the density functions it overrides
  - id: ljar
    resource: ../../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Lithostitched 1.8.1, ForcePlacement, ParameterMap.matches, CellularDensityFunction, WrapDensityFunctionModifier (javap)
  - id: urjar
    resource: ../../../minecraft/mods/underground-rivers-1.0.3-neoforge-21.1.jar
    title: Underground Rivers 1.0.3, four lithostitched:wrap_noise_router modifiers at priority 2000
  - id: dist
    resource: /proposals/biome-distribution.md
    title: Biome distribution (the size field, injector priority 900, pools as force_placement with density function keys)
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (the pillars)
---

# The question

The author (2026-11-21): caves about 50% larger overall to start; cave biomes evenly distributed and about a tenth of the cave coverage; Alex's Caves' Magnetic Caves, Toxic Caves and Candy Cavity disabled for thematic reasons.

# Verdict (2026-11-21)

The author: "Go with option A."
- **Spawn distance:** none; "the caves can start at spawn".
- **Inferno:** stays in the pool.
- **The removed biomes' items:** all stay visible for now, on a review list for later ([B-041](/backlog.md); [the list](../../../reference/research/2026-11-21-alexscaves-disabled-content.md): 243 item and block lines, 19 mobs, about 59 advancements).
- **Deep dark:** the author finds it thematically out of place and asked for research on removing it cleanly ([the deep dark note](../../../reference/research/2026-11-21-deep-dark.md)). (Removed entirely on 2026-11-22, see "The deep dark removed" below.) Until the author decides, one injector keeps it by Terralith's window (real depth 1.05-2, erosion <= -0.475). That is not quite today: measured, deep dark keeps about 60% of today's open space (0.96% against 1.63%) and about 70% in the Y -32 to 0 band where ancient cities start (668 open cells against 962).

**Applied** with `node prototypes/caves/build.js --pack --bc 0.03 --zones 256,96,100,0.22`:
- `minecraft/kubejs/data/bettercaves/worldgen/configured_carver/better_cave.json`
- `minecraft/kubejs/data/faetouched/lithostitched/worldgen_modifier/cave_depth.json`
- `minecraft/kubejs/data/faetouched/worldgen/density_function/cave_zone/` (2 files)
- `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/cave_zone/` (26 files): 24 even slices, Abyssal Chasm in every zone under deep ocean, and deep dark by its own window (deep dark's removed on 2026-11-22).
- `"disabled_completely": true` in three files of `minecraft/config/alexscaves_biome_generation/`.

**Confirmed on the headless server with the pack itself** (run `surface-packA`):

| Measure | Today | Applied |
|---|---|---|
| Open below the surface | 15.4% | 23.5% |
| Cave biomes, share of noise-cave space | 49.8% | 11.0% |
| The 24 pooled biomes, each | - | 2.78-4.75% of cave-biome space (even over 26: 3.85%; over the 24 pooled: 3.66%) |
| Abyssal Chasm | 0.01% | 3.41% |
| Deep dark, share of open space | 1.63% | 0.96% |
| Surface | - | 0.20 points moved in all |
| The three disabled biomes | present | absent |

**Not yet checked** (the plan asked for both in the apply run): how many ancient cities generate (moot since they were removed on 2026-11-22), and whether Alex's Caves' remaining cave structures (volcano, dino bowl, ocean trench, forlorn canyon) still fit the zones. Both need real chunks over a wider area than the sampler's patches, or a look in game. Where Abyssal Chasm's and deep dark's rules overlap (deep ocean, low erosion, real depth 1.05-2, inside a zone), both sit at priority 890 and which wins is not known.

**Generation time is noisy:** 288 chunks took 132.1 s in that run, while another session was reading jars, and 107.5 s in a rerun alone (`packA-time`), against 93.9 s for the baseline (one run) and 97.1 s for the prototype (`optionA`). That puts the cost somewhere between 3% and 14%, with run-to-run noise of at least 25 s. Watch it in play; the profile tools in [the chunkgen profile](../../../reference/research/2026-11-19-chunkgen-profile.md) can settle it.

# Revision (2026-11-21): larger tunnels and 85% cave biomes

After playing, the author asked for cave biomes to have about 85% of the underground space, and for large cave tunnels, since caves still felt "very very cramped". Measured on the headless server, all on top of option A as applied.

**Tunnel size.** "Ceiling" and "width" are the size of the opening an open block sits in: sum(len²) / sum(len) of open runs, vertical and along x. This blends every opening together, so a few big tunnels among many narrow ones barely move it. The horizontal rows (every 4th block from Y -60 to 48) also cross open water above ocean floors, which weighs heavily and shrinks the differences in that column.

| Run | Change | Open | Ceiling | Width |
|---|---|---|---|---|
| tbase | as applied | 23.5% | 10.3 | 27.6 |
| t67 | Better Caves' noise 1.5x larger (compressions x0.67) | 21.5% | 11.8 | 30.9 |
| t50 | the same, 2x larger | 20.7% | 13.6 | 33.1 |
| tw | 2x wider, about 3x taller | 19.6% | 15.7 | 33.9 |
| **sp** | **noodle and spaghetti_2d -0.06, cheese -0.08** | **27.3%** | **12.7** | **29.3** |
| gt1 | a wide vanilla-type tunnel carver beside Better Caves: probability 0.05, radii x2-3.5 horizontal, x1.5-2.5 vertical | 24.9% | 10.6 | 27.8 |
| gt2 | the same at probability 0.1, radii x2.5-4 and x2-3 | 29.1% | 12.7 | 29.0 |

**Tried first (the author's call: "Let's start with trying gt2"), then taken out for sp** (commit 3e075eb has its files):
- `minecraft/kubejs/data/faetouched/worldgen/configured_carver/great_tunnel.json`: type `minecraft:cave`, Y from 8 above the bottom to 40.
- `minecraft/kubejs/data/faetouched/neoforge/biome_modifier/add_great_tunnel.json`: adds it to `#minecraft:is_overworld`, like Better Caves' own carvers.
- Written by `node prototypes/caves/build.js --pack --tunnel 0.1,2.5,4.0,2.0,3.0`. It differs from vanilla's `cave.json` in probability, radius multipliers, the Y range and a `yScale` minimum of 0.3 (vanilla 0.1; it sets the height-to-width ratio of the rooms the carver makes 1 time in 4, not of the tunnels, so its rooms are less flat).
- Water rose to 6.7% and lava to 1.3%. Generation took 100.6 s for 288 chunks in one run, within the noise above.

**sp as first tried (the author: "Let's try sp now", replacing gt2):** three Lithostitched `wrap_density_function` files in `minecraft/kubejs/data/faetouched/lithostitched/worldgen_modifier/`, written by `node prototypes/caves/build.js --pack --cheese -0.08 --wrap minecraft:overworld/caves/noodle=-0.06,minecraft:overworld/caves/spaghetti_2d=-0.06` (vanilla `add` only, so C2ME's compiler takes them):
- `cave_cheese.json`: Terralith's cheese caves (`terralith:overworld/reference/cave_cheese`) -0.08, for bigger chambers.
- `cave_wrap_minecraft_overworld_caves_noodle.json` and `cave_wrap_minecraft_overworld_caves_spaghetti_2d.json`: vanilla's noodle and 2D spaghetti tunnels -0.06, for thicker noise tunnels.
- In run sp: 27.3% open below the surface (water 6.2%, lava 1.0%), noise caves alone 13.5% of the noise grid against 7.7% (9.7% against 4.5% in the real-chunk patches), ceiling 12.7 and width 29.3. Cave biomes stayed at 11% of noise-cave space. Better Caves is unchanged. Generation took 112.8 s for 288 chunks in that run, within the noise above.

**Floating pieces (2026-11-22).** In game the author liked sp's overall shape, but saw cut-off floating stalactite and stalagmite pieces, more obviously with gt2. gt2 changed neither the noodles nor the cheese, so the likely cause is carving through the cheese chambers' stone columns. Terralith's pillar function leaves thin columns; Better Caves and gt2's tunnels carve through them afterwards, and the noodles cut them in the noise itself (Terralith's `final_density` takes `min(..., noodle)` outside the `max(..., pillars)`, so noodles win over pillars, while spaghetti_2d and cheese sit inside it and pillars win over them). The author: "I'd like thicker pillars and less carving inside chambers."
- **In the pack since (the author, 2026-11-22: "Pillars are fine"):** sp without the noodle wrap (cheese -0.08 and spaghetti_2d -0.06 stay), and Terralith's pillars widened: `minecraft/kubejs/data/minecraft/worldgen/density_function/overworld/caves/pillars.json` is Terralith's own file (same path in its jar, byte for byte vanilla's) with the `minecraft:pillar` noise's `xz_scale` 25 -> 12 (`node prototypes/caves/build.js --pack --pillar-xz 12`). That stretches the pillar pattern about 2.1x sideways: columns about twice as wide and about twice as far apart, so **about 4x fewer per area**, at about the same share of the volume. A wrap that keeps the original function can't reach the noise's `xz_scale` inside it, so the file is replaced by its path from KubeJS's data, which loads above mod resources. That it wins over Terralith's copy shows in the noise-cave open cells: identical settings give identical counts (optionA, tbase and base0 113,645 each; sp and spnow 242,436 each), and these moved with the pillar setting.
- **Measured, inconclusive:**

| Run | Change | Open | Noise-cave open cells (air, water, lava) | Floating runs per 1000 columns |
|---|---|---|---|---|
| base0 | option A without sp | 23.5% | 113,645 | 1716 |
| spnow | sp as in the pack | 27.3% | 242,436 | 1878 |
| nn | sp without the noodle wrap | 26.5% | 217,511 | 1819 |
| nnp12 | the same, pillars xz 12 | 26.5% | 217,902 | 1813 |
| nnp8 | the same, pillars xz 8 | 26.6% | 218,537 | 1817 |

Dropping the noodle wrap cut noise-cave space by about 10% (242,436 to 217,511 cells). The floating count (runs of 1-6 non-air, non-fluid blocks with open space directly above and below) can't single out free-standing pieces: it also counts glow lichen, vines, sculk veins, amethyst buds and cobwebs hanging in caves as 1-block runs, and most likely the thin floors and ledges between stacked tunnels, since about 1.8 runs per sampled column is far more than the visible floating pieces. Pillars are a small part of the volume, so their width barely moves these numbers.[^runs] The author judges this one in game; a cross-section render or a horizontal-isolation test would measure it, if needed.

**85% cave biomes, first measurement (2026-11-21).** Whole cells (`--zones 256,96,0,1`, run `z100`) give cave biomes 89.8% of noise-cave space, still even (3.27-3.96% each, deep dark 0.96% by its own window); a share of about 0.945 would give 85%. But that run also had **Abyssal Chasm in every underground cell under deep ocean** (its rule takes every zone cell there, and with whole cells that is all of them): it held 33.1% of open real cells (0.56% in tbase). Two of the eight patches lie under deep ocean, and there open space went from 23.5% to 82.0% and from 21.1% to 46.9%; the other six stayed within 0.8 points. So the jump in open space (29.8%) and water (13.0%) came from Abyssal Chasm and very likely its `alexscaves:ocean_trench` structures (water-filled, placed only there), not from ravines: surface biomes carry `minecraft:canyon` too (153 of 155 non-cave overworld biomes after the biome modifiers), so cave biomes at the carver position add none. Across the whole noise grid, though, Abyssal Chasm held 3.74% of cave-biome space in that run, close to an even share: the 33% came from two of eight patches lying under deep ocean, so it needs no cap for evenness. Under deep oceans all cave space is Abyssal Chasm, with its flooded trenches. Carvers follow the biome at the chunk's north-west corner at Y 0 (vanilla 1.21.1 `NoiseBasedChunkGenerator.applyCarvers`; mods' mixins not checked). Alex's Caves' three biomes are not in `#minecraft:is_overworld`, so no Better Caves carving (nor, while gt2 was in, great tunnel carving) starts where they are the carver biome (Primordial Caves and Abyssal Chasm list no carvers; Forlorn Hollows keeps vanilla's). Carving still reaches in: Better Caves carves a chunk once, from the first chunk within 8 whose carver biome lists it (great tunnels ran up to 112 blocks from their start). Only chunks with no such carver biome within 8 chunks go without, mostly under wide deep ocean once Abyssal Chasm fills it.

**Cave biomes at 85%, applied (2026-11-22; the author: "I believe we are ready to move onto cave biome implementation").** Whole cells at share 0.945: every zone cell whose value is under 0.945 holds a cave biome wherever the real depth is at least 0.19, with no distance limit (`node prototypes/caves/build.js --pack --zones 256,96,0,0.945`). The 24 pooled biomes take even slices, Abyssal Chasm every such cell under deep ocean, deep dark its own window (unchanged). The injectors are byte-identical to run `z945-time`'s. Measured (runs `z945`, `z945-time`, `surface-cur`):

| Measure | Before (cells with r 100, share 0.22) | Now (whole cells, 0.945) |
|---|---|---|
| Cave biomes, share of noise-cave space | 11% | **86.3%** |
| Evenness (CV over 26) | 0.29 | **0.15** (deep dark 1.15% by its own window; Forlorn Hollows 3.61%, Primordial 4.20%) |
| Open below the surface (real patches) | 26.5% | 31.1% (water 13.3%: the two deep-ocean patches are almost all Abyssal Chasm now) |
| Generation, 288 chunks | 90.8 s (99.0 s in nnp12, the same pack state) | **122.4 s** alone (`z945-time`); 373.1 s in a run during other load; z100 took 119.8 s |
| Surface (quick `/biomeshare 20000`) | - | 0.35 points moved in all; seven cave biomes now show at 0.01% or less (surface samples under overhangs) |

So cave biomes cost about a quarter to a third more generation time (122 s against 91-99 s), very likely from their own features (lush vegetation, Alex's Caves' structures and the like). Watch it in play. Abyssal Chasm holds 3.68% of cave-biome space here (3.74% in z100). The author kept it filling the caves under deep oceans rather than capping it to a slice, which would leave it at about 0.2% (asked 2026-11-22: "Keep, fill deep oceans").[^runs]

**The deep dark removed (2026-11-22; the author: "Actually, just remove the deep dark entirely").** Two changes, from [the deep dark note](../../../reference/research/2026-11-21-deep-dark.md)'s option 3:
- `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/cave_zone/minecraft_deep_dark.json` removed: nothing else places deep dark once the depth flip is in, so the biome no longer generates; its deep cells go to the pooled biomes.
- `minecraft/kubejs/data/minecraft/tags/worldgen/biome/has_structure/ancient_city.json` is `{"replace": true, "values": []}`: ancient cities could spawn only in deep dark or Terralith's Frostfire Caves (Terralith adds it to that tag), and now they spawn nowhere.
- `prototypes/caves/cave-biomes.json` lists deep dark under `removed`, so regenerating the zones leaves it out.
- **Checked on the headless server** (run `nodeepdark2`; the first try, `nodeepdark`, had the deleted injector put back by the tool's pinning): `/locate biome minecraft:deep_dark` found none "within reasonable distance"; ancient cities rest on the emptied tag (vanilla's tag holds only deep dark and Terralith adds only Frostfire Caves, and KubeJS data overrides both), and `/locate structure minecraft:ancient_city` found none nearby, though with no control run (it reaches about 100 chunks), and the 25 cave biomes took 86.2% of noise-cave space, each 3.66-4.25% of it (CV 0.05).
- **What goes with them**, per the note: music disc 5 (`minecraft:disc_fragment_5`), the Ward and Silence armor trim templates, and Swift Sneak and echo shards as loot. Echo shards stay craftable through Modest Magic's infusing (a sculk catalyst and 8 amethyst shards), and Swift Sneak through Better End's infusion, which is late. Sculk, sensors and catalysts stay through Frostfire Caves' sculk patches, and the Warden very likely does (its worldgen shriekers should summon one by the bytecode; untested in game, an open question in the note). The gas vibration detectors need the sensors.
- **Not done:** giving disc 5 and the two trim templates a new home (for example a NeoForge `add_table` loot modifier on another structure, as in the note) is the author's call.[^runs]

# How caves are made in this pack

- **Terralith owns the overworld noise settings.** Its `data/minecraft/worldgen/noise_settings/overworld.json` is the only one in the jars, so [How far worldgen can be tuned](/proposals/worldgen-tuning.md) is wrong to say no mod changes them. Cheese caves come from `terralith:overworld/reference/cave_cheese`. Spaghetti and noodle caves are vanilla's.[^tjar]
- **YUNG's Better Caves** removes vanilla's `cave` and `cave_extra_underground` carvers from `#minecraft:is_overworld` and adds its own `better_cave` and `surface_cave` (NeoForge biome modifiers). Canyons stay. Its carver settings are plain data in `configured_carver/better_cave.json`, which a file under `kubejs/data/bettercaves/` overrides. A block is carved only where every one of its noise values is at least `noise_threshold`, so a lower threshold means more air.[^bcjar]
- **Underground Rivers** wraps the noise router (final density, barrier, floodedness, vegetation) at about Y 60-68 under low-erosion inland ground. It has no carver.[^urjar]
- **Cave biomes come from five places:**
  - Terralith's climate table (vanilla's lush, dripstone and deep dark, plus Terralith's 11 caves), by climate window, mostly depth 0.15-2.
  - BOP's TerraBlender regions (Glowing Grotto, Spider Nest).
  - YUNG's Cave Biomes' region (Lost Caves, Frosted Caves).
  - Regions Unexplored's injectors (Bioshroom Caves, Ancient Delta) and its 500-block special cells (Prismachasm, Redstone Caves, Inferno).
  - Alex's Caves' mixin, which swaps its biome in after everything else wherever depth >= 0.15 to 0.3 and its sparse cells fall.[^survey]

# Today (measured)

Two samplers, on the headless server with the full pack[^runs]:
- **Real chunks:** 288 chunks in 8 patches of 6x6 on a ring 2,500 blocks out. Every other column, every block below the noise surface. Carvers and structures included.
- **Noise grid:** 63,001 columns 96 blocks apart over a 24,000-block square, every 4th block down. Noise caves only; this is where the biomes are read.

| Y band | open (real) | of which noise caves alone |
|---|---|---|
| -64 to -32 | 17.6% | 2.2% |
| -32 to 0 | 18.1% | 6.7% |
| 0 to 32 | 16.1% | 4.6% |
| 32 to 64 | 15.4% | 5.6% |
| 64 to surface | 6.2% | 3.4% |
| **all** | **15.3%** (air 11.6, water 3.1, lava 0.6) | **4.5%** |

- **About 70% of the open space is carved**, almost all by Better Caves. The noise grid finds 7.7% open from noise caves alone, so the ring of patches catches fewer noise caves than average. A second baseline run gave 15.4%.
- **Cave biomes fill 49.8% of open space**, in 29 biomes, and very unevenly:
  - Lush Caves 16.6% of cave-biome space, Deep Caves 10.1%, Glowing Grotto 9.1%.
  - RU's special-cell biomes (Inferno, Prismachasm, Redstone Caves) about 8.7% each.
  - 14 biomes under 1% of cave-biome space, Tuff Caves 0.00%.
  - Alex's Caves: Primordial 0.99%, Candy 0.38%, Toxic 0.37%, Forlorn 0.22%, Magnetic 0.05%, Abyssal 0.01%.

# Plan (option A, tested whole)

| Measure | Today | Option A (run `optionA`) | Target |
|---|---|---|---|
| Open below the surface (real chunks) | 15.4% | **23.6%** (1.53x) | 1.5x |
| Cave biomes, share of open noise-cave cells | 49.8% (29 biomes) | **9.7%** (26 biomes) | about 10% |
| Evenness of the cave biomes | 0.0-16.6% each, CV 1.18 | **25 of 26 at 2.79-5.31% (even: 3.85%)**; Abyssal Chasm 0.17%; CV 0.25 over 26, 0.16 over 25 | even |
| Generation, 288 chunks | 93.9 s | **97.1 s** (+3%, single runs) | small |
| Surface biomes (`/biomeshare`, 611,524 samples) | - | **0.20 points moved in all, no biome by more than 0.05** | unchanged |

## 1. Caves about 50% larger: Better Caves' threshold

| Run | Change | Open (real chunks) | Water / lava |
|---|---|---|---|
| baseline | none | 15.3-15.4% | 3.1 / 0.6 |
| cheese08 | Terralith cheese -0.08 (`wrap_density_function`) | 16.8% | 3.4 / 0.6 |
| bc025 | cave carvers -0.025 (0.925, 0.795) | 21.7% | 4.6 / 0.9 |
| **optionA** | **cave carvers -0.03 (0.92, 0.79)**, with the zones | **23.6%** | 5.0 / 1.0 |
| bc05 | cave carvers -0.05, caverns -0.05, cavern chance 35 | 29.7% | 6.4 / 1.4 |
| bc10 | cave carvers -0.10, caverns -0.05, cavern chance 35 | 44.7% | 10.0 / 2.2 |

**Lower the two cave carvers' `noise_threshold` by 0.03** (0.95 to 0.92, 0.82 to 0.79) and leave the caverns as they are.
- **Pack file:** one copy of the jar's file, at `minecraft/kubejs/data/bettercaves/worldgen/configured_carver/better_cave.json`.
- **Small steps:** caves react steeply (-0.025 added 6.4 points; -0.05, with the caverns lowered too, doubled them), so later tuning should move in 0.005 steps.
- **Every band grows alike** (27, 28, 26, 24%) apart from the top one (7.0%): the carvers stop at Y 80 and stay 15 blocks under the surface.
- **Rejected as the main lever:** widening the cheese caves added only 1.5 points at -0.08. It is the lever for big open chambers rather than tunnels, if the author wants that look later.

## 2. Cave biomes even, about a tenth: one placement for all

The mods' placements can't be made even by their own settings: five mechanisms with different knobs; YUNG's Cave Biomes and Terralith have no per-biome on/off switch (YCB has per-biome climate windows). So the plan takes over all of them:

1. **Stop every mod's own placement.** A `lithostitched:wrap_noise_router` on `depth` (the router's depth is read only by the biome lookup and the aquifers' deep-dark rule) makes it `-max(depth, 0) - 0.01`.
   - Above the terrain it reads -0.01. Below it, it goes more negative with depth.
   - No climate window, TerraBlender region, RU rule or Alex's Caves test (all need depth >= 0.15) matches any more.
   - The surface biome's depth point 0 is nearest, so **underground takes the biome of the surface above it**.
   - The wrap uses vanilla types only, so C2ME's compiler takes it.
   - The clamp matters: plain `-depth` turned the negative depth above ocean floors positive, and put Lush Caves and RU caves on the ocean surface (run zones2: 7.25 points moved).
2. **Cave zones.** A 3D `lithostitched:cellular` grid (256 x 96 blocks, jitter 0.4) gives each cell a value:
   - A cell whose value is under 0.22 holds a zone: the points within 100 blocks of its centre, where the real depth is at least 0.19.
   - Each zone is about 200 blocks across, and two biomes can stack.
3. **One `lithostitched:force_placement` per cave biome** (26, priority 900) takes an equal slice of the zone values.
   - Each reads the climate `depth` key, which costs nothing, and the two cellular functions. Lithostitched keeps the keys in a `HashMap`, so they are checked in hash order, stopping at the first miss, and it caches each function per lookup.[^ljar] Why the cellular grid costs so little was not traced; the time was measured.

| Run | Zones | Cave biomes | Evenness | Generation |
|---|---|---|---|---|
| zones1 | 3D, depth read through the named density function | 10.7% | CV 0.22 (0.09 over 25) | **1,033 s** |
| zones2 | 3D, climate key, plain `-depth`, share 0.25 | 11.2% | CV 0.24 (0.13 over 25) | 109 s (the ocean leak above) |
| zones2d | 2D (whole columns), share 0.2 | 8.2% | CV 0.25 (0.15 over 25) | 94 s |
| **optionA** | 3D, clamped, share 0.22 | **9.7%** | **CV 0.25 (0.16 over 25)** | **97 s** |

- **Why zones1 cost 10x:** its injectors read depth through the named `minecraft:overworld/depth`. In this pack that function runs Terralith's whole terrain-offset spline again on every lookup. The climate key is computed anyway, so reading it costs nothing.
- **CV over 25** leaves out Abyssal Chasm. On that basis option A is the least even of the four zone runs (0.16 against 0.09-0.15), probably random variation between runs with different cell values. Every one of the 25 stays within 0.7-1.4x of an even share.
- **Abyssal Chasm** gets only 0.17% even with the deep-ocean line loosened from -0.65 to -0.455, because only its own slice's zones under deep ocean (about 4% of zone volume) can hold it. A larger weight would shrink everyone else's slice (weight 20 cuts the others to about 0.58x, so the total falls to about 5.8% unless the share rises). Proposed instead, then applied 2026-11-21: every deep-ocean zone at priority 890 (3.41%, then 3.68% with cave biomes at 85%; headless server, not seen in the client): take it out of the pool and give it every zone cell under deep ocean, at a priority that wins. Its share then equals the deep-ocean fraction of zone volume, about 4%, close to even; the other slices lose the same 4% under the oceans.
- **Deep dark falls about 5x** (measured): 1.63% of open space today, 0.30% in option A (3.13% of cave-biome space). In the Y -32 to 0 band, where ancient cities start, deep-dark open cells drop from 962 to 164. Ancient cities need deep dark at their start, so they would likely become several times rarer. Proposed instead, untested: take deep dark out of the pool and keep it as today with one force_placement copying Terralith's deep-dark window (low erosion, real depth 1 to 2), on top of the even tenth. Count ancient cities in the apply run. (Overtaken: the Terralith-window deep dark was applied 2026-11-21, then deep dark and ancient cities were removed on 2026-11-22; see The deep dark removed.)
- **The real-chunk patches are too few to read biome shares** (one zone or two per patch; option A read 27.7% over 7 biomes there, against 67.9% today). The noise grid has 63,001 columns and every 4th block down. Shares are of noise-cave space; carved air (about 70% of open space) was not read for biomes.

## 3. Magnetic Caves, Toxic Caves and Candy Cavity off

The IDs are `alexscaves:magnetic_caves`, `alexscaves:toxic_caves` and `alexscaves:candy_cavity`. The game reported them in every run, and each has its own file in `minecraft/config/alexscaves_biome_generation/`.
- Set `"disabled_completely": true` in each of the three files, Alex's Caves' own switch.
- Leave the three out of the zone injectors. The depth wrap already stops Alex's Caves' own placement of all six; the other three come only from zones.
- Confirmed in optionA: none of the three appears underground or at the surface.

What goes with them:
- Their ores, blocks and drops: galena and neodymium (magnetic), radrock uranium (toxic), the candy blocks and foods.
- So the **Nuclear Furnace can't be built**: its component needs `alexscaves:charred_remnant`, which only the Toxic Caves' Brainiac drops (read from the jar's loot); `alexscaves:uranium_rod` comes only by a Tremorzilla boss route ([Alex's Caves](/mods/alexscaves.md), the review list).
- Their 7 structures: the ferrocave; the acid pit; the cake cave, licowitch tower, donut arch, soda bottle and gingerbread town.
- Their mobs.
- Their cave tablets and cave maps lead nowhere: the tablets still drop in vanilla structure loot. Hiding those items is a separate step (the author's call).

# Side effects

- **Ores:** they follow the surface biome above more often: with fewer cave biomes, more of the underground gets the surface biome's tag-based ore modifiers. That was true of option A's 11%; since 2026-11-22 whole-cell zones give cave biomes about 86% of noise-cave space, so most of the underground takes a cave biome, not the surface biome above. Larger caves also leave fewer solid blocks. Both are left for the later ore work (the author, 2026-11-21).
- **Flooding:** water rose from 3.1% to 5.0% and lava from 0.6% to 1.0%. More open space below sea level fills from aquifers, and Better Caves' liquid regions fill below Y -55 (water chance 40).
- **Carvers depend on the biome.** Cave biomes carry their own carver lists, so zones alone moved open space by up to 1.8 points (zones2d, 17.2%). The 23.6% above includes this.
- **Pools extend underground:** the surface pools' injectors cap depth at 0.15, which -0.01 and below pass. Consistent with "underground takes the surface biome above".
- **Ancient cities:** see the deep dark point under plan step 2.
- **Alex's Caves' remaining cave structures check their biome:** the dino bowl, ocean trench and forlorn canyon size themselves to it (`AbstractCaveGenerationStructure.biomeContinuesInDirectionFor`), and the volcano looks for Primordial Caves around its start (`ACMath.getBiomesWithinAtY`). Zones about 200 blocks across in 96-tall cells may cut or stop them. Not measured; look in the apply run.
- **Alex's Caves' "no nearer than 400-650 blocks to spawn" no longer applies.** A distance key can bring it back if wanted.
- **The aquifers' deep-dark rule** (no surface-level water where erosion < -0.225 and depth > 0.9) no longer fires. Minor, not measured.

# Limits of these numbers

- One seed. 288 chunks on one ring for volume. A 24,000-block square (columns 96 apart, every 4th block down) for biomes, noise caves only: carved air is not in the biome shares.
- Generation times are from the headless server with C2ME and include the sampler's own noise reads. Generation time was recorded once per setup here; the apply run later measured its run-to-run noise at at least 25 s (132.1 s with another session reading jars against 107.5 s rerun alone, so a rough lower bound; see Verdict): bc025 alone took 96.5 s, so the zones' own share of option A's +3% is within it. The whole cavechunks command (with sampling) varied by 76 s between the two baseline runs.
- The headless server ran the committed gases scripts, because the working copy didn't start (another session's work in progress).
- Nothing here was run in the game client.

# Options and trade-offs

| Option | Gives | Costs |
|---|---|---|
| **A (recommended):** Better Caves -0.03, 3D zones at share 0.22, the three AC biomes off | Every target met in the test (above), apart from deep dark and Abyssal Chasm (their own rules, untested) | Underground follows the surface biome; 33 new data files (generated) |
| B: as A with 2D zones | The same share and evenness | Each zone is one biome top to bottom, nothing stacks |
| C: volume only, thin the mods' own cave biomes by their settings | Fewer files | Not even (five mechanisms); YCB and Terralith have no per-biome on/off switch; can't reach 10% without the depth wrap anyway |

# Rough cost

About an hour and a half: move `build.js` into `tools/` with a pack mode, add the deep dark and Abyssal Chasm rules, write the files, one confirming run with the pack itself (shares, the surface, ancient cities), review and commit. New pack files:
- One Better Caves file.
- One router wrap.
- Two density functions.
- 26 injectors in `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/cave_zone/`.
- Three Alex's Caves configs.
- The cave biome IDs added to `reference/dumps/extra-ids.txt` (the dumps hold no biomes).

New worlds only, like every worldgen change.

# How it serves the pillars

- **Two tracks (1):** larger caves give the explorer more to cross and the builder more room underground. An even spread means each cave biome is a find of the same rarity.
- **Factorio scale (2):** bigger caves make underground factory space and longer cave runs.
- **The story:** the three removed biomes (magnets, radiation, candy) don't fit the fae realm. Every remaining cave biome stays, at an equal share.

# Questions for the author

1. Option A, B or C? 3D zones (two biomes can stack) or 2D (one biome per zone, top to bottom)?
2. Deep dark kept as today (ancient cities as common as now), or in the even pool (about 5x rarer)?
3. Should zones stay out of Alex's Caves' old spawn distance (400-650 blocks), or anywhere?
4. Regions Unexplored's Inferno (lava, nether-like) appears underground today at 4.4% of open space. Keep it in the pool?
5. Hide the three removed biomes' items (tablets, maps, uranium rods), or leave them?

# Footnotes

[^tjar]: Terralith 2.6.2 jar; the researcher's read of the noise settings and density functions, 2026-11-21.
[^bcjar]: Better Caves 3.1.6 jar: `better_cave.json` and `CaveCarver.class` (a cell is carved only if no noise value is below its threshold).
[^urjar]: Underground Rivers 1.0.3 jar, `data/underground_rivers/lithostitched/worldgen_modifier/`.
[^survey]: [Alex's Caves survey](../../../reference/research/2026-11-20-alexscaves.md) and each mod's configs.
[^runs]: `minecraft/local/cave-tests/<run>/` (the revision: tbase, t67, t50, tw, sp, gt1, gt2, z100; floating pieces, 2026-11-22: base0, spnow, nn, nnp12, nnp8; 85%: z945, z945-time, surface-cur; deep dark removed: nodeepdark, nodeepdark2; baseline, surface-base2, bc05, bc10, cheese08, bc025, zones1, zones2, zones2d, optionA, and with the applied pack surface-packA and packA-time), made with `prototypes/caves/sweep.sh`; surface shares compared with `prototypes/caves/compare-surface.js`.
[^ljar]: Lithostitched 1.8.1 jar: `ForcePlacement.matches` passes a per-lookup `HashMap` of density values; `ParameterMap` copies its keys into a `java.util.HashMap`, and `matches` walks them in that order and returns at the first key out of range.
