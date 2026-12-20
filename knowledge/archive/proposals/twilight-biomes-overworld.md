---
type: Proposal
title: Twilight biomes in the overworld
description: Adopted (2026-11-18), with 12 biomes. Remake Twilight's biomes for the overworld, taking their effects and all their flora, with trees from the Dynamic Trees port. Keeping Twilight's biome IDs and replacing the files carries over foliage, grass, dynamic trees and mushrooms; thick fog is inert while BCLib's custom fog is on (kept so, 2026-11-18), and structures and locks have to be switched off. Built in two slices (2026-11-18), both loaded in game.
tags: [worldgen, biomes, mobs]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:10Z }
verdict: adopted
mods: { twilightforest: "4.8.3345", dttwilightforest: "1.0.0", lithostitched: "1.8.1", dynamictrees: "1.7.2", dynamictreesplus: "1.3.2", kubejs: "2101.7.2-build.381", iris: "1.8.14-beta.1+mc1.21.1", sodium: "0.8.15+mc1.21.1", bclib: "21.0.35", wover: "21.0.37" }
sources:
  - id: tf
    resource: ../../../minecraft/mods/twilightforest-1.21.1-4.8.3345-universal.jar
    title: Twilight Forest 4.8.3345 jar, data files and classes read with javap, and its nested tf-asm coremod jar
  - id: litho
    resource: ../../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Lithostitched 1.8.1 jar, injector classes read with javap
  - id: dt
    resource: ../../../minecraft/mods/dynamictrees-neoforge-1.21.1-1.7.2.jar
    title: Dynamic Trees 1.7.2 jar, LeavesProperties read with javap
  - id: port
    resource: ../../../minecraft/mods/dttwilightforest-1.21.1-1.0.0.jar
    title: The dttwilightforest port, its world_gen, species and leaves_properties files
  - id: kjs
    resource: ../../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS jar, how its file pack sits above the mods
  - id: nf
    resource: ../../../mmc-pack.json
    title: NeoForge 21.1.265's patched RegistryDataLoader and FalseCondition, read with javap from neoforge-21.1.265-client.jar
  - id: vanilla
    resource: ../../../mmc-pack.json
    title: Minecraft 1.21.1 classes read with javap from Prism's client-1.21.1-20240808.144430-srg.jar (ChunkGeneratorStructureState)
  - id: fogscript
    resource: ../../../minecraft/kubejs/client_scripts/biome_shots.js
    title: The pack's own client script, which already sets fog distance through RenderFog
  - id: export
    resource: ../../../visualizer/public/data/biomes.json
    title: The visualizer's biome export (tags of all 22 Twilight biomes)
  - id: mobs
    resource: /decisions/0011-fae-and-fantasy-mobs.md
    title: Decision 0011, Twilight Forest for its mobs, dimension to be disabled (B-022)
  - id: biomes
    resource: /decisions/0012-disabling-biomes.md
    title: Decision 0012, the biome pipeline, injectors and real land shares
  - id: client
    resource: ../../../mmc-pack.json
    title: Minecraft 1.21.1 ClientLevel, FogRenderer and CubicSampler read from Prism's client-1.21.1-20240808.144430-srg.jar with tools/jar.js
  - id: bclib
    resource: ../../../minecraft/mods/bclib-21.0.30.jar
    title: BCLib 21.0.28 jar, FogRendererMixin and CustomFogRenderer read with javap (by a reviewer, 2026-11-18)
  - id: iris
    resource: ../../../minecraft/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar
    title: Iris jar, META-INF/neoforge.mods.toml, which switches off Sodium's mixin.features.render.world.sky group
  - id: sodium
    resource: ../../../minecraft/mods/sodium-neoforge-0.8.14-beta.2+mc1.21.1.jar
    title: Sodium 0.8.13 jar, its ClientLevelMixin, FogRendererMixin and FastCubicSampler (read by a reviewer from the bundled inner jar)
  - id: hosts
    resource: /proposals/tree-hosts.md
    title: Tree hosts, how Dynamic Trees picks species per biome (its "How trees reach the world")
---

# Verdict (2026-11-18)

**Adopted: option 1, keeping Twilight's IDs.** The author's rule was to keep them if the effects need it, and they do: the patterned foliage is looked up by biome ID, so only Twilight's IDs keep it.

The author's answers to the questions below:

1. **IDs:** kept, as above.
2. **Biomes, 12:** `spooky_forest`, `dark_forest`, `firefly_forest`, `enchanted_forest`, `forest`, `fire_swamp`, `clearing`, `dense_forest`, `stream`, `mushroom_forest`, `dense_mushroom_forest` and `swamp`. Compared with the table below, `stream` is added, though this proposal had left it out, and `snowy_forest`, `highlands` and `oak_savannah` are not taken. Three have locks to switch off: `swamp` (hunger), `dark_forest` (darkness) and `fire_swamp` (fire).
3. **Trees:** the author asked whether there is any control, since these are Dynamic Trees. There is, per biome: a `replace` section in `minecraft/trees/dynamictrees/world_gen/default.json` sets a biome's species mix, density and chance, and it is read after every addon's file, the port's included.[^hosts] The first build keeps the port's mixes, and any biome's mix can change after it's seen. That includes moving `spooky_forest` from bare spooky canopy toward Twilight oak, so the patterned foliage shows.
4. **Thick fog:** `spooky_forest` only.
5. **Dark sky:** yes, because it changes smoothly. The overworld's sky and fog colours are averaged over the biomes around the camera: `ClientLevel.getSkyColor` and `FogRenderer` both call `CubicSampler.gaussianSampleVec3` on the biomes' colours, over a grid 6 cells wide of 4-block cells, so about 24 blocks.[^client] Sodium would redirect both calls to its own `FastCubicSampler.sampleColor`, which blends the same grid the same way, but in this pack Iris switches that mixin group off (the game log: "Force-disabling mixin 'features.render.world.sky.FogRendererMixin' as rule 'mixin.features.render.world.sky' (added by mods [iris]) disables it and children", 2026-11-18), so vanilla's sampler runs. Either way the result holds, and the author saw the sky change in game.[^sodium] Not seen in game: how dark the sky looks at noon, and whether a shader pack (Iris is installed) draws its own sky over it.
6. **Music:** not a concern; each biome file keeps what Twilight's effects block holds.
7. **Flora:** all kept. So B-022's step 3 has to leave every Twilight plant and block these biomes can give visible in EMI. The small ruins (`druid_hut`, `well_placer`, `foundation`, `grove_ruins`, `graveyard`, `stone_circle`, `monolith`) aren't flora, so they go unless the author asks for them. They are placed features in the jar, not structures (none is under `worldgen/structure/`), so the tags don't remove them: they go by being left out of each remade biome file. The one real structure in a chosen biome is `swamp_hollow_tree`, placed by name in `twilightforest:swamp`, which needs its own change (see Options).

The build is backlog item B-035.

**Narrowed by the biome balancer (B-031 step 4, 2026-11-20):** `firefly_forest`, `forest` and `spooky_forest` hold too much land for an even share per biome, so part of their weirdness ranges now go to other biomes (Twilight's `dense_mushroom_forest`, `mushroom_forest`, `enchanted_forest` and `dark_forest` among them); the files under `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/twilight/` hold the current ranges, and [Biome distribution](/proposals/biome-distribution.md) "Step 4" the reasons.

## Build, slice 1 (2026-11-18): `spooky_forest` and `enchanted_forest`

Run in game by the author the same day: **both forests work**, and the spooky forest's sky colour changes, but no fog showed, because BCLib draws the fog (see "Fog"). The author's call: the spooky forest goes without fog, and BCLib's fog stays (2026-11-18). BetterEnd and BetterNether stay for those dimensions' worldgen; only their processing machines are to be disabled and hidden (the author, 2026-11-18).

- **Biome files:** `minecraft/kubejs/data/twilightforest/worldgen/biome/spooky_forest.json` and `enchanted_forest.json`, made by a script from the two jar files. They keep Twilight's `effects`, temperature, downfall and precipitation (none in the enchanted forest). Carvers and the underground steps come from vanilla's `dark_forest` and `forest` (from `minecraft-1.21.1-client.jar`, not Terralith's overrides), in vanilla's order. Twilight's flora goes in its own steps: roots, torchberries and the enchanted forest's four oreberries underground; grasses, ferns, mayapples, fiddleheads, flowers, fallen logs, hollow logs and stumps, webs, fallen leaves and the enchanted vines on top. Left out: every tree feature (Dynamic Trees places the port's trees), the ruins (`graveyard`, `druid_hut`, `well_placer`, `foundation`, `grove_ruins`, `stone_circle`, `monolith`), the `pumpkin_lamppost` (built, not flora), Twilight's `dense_water_lake`, `wood_roots` and legacy ores. `outside_stalagmite` (stone spikes) stays, a judgement call: natural, though not flora.
- **Spawners are empty**, as recommended, so until B-022's rules nothing spawns there but what tag-based modifiers add, such as Longwings' butterflies: no monsters at night either.
- **Tag:** `minecraft/kubejs/data/minecraft/tags/worldgen/biome/is_overworld.json` adds both, so the pack's ore modifiers, and its coal and iron removal, reach them. It also lets vanilla's stronghold (`has_structure/stronghold` names `#minecraft:is_overworld`) choose these two biomes, inside Twilight's dimension as well; and through NeoForge's `c:is_overworld`, which includes it, Mowzie's Mobs' structures (`has_mowzie_structure`) can too, within Mowzie's own config.
- **Structures out:** six of Twilight's tags in `minecraft/kubejs/data/twilightforest/tags/worldgen/biome/` are rewritten with `"replace": true` and the two biomes taken out: `spooky_forest` from `valid_naga_courtyard_biomes`, `valid_hedge_maze_biomes`, `valid_lich_tower_biomes` and `valid_hollow_hill_biomes`; `enchanted_forest` from `valid_hollow_tree_biomes` and `valid_quest_grove_biomes`, which is left empty, so the quest grove generates nowhere. Without this, those landmarks could generate in the overworld, since a structure set stays wherever one of its biomes can generate. `in_twilight_forest` still lists both and `has_closer_water_fog` lists `spooky_forest`; neither places anything, though the second gives the spooky forest's water a closer underwater fog in the overworld too.
- **Feature order:** the vanilla patches sit where Twilight's own files put them among Twilight's features, so Twilight's dimension gains no new order conflicts, except one: `minecraft:patch_dead_bush` comes before sugar cane and pumpkin in the spooky forest, as in every overworld biome that has both, which conflicts with Twilight's `swamp` inside the closing dimension. Feature Recycler 2.0.0 settles any conflict anyway, with a warning in the log.
- **Placement:** `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/twilight/`, two `replace_partially` injectors (format read from the Lithostitched 1.8.1 jar: `parameters` maps a climate name to `min_inclusive` and `max_inclusive`). `spooky_forest` takes `minecraft:dark_forest` where weirdness is 0 or above, about half by vanilla's own variant split; `enchanted_forest` takes `minecraft:forest` where weirdness is 0.5 or above, a guess at a quarter or less. Regions Unexplored's `willow_forest` placement also takes part of `minecraft:forest` (temperature at most -0.1); where both match, Twilight's `enchanted_forest` (priority 900 since 2026-11-21) wins over RU's `willow_forest` (the default 1000), since Lithostitched keeps the first `replace_partially` match, lowest priority first; before 2026-11-21 hash order decided (Lithostitched 1.8.1 jar's first-match rule; not looked at in game). `tools/apply-biome-picks.js` now ignores subfolders when it looks for stale files.
- **Fog: inert while BCLib draws the fog, and left so (the author's call).** BCLib 21.0.28's `FogRendererMixin` injects at the head of vanilla's `setupFog` and cancels it whenever `CustomFogRenderer.applyFogDensity` applies its own fog, which it does unless the config switch is off, the camera is in a fluid, or every sample around the camera is a biome with wover biome data; only BetterEnd's and BetterNether's 52 biomes have that data. With `"custom_fog_rendering": true` in `minecraft/config/bclib/client.json`, it draws all land fog in the overworld and in Twilight's dimension, and NeoForge's `ViewportEvent$RenderFog`, posted at the end of `setupFog`, never fires there.[^bclib] So `minecraft/kubejs/client_scripts/faetouched_biome_fog.js` never runs (the author's client log shows it loaded, then nothing), and neither do Twilight's own `FogHandler` in its dimension or `biome_shots.js`'s overworld override. The script is kept, with this noted in it, and would work if that switch were ever turned off: it moves terrain and sky fog's far plane to half the game's distance (so Blindness and Darkness still close in) and terrain fog's near plane to three quarters of that, easing by 0.003 per call, Twilight's far-plane rate.
- **Also changes inside Twilight's dimension**, as accepted for this route; those two biomes there lose Twilight's ruins and mobs too.

Checked in game (2026-11-18): the biomes load (the injection count is now slice 2's 97), `/locate biome` (the game log shows `spooky_forest`'s), the dark sky changing at the edge, and the fog (none shows under BCLib; dropped, above). Still to check: `/locate structure` finding no lich tower, hedge maze, naga courtyard, hollow hill, hollow tree, fallen trunk or quest grove in the overworld (none is in the logs), the patterned foliage and grass, the port's trees growing, and the ores.

## Build, slice 2 (2026-11-18): the other ten, loaded in game

The author asked for all the remaining biomes (2026-11-18). `dark_forest`, `firefly_forest`, `forest`, `fire_swamp`, `clearing`, `dense_forest`, `stream`, `mushroom_forest`, `dense_mushroom_forest` and `swamp` are made by one generator script under slice 1's rules: Twilight's effects and climate; carvers and underground steps from a vanilla base (`dark_forest` for the dark and mushroom forests, `forest` for the forests, `plains` for the clearing, `swamp` for both swamps, `river` for the stream, read from `minecraft-1.21.1-client.jar`); Twilight's own underground decoration (roots, torchberries, oreberries); vanilla's glow lichen, then Twilight's surface list in Twilight's order; Twilight's top step; empty spawners.

- **Left out:** every `tree/` and `mushroom/` feature (Dynamic Trees places the port's trees and dynamic mushrooms), the ruins (`druid_hut`, `well_placer`, `foundation`, `grove_ruins`, `stone_circle`, `monolith`), `lamppost_placer`, and Twilight's lakes (`water_lake`, `lava_lake`), legacy ores, `wood_roots` and `small_*` stones, since the underground is vanilla's.
- **Kept, all the flora:** the berry bushes (raspberry, blueberry, blackberry and the swamp kinds), `dark_grass`, `dark_dead_bushes`, `dark_pumpkins`, the dark forest's mushglooms and mushrooms, `mushgloom_cluster`, `mycelium_blob` (ground the dynamic mushrooms may need), mayapples, flowers, ferns, the swamp's huge lily pads and water lilies, vines, `mangrove_fallen_log` and the fallen and hollow logs, and the stream's seagrass. Also kept, as natural though not flora: `outside_stalagmite` and the fire swamp's `fire_jet` and `smoker`.
- **Placement** (`replace_partially`, by weirdness unless noted; first values, to be tuned):

| Twilight biome | Takes part of | Range |
|---|---|---|
| `dark_forest` | `minecraft:dark_forest` | weirdness -0.25 to 0 (`spooky_forest` has 0 and above) |
| `mushroom_forest` | `minecraft:dark_forest` | -0.5 to -0.25 |
| `dense_mushroom_forest` | `minecraft:dark_forest` | -0.7 to -0.5; below that stays vanilla |
| `forest` | `minecraft:forest` | 0.15 to 0.5 (`enchanted_forest` has 0.5 and above) |
| `firefly_forest` | `minecraft:forest` | -0.2 to 0.15; the rest stays `willow_forest` |
| `dense_forest` | `minecraft:birch_forest` | -0.4 to 0 (vanilla's and Terralith's birch forest lies below 0; a first try at 0 and above matched none of Terralith's entries) |
| `clearing` | `minecraft:plains` | 0.4 and above |
| `swamp` | `minecraft:swamp` | 0 and above |
| `fire_swamp` | `minecraft:mangrove_swamp` | 0.4 and above |
| `stream` | `minecraft:river` | temperature 0.2 to 0.55 (vanilla's warm band) and humidity 0.1 and above |

  Upper bounds stop 0.0001 short of the next range (-0.0001, -0.2501, -0.5001, 0.1499, 0.4999), since Lithostitched compares in steps of 0.0001, so the ranges meet with no gap. Regions Unexplored's own `replace_partially` placements on these vanilla targets overlap some of these ranges; where both match, the pack's Twilight injectors (priority 900 since 2026-11-21) win over Regions Unexplored's code-registered placements (the default 1000) (Lithostitched 1.8.1 jar's first-match rule; not looked at in game).
- **The dark forest's canopy roof comes too.** Twilight's coremod runs its chunk blanketing after surface building in every dimension, and `dark_forest_canopy` names `twilightforest:dark_forest`: a roof of hardened dark leaves about 14 blocks above the overworld's surface, following its terrain (read by a reviewer: `ChunkStatusTaskTransformer` in the nested tf-asm jar, `CanopyBlanketProcessor` and `data/twilightforest/twilight/chunk_blanket_processors/dark_forest_canopy.json` in the main jar). This answers the open question on the roof's height; the proposal accepted that the roof may come. It can be switched off by overriding that file's `biome_mask`.
- **Structures out, now for all 12:** eleven `valid_*_biomes` tags are rewritten without any chosen biome. Five end up empty, so the hydra lair, knight stronghold, labyrinth, mushroom tower and quest grove generate nowhere, inside the closing dimension as well; the other six keep only `oak_savannah`. `swamp_hollow_tree`, which names `twilightforest:swamp` directly, is the same file with `"biomes": []`.
- **Locks off:** `minecraft/kubejs/data/twilightforest/twilight/restrictions/swamp.json`, `dark_forest.json` and `fire_swamp.json` each hold `{ "neoforge:conditions": [{ "type": "neoforge:false" }] }`, the route under "Locks", untried.
- **Tag:** `is_overworld` now lists all 12.
- **Feature order:** each biome keeps Twilight's order, so the vanilla patches may conflict with overworld biomes (the swamp's `patch_dead_bush` after sugar cane, opposite to the spooky forest's); Feature Recycler settles these, with warnings in the log. Not traced this time.

Checked in game (2026-11-18): slice 2 loads, with 97 overworld injections logged and all 12 biomes in `/biomeshare`. Still to check: `/locate biome` for each, a locked biome (`swamp`) with no debuff or toast after a minute in survival, the dark forest's leaf roof, no Twilight landmark from `/locate structure`, the port's trees and dynamic mushrooms, and the fire swamp's jets.

# What to decide

How to bring Twilight Forest's biomes into the overworld (B-027). The author's direction, 2026-11-05: **remake each biome, taking only its trees and biome effects.** Terrain follows whatever the overworld offers. The dark forest roof may break, and ground cover and cave features may go.

**The answer: all of that works, and foliage is the part that decides the route.** Remake the biomes under Twilight's own IDs, by replacing their files. Foliage, grass colour, dynamic trees and dynamic mushrooms then carry over with no code. Thick fog is the one effect that can't carry over on any route, so one small client script rebuilds it (inert while BCLib's custom fog is on, which the author keeps: see "Build, slice 1"). This section was written before the build (2026-11-05); what has run in game is under the two Build sections.

# Why now

[Decision 0012](/decisions/0012-disabling-biomes.md) took the overworld from 221 biomes to 114 in round 1 (2026-11-04), and `willow_forest` alone then held 16.8% of the land;[^biomes] round 2 cut `willow_forest` to 10.4%, and [biome distribution](/proposals/biome-distribution.md) has since evened the shares. The [fae pool](/systems/worldgen.md) lacks open land and a warm band. Twilight's biomes are the pack's most fae-looking forests, and B-022 is about to close the dimension, so without this they would never be seen.

# How each effect works

| Effect | How it's decided | Biomes | On a Twilight ID | On a new `faetouched:` ID |
|---|---|---|---|---|
| Sky, fog and water colour, particles, music | Plain values in the biome file | All | Works | Works |
| Grass colour | `grass_color_modifier`, a named value in the biome file: patterned by position, or flat for `swamp` and `dark_forest` | `enchanted_forest`, `spooky_forest`, `dark_forest_center`, `swamp`, `dark_forest` | Works | Works |
| Flat foliage | `FoliageColorHandler`, keyed on the biome's ID | `swamp`, `dark_forest` | Works | Close: the biome file's `foliage_color` stands in |
| Patterned foliage | The same handler | `spooky_forest`, `enchanted_forest`, `dark_forest_center` | Works | **Lost** |
| Thick fog | `FogHandler`, only inside Twilight's dimension | `spooky_forest` | **Lost, needs the script** | **Lost, needs the script** |

**Foliage.** Twilight's coremod patches vanilla's foliage colour resolver to call `FoliageColorHandler.get`, with no dimension check.[^tf] That looks the biome's ID up in a private map, so a new ID falls to the default. No data file reaches that map. `spooky_forest` blends two colours by noise, and `enchanted_forest` makes rings around the nearest point of Twilight's landmark grid, which is pure arithmetic on position and needs no structure there.

**Dynamic leaves take this tint, on some trees.** A Dynamic Trees leaf with no `color` set asks the original leaf block's colour handler, and the port sets none.[^dt][^port] Twilight oak and dark leaves take the biome's foliage colour unchanged. Canopy and mangrove leaves average it with a fixed colour, so patterns show at half strength. Rainbow oak leaves have their own colours in any biome, and birch leaves stay fixed.[^tf]

**So the pattern shows on fewer trees than the biome's name suggests.** With the port's mixes, most `spooky_forest` trees are `spooky_canopy`, which is bare: it has no leaves at all, and only Twilight oak carries them, at 20 to 30% of trees. In `enchanted_forest`, only plain oak shows the full rings, at 2 of 7 trees. A remade biome can change this, because its tree mix can be set in `minecraft/trees/dynamictrees/world_gen/default.json`. More Twilight oak would show more of the pattern, at the cost of the spooky forest's bare look.

**Thick fog.** `FogHandler` stops unless the level's effects are `TwilightForestRenderInfo`, the dimension's renderer, so even the real biome wouldn't get it in the overworld.[^tf] Inside the dimension, the spooky forest ends the fog at half the view distance, starts terrain fog at three quarters of that and sky fog at zero, and eases in and out slowly (a factor of 0.003 per frame). The pack already has the tool: `biome_shots.js` sets fog distance through `NativeEvents` and `ViewportEvent$RenderFog`.[^fogscript] A small script can do the same for any chosen biome, not only the spooky forest. (Since found: BCLib's custom fog cancels vanilla's fog setup, so `RenderFog` never fires and the script is inert while that fog is on, which the author keeps; see "Build, slice 1".)

# What comes with Twilight's IDs

Keeping the IDs keeps two things that have to be switched off. Both are plain data.

**Structures.** Vanilla keeps a structure set if any of its structures lists a biome the world can generate, with no dimension check,[^vanilla] and Twilight's placements have none either.[^tf] Of 21 structures, 20 name their biomes through the 17 `twilightforest:valid_*_biomes` tags, and `swamp_hollow_tree` names `twilightforest:swamp` directly. Taking a biome out of those tags stops every structure in it. Tag files merge across packs, so each rewrite needs `"replace": true`, or the biome stays in. `spooky_forest` and `enchanted_forest` sit in six of the tags between them.

**Locks.** Nine biomes carry a restriction, enforced by biome with no dimension check while the gamerule `tfEnforcedProgression` is on, its default.[^tf] A restriction can't simply be blanked: its `advancements` list must have at least one entry, so an empty list fails to load.[^tf] The clean route is to drop the restriction: restrictions are a NeoForge datapack registry, so a file at `data/twilightforest/twilight/restrictions/<biome>.json` holding `{ "neoforge:conditions": [{ "type": "neoforge:false" }] }` should remove it, and Twilight handles a missing entry.[^nf] That needs no script. If it fails, a pack server script can turn the gamerule off in each world, or each restriction can name a pack advancement that every player earns at once. None has been tried. Left alone, a lock is permanent, because nobody can earn `progress_*` advancements once the portals are off. Of the biomes below, five have a lock.

Nothing in the overworld depends on these structures: Twilight's locks only control progress inside its own dimension.[^tf]

Dark forests also bring their roof, because the leaf layer matches by biome ID.[^tf] That's fine either way, and overriding its `biome_mask` turns it off.

# The biomes

There are 22, confirmed from the jar.[^tf] **Trees** are the port's mix for that ID, which comes for free.[^port]

| `twilightforest:` | Lock | Trees | Effects worth keeping |
|---|---|---|---|
| `clearing` | none | None set | Open land; fills a fae pool gap |
| `firefly_forest` | none | Canopy, oak, birch | Firefly particles; fireflies on canopy trees |
| `forest` | none | Canopy, mega canopy, oak, birch | Firefly particles |
| `dense_forest` | none | Robust Twilight oak, canopy, mega canopy, oak, birch | Firefly particles, dark green water |
| `mushroom_forest` | none | Dynamic mushrooms, canopy, oak, birch | Firefly particles |
| `dense_mushroom_forest` | none | Mostly dynamic mushrooms | Firefly particles |
| `oak_savannah` | none | Sparse robust Twilight oak, oak | Warm band |
| `enchanted_forest` | none | Rainbow oak, canopy, oak, birch | Patterned grass and foliage, cyan base colours |
| `spooky_forest` | none | Spooky canopy (bare), Twilight oak | Patterned grass and foliage, thick fog by script |
| `swamp` | hunger | Mangrove, swamp oak | Green water and fog |
| `dark_forest` | darkness | Darkwood, `dark_forest_oak`, `dark_forest_birch` | Black sky and fog, which may be too much in daylight |
| `snowy_forest` | frost | Giga spruce, mega spruce | White fog; `freeze_top_layer` gives snow cover, and only Twilight's ground blocks would need a surface rule |
| `highlands` | acid rain | Mega spruce, spruce, birch | Spruce forest, little that's Twilight's own |
| `fire_swamp` | fire | Mangrove, swamp oak | Ash particles; would need a heat or danger decision |

Left out: `dark_forest_center` (it exists to hold the dark tower), `glacier`, `thornlands` and `final_plateau` (their identity is ground and terrain), `lake` and `stream` (the overworld has its own water), and `underground` and `highlands_underground` (cave fill).

# Options

**1. Remake under Twilight's IDs (recommended).** Add `minecraft/kubejs/data/twilightforest/worldgen/biome/<id>.json` for each biome, replacing Twilight's file.[^kjs] Place them with `lithostitched:replace_partially` injectors, the method RU uses on this exact stack.[^litho] Rewrite the `valid_*` tags without the chosen biomes, and deal with any locks as above.

- For: every effect in the table above except thick fog, and the port's trees, cancellers and mushrooms, with no extra entries. Everything except the fog script is data, so it can be read in git.
- Against: the same IDs exist in Twilight's dimension, so **those biomes change there too and lose their structures**. That's fine once B-022 closes it, but a player going through a portal before then would see the change. A missed tag would put a Twilight structure in the overworld, so a script should write the tags and the test plan checks for it.
- Cost: per biome, one biome file and one injector. Once, up to 17 tag files, one extra change for `swamp_hollow_tree` if `swamp` is used, one fog script, and one small file per locked biome. A generator script keeps these in step. A session plus a test world.

**2. Remake under `faetouched:` IDs.** The same biome files under new names, with no tags or locks to touch, and Twilight's dimension left alone.

- For: nothing to switch off, and the cleanest separation from Twilight.
- Against: **`spooky_forest` and `enchanted_forest` lose their patterned foliage**, and no data file can restore it. Their grass stays patterned, and with the port's mixes few of their trees show the foliage pattern anyway, so this loss is smaller than it sounds, unless the tree mix is changed to show it. Each biome also needs Dynamic Trees entries in `minecraft/trees/dynamictrees/world_gen/default.json`, naming the port's species, as [tree hosts](/proposals/tree-hosts.md) describes.
- Cost: as option 1, without tags and locks, with those tree entries and new biome names.

**3. A small Java mod** adding new IDs to the foliage map. Rejected: it can't be done in KubeJS, and it would add a mod to maintain to avoid a few tag files.

# Recommendation

**Option 1, proved first on the two hardest biomes:** `spooky_forest` and `enchanted_forest`. They carry every effect in question, and neither has a lock. If those two look right, the others are less work. If the patterned foliage turns out not to matter once seen, option 2 becomes a fair choice for the rest, since it has nothing to switch off. Which others follow is the author's pick from the table.

What a remade biome file holds:

- **Keep:** the `effects` block as Twilight wrote it, or with its colours changed.
- **Trees:** no tree features, since Dynamic Trees places them. Mushrooms likewise.
- **Flora:** only the surface plants the author wants. Twilight's plants need checking one by one against B-022's hiding (below).
- **Underground:** vanilla's ores, carvers and geodes, with `#minecraft:is_overworld` added so the pack's ores arrive. Six of its ten biome modifiers select that tag, and Twilight's biomes lack it.[^export] The tag also brings other mods' modifiers: 11 name it, 2 for Longwings' butterflies and moths, 7 for features and 2 for carvers. That's probably welcome, but the biome won't hold only what its file lists.
- **Mobs:** empty `spawners`, so B-022's In Control rules decide, apart from what the tag above adds.
- **Also keeps:** Twilight's `without_patrol_spawns`, `without_wandering_trader_spawns` and `without_zombie_sieges` tags, which follow the ID into the overworld.
- **Order:** vanilla's feature order, which avoids most of the conflicts Feature Recycler would otherwise have to fix; slice 1 found that the vanilla patches must also keep Twilight's positions among Twilight's features (see "Build, slice 1").

The fog script, in `minecraft/kubejs/client_scripts/`, listens for `RenderFog` as `biome_shots.js` does, checks the biome at the camera, and eases the fog distance toward a value set per biome, using Twilight's numbers above as the start. With fog as a list of biomes and distances, any biome can have it. The cost is a biome lookup on each frame's fog event, which should be small but is unmeasured. (Built as `minecraft/kubejs/client_scripts/faetouched_biome_fog.js`, and inert: BCLib's custom fog cancels the event, and the author keeps that fog; see "Build, slice 1".)

Placement targets the vanilla biome, not the biome that replaced it: `replace_partially` runs before `replace_fully`, so targeting `willow_forest` would miss every `minecraft:forest` slot that 0012 turns into it. Targeting `minecraft:forest` and `minecraft:plains` takes a share from the two biggest biomes, which also helps B-031. The keys (`targets`, `replacement`, `dimension`, `priority`, `parameters`) are read from the class, and no pack file uses this type directly yet, so the first test proves the JSON. Terralith, added since this began, may need adding to the targets.

# How it fits B-022

- **Closing the dimension:** this route changes the dimension's biomes, so closing it (portal creation off, a never-granted unlock) should land before players could visit.[^mobs] Nothing here needs the dimension itself.
- **Hiding items, step 3 of B-022:** the conflict that remains. Hidden blocks that can be mined break pillar 5, and these trees drop canopy, darkwood and other Twilight wood. Every block a chosen biome can give has to stay visible. Keeping flora short keeps this list short.
- **Spawn rules, step 1:** these biomes become natural homes for the mobs, under the same IDs B-022's rules can name.

# Test plan

In a throwaway world, after the build, starting with `spooky_forest` and `enchanted_forest`.

1. **Load:** the log shows the injections with no codec error. Look for `Moved placed feature` from Feature Recycler.
2. **No structures:** `/locate structure twilightforest:hedge_maze` and `twilightforest:quest_grove` find nothing. If they find something, stop.
3. **Placement:** `/biomeshare` for the shares, then `/locate biome` and go there.
4. **Foliage:** dynamic Twilight oak leaves show the spooky pattern, and plain oak the enchanted rings, with canopy fainter. Sodium and Better Biome Reblend sit on this path, so check the patterns survive blending. Judge here whether there's enough foliage to see, or the tree mix should change.
5. **Grass and colours:** the same for grass, then judge sky, fog colour and music at noon and at night.
6. **Fog:** thick in the spooky forest and easing away at its edge, with shaders off and on, since Iris may ignore it.
7. **Trees:** dynamic trees, fireflies on canopy trees, no leftover static trees.
8. **Ores:** dig down, and check ores and caves.
9. **A locked biome** (`swamp`, if chosen): stand in it for a minute in survival. No debuff and no toast.
10. **The dimension,** while it's still open: visit it once. Replacing these files puts vanilla's feature order beside Twilight's in its biome source. For slice 1 the one known conflict is the spooky forest's `patch_dead_bush` before `patch_sugar_cane`, which Twilight's `swamp` reverses (traced from the files by a reviewer, 2026-11-18; Feature Recycler settles it): look for its warning in the log.

To undo: delete the files, then make a new world. What happens to a world that already used these biomes wasn't checked, so test only in throwaway worlds.

# How it serves the pillars

1. **Two tracks:** new wood and plant blocks for builders; none are technical.
2. **Factorio scale:** no effect on factories. A small cost to biome lookups and fog, unmeasured.
3. **One backbone:** untouched.
4. **A living economy:** Twilight's plants could become goods for [Stock Demand](/systems/stock-demand.md) later (inference).
5. **Every recipe is discoverable:** at risk only through B-022's hiding, covered above.

The pitch gains most: the realm of the fae looks like one, with the most magical forests in the pack.

# Questions for the author

All seven were answered in the Verdict section above (the author, 2026-11-18); the notes after each say where.

1. Keep Twilight's IDs (option 1), accepting that those biomes change inside its dimension? **Answered: yes** (verdict point 1), since the patterned foliage is looked up by biome ID.
2. Which biomes beyond the first two? **Answered:** 12 (verdict point 2).
3. Keep the spooky forest's bare trees, or shift its mix toward Twilight oak so the patterned foliage shows? **Deferred by the author:** the port's mixes stay for now (verdict point 3); a shift toward Twilight oak waits on the author's look in game.
4. Should thick fog stay in the spooky forest alone, or go to others too, such as swamps and dark forests? **Answered: the spooky forest only** (verdict point 4), and inert there under BCLib's fog by the author's call (2026-11-18); the client script stays, inert.
5. The sky: keep Twilight's dark indigo in daylight, or an ordinary overworld sky? Its dark forest is pure black. **Answered: the dark sky is kept** (verdict point 5); how it looks at noon and under shaders is still an in-game check.
6. Keep Twilight's music in these biomes? **Answered:** left as Twilight's effects give it (verdict point 6).
7. Which flora stays? The small ruins (`druid_hut`, `well_placer`, `foundation`, `grove_ruins`, `graveyard`, `stone_circle`, `monolith`) go unless you ask for them, as they aren't trees or effects. **Answered: all flora kept**, the ruins left out (verdict point 7).

# Open questions

Seen in game (2026-11-18): the port working, KubeJS data files replacing Twilight's biomes (both slices load and place), and the dark sky changing at the edge; the rest of the Build checklists is still open. Read but untested: the order Dynamic Trees reads populator files in (from bytecode, as [tree hosts](/proposals/tree-hosts.md) says under "Not confirmed"), a `neoforge:conditions` file dropping a restriction, the sky staying dark at noon, and blending leaving the patterns intact. `replace_partially` on a vanilla target winning against RU's is read from the Lithostitched 1.8.1 jar (priority 900 against 1000, first match kept), not looked at in game. Traced in slice 2: the dark forest roof sits about 14 blocks above the surface heightmap (see "Build, slice 2"). Not traced: whether the port's `TwilightForestGroundFinder` affects the overworld, and which blocks count as `fungus_like` soil for the dynamic mushrooms. If grass doesn't, they would need a surface change or Twilight's `mycelium_blob` feature kept.

[^tf]: `twilightforest-1.21.1-4.8.3345-universal.jar`: `worldgen/biome`, `worldgen/structure`, `tags/worldgen/biome`, `twilight/restrictions`, `twilight/chunk_blanket_processors`; classes `FogHandler`, `FoliageColorHandler`, `FoliageColorHandler$1`, `LegacyLandmarkPlacements`, `BlockHooks`, `BiomeColorAlgorithms`, `TFEnumExtensions`, `ColorHandler`, `LandmarkGridPlacement`, `AvoidLandmarkGridPlacement`, `ProgressionEvents`, `Enforcement`, `Restriction`, `PlayerHelper`, `TFGameRules`, `ChunkBlanketProcessors`; the nested `tf-asm` jar's `FoliageColorResolverTransformer` and `ChunkStatusTaskTransformer`.
[^litho]: `lithostitched-1.8.1-neoforge-21.1.jar`: `ReplacePartially`, `ParameterMap`, `InjectorBiomeSource`.
[^dt]: `LeavesProperties.processColor` in the Dynamic Trees jar: with no colour set, it calls the block colours of `getPrimitiveLeaves`.
[^port]: `trees/dttwilightforest/world_gen/default.json`, `species/` and `leaves_properties/` in the port's jar; `spooky_canopy` names Dynamic Trees' `bare` leaves.
[^nf]: `RegistryDataLoader` in NeoForge 21.1.265 wraps each entry in a conditional codec, and `Restriction.getRestrictionForBiome` returns empty for a missing entry.
[^kjs]: `ServerScriptManager.createPackResources` and `KubeFileResourcePack.findAfterModsIndex` in the KubeJS jar: its file pack sits above the mods.
[^vanilla]: `net.minecraft.world.level.chunk.ChunkGeneratorStructureState`: `createForNormal` filters sets with `hasBiomesForStructureSet`, which tests each structure's biomes against `BiomeSource.possibleBiomes()`.
[^fogscript]: `minecraft/kubejs/client_scripts/biome_shots.js`, the `NativeEvents.onEvent` block: it cancels the event, which makes NeoForge use the distances set.
[^export]: Tags in the export; `minecraft/kubejs/data/faetouched/neoforge/biome_modifier/`, where six of ten modifiers use `#minecraft:is_overworld`.
[^biomes]: [Decision 0012](/decisions/0012-disabling-biomes.md), "Results (2026-11-04)".
[^mobs]: [Decision 0011](/decisions/0011-fae-and-fantasy-mobs.md), "Consequences".
[^client]: `net.minecraft.client.multiplayer.ClientLevel.getSkyColor` calls `CubicSampler.gaussianSampleVec3` with a fetcher over `Biome.getSkyColor`; `FogRenderer` calls the same sampler for the fog colour; `CubicSampler`'s kernel loops run over 6 cells.
[^bclib]: `FogRendererMixin.bclib_fogDensity`, `@Inject(method="setupFog", at=@At("HEAD"), cancellable=true)`, cancels when `CustomFogRenderer.applyFogDensity` returns true; `shouldIgnoreArea` samples 3x3 points 8 blocks apart and `shouldIgnore` is `BiomeManager.biomeDataForHolder(biome) != null` (WorldWeaver 21.0.30). The pack's only `wover` biome data is BetterEnd's and BetterNether's. NeoForge 21.1.265's `FogRenderer.setupFog` posts `ViewportEvent$RenderFog` from `ClientHooks.onFogRender`, its last call.
[^sodium]: Iris disables this group in this pack (see the text, and Iris's `META-INF/neoforge.mods.toml`). Sodium's `ClientLevelMixin` and `FogRendererMixin` (`mixin/features/render/world/sky`) `@Redirect` the `gaussianSampleVec3` calls in `getSkyColor` and `setupColor` to `FastCubicSampler.sampleColor`: DIAMETER 6, a 216-entry array; `sodium-mixins.properties` is at its defaults.
[^hosts]: [Tree hosts](/proposals/tree-hosts.md), "How trees reach the world": the populator format, `replace` as the default method, and why the file goes in `minecraft/trees/dynamictrees/`.
