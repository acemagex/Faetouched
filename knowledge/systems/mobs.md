---
type: Pack System
title: Mobs
description: The catalogue of every mob in the pack (432 non-misc entity types from 20 mods in the 2026-11-22 export): counts by mod and category, where they spawn by dimension, the mods that bring them, overlaps, and how the visualizer's Mobs tab gets each mob's stats, 3D model and built-in animations (a one-off dump mod for Java-coded models, GeckoLib's own files for the rest) (B-042).
tags: [mobs, catalogue, visualizer, spawns]
status: draft
mods: { alexsmobs: "1.22.10", alexscaves: "2.0.4", twilightforest: "4.8.3345", creeperoverhaul: "4.0.6", crittersandcompanions: "2.7.1", betterend: "21.0.44", betternether: "21.0.35", easy_npc: "7.22.2", easy_model_entities: "2.7.0", longwings: "0.9.5", biomeswevegone: "2.6.4", supplementaries: "1.21.1-4.1.7", yungscavebiomes: "1.21.1-NeoForge-3.1.1", gravestone: "1.21.1-1.0.40", regions_unexplored: "0.6.3", geckolib: "4.9.6", citadel: "2.7.1" }
files: [../../tools/mob-dump/README.md, ../../tools/mob-dump/src/faetouched/mobdump/MobDump.java, ../../prototypes/mobs/spec-mob-dump.md, ../../visualizer/scripts/lib/mobs.ts, ../../visualizer/src/tabs/mobs.tsx, ../../visualizer/src/components/mob-viewer.tsx, ../../visualizer/src/lib/geo.ts]
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:12Z }
sources:
  - id: export
    resource: ../../minecraft/local/visualizer/entities.json
    title: The visualizer export of 2026-11-22T19:18Z (zz_dump_visualizer.js): 694 entity types with category and loot table; biomes/ for the spawn lists after biome modifiers
  - id: jars
    resource: ../../minecraft/mods/
    title: The mob mods' jars, counted with tools/jar.js (2026-11-22): GeckoLib geo and animation files in Creeper Overhaul (27/18), Enderman Overhaul (29/15), Critters and Companions (33/28), Mowzie's Mobs (24/14), BWG (3/3) and YUNG's Cave Biomes (1/1); none in the other mob mods
  - id: dump
    resource: ../../minecraft/local/visualizer/mobs/index.json
    title: The mob dump's index of 2026-11-23T00:05Z (complete), 694 entity types, 478 of them Mob subclasses; read with node and checked in the Mobs tab (2026-11-22)
---

# Mobs

Every mob in the pack, for designing spawns, drops and encounters. The per-mob data (stats, hitbox, spawn biomes with weights, drops, model) is generated, not written here: it lives in the visualizer's `mobs.json` and is browsed in the **Mobs tab**, one mob at a time, as a 3D model you can drag[^export]. This concept is the overview.

## The pack's mobs (export of 2026-11-22)

432 entity types outside the `misc` category; until the dump has run, "mob" means that. The dump decides it in game instead (any `Mob` subclass), which adds the few living mobs filed as `misc` (iron golem, villager, snow golem) and drops anything that isn't a `Mob`.

| Mod | Mobs | Spawn naturally | Only from structures, spawners, summons or eggs | Dimensions with natural spawns |
|---|---|---|---|---|
| Alex's Mobs | 93 | 79 | 14 | Overworld 67, Nether 8, End 6, Twilight 6 |
| Minecraft | 79 | 52 | 27 | Overworld 44, Nether 9, Twilight 9, End 2 |
| The Twilight Forest | 59 | 11 | 48 | Twilight 11 |
| Alex's Caves | 44 | 36 | 8 | Overworld 36 (cave biomes) |
| Easy NPC | 43 | 0 | 43 | - (NPC presets, placed by hand) |
| Enderman Overhaul | 23 | 17 | 6 | Overworld 11, Nether 4, End 2 |
| Mowzie's Mobs | 17 | 6 | 11 | Overworld 6, Nether 1, End 1, Twilight 1 |
| Creeper Overhaul | 16 | 16 | 0 | Overworld 16 |
| Critters and Companions | 16 | 16 | 0 | Overworld 16 |
| Rotten Creatures | 13 | 7 | 6 | Overworld 6, Nether 1 |
| Better End | 6 | 6 | 0 | End 6 |
| Better Nether | 6 | 6 | 0 | Nether 6 |
| Variants & Ventures | 4 | 1 | 3 | Overworld 1 |
| Easy Model Entities | 3 | 0 | 3 | - |
| Longwings | 2 | 2 | 0 | Overworld 2, Twilight 2 |
| BWG | 2 | 2 | 0 | Overworld 2 |
| Supplementaries | 2 | 0 | 2 | - |
| YUNG's Cave Biomes | 2 | 2 | 0 | Overworld 2 |
| Gravestone | 1 | 0 | 1 | - |
| Regions Unexplored | 1 | 1 | 0 | Overworld 1 |

"Spawn naturally" counts mobs in at least one biome's spawn list in a generated, not disabled biome ([0012](/decisions/0012-disabling-biomes.md)); In Control's runtime rules are not in those lists, so a mob In Control blocks still counts here. By category: 247 monsters, 108 creatures, 26 ambient, 22 water ambient, 13 water creatures, 13 in Alex's Caves' own cave and deep-sea categories, 2 underground water creatures and the axolotl's own category.

What stands out:

- **Most Twilight mobs spawn nowhere natural** (48 of 59): they come from the dimension's structures and spawners, and the twelve Twilight biomes in the overworld ([B-035](/archive/proposals/twilight-biomes-overworld.md)) carry only part of the roster. Which Twilight mobs stay is B-022's call ([0011](/decisions/0011-fae-and-fantasy-mobs.md)).
- **Alex's Mobs is the biggest roster** (93) and mostly overworld creatures; it and vanilla fill the same niches in many biomes (birds, fish, big cats, bears), the overlap B-022 should trim.
- **Creepers and endermen come in variants**: Creeper Overhaul's 16 biome creepers and Enderman Overhaul's 23 endermen sit beside vanilla's own, which still spawn too.
- **Easy NPC's 43 types** are the pack's NPC presets ([Custom NPCs](/playbooks/custom-npcs.md)), not wild mobs: filter them out by mod in the tab.

## Guardians

How the pack's own bosses and minibosses, such as [the Leshy](/systems/leshy.md), come into the world. The author's design (2026-12-17; nothing built, B-227):

> Another thing that is planned for mobs like the Leshy (boss/miniboss mobs): They do not spawn in packs or randomly like all the standard mobs. We first attempt to place them in a location that matches conditions (biome type for example), then we decide if that place is a valid spot. Is the mob going to be able to actual move around the terrain in the area well enough? After that, we spawn the mob. Here's the thing: These mobs are guardians of an area, a spherical radius around their spawn location. The player must defeat the mob in order to build or destroy blocks in the area. This prevents players from being able to cheese the mobs. When the chunks are unloaded, the mob unloads with it, but it's location is still stored in data, and it comes back whenever chunks are reloaded, with full health.

His answers, the same day:

- **Once defeated, the area is free for everyone, for good** (171 A).
- **What nobody can do in the area:** place or break blocks, use buckets, set off explosions, work machines on it. Doors and chests still open.
- **How deep it goes** (172): "For mobs on the surface, the defendable area should not expand far underground. I reckon 10-20 blocks under the surface is a fine cap. For mobs that are underground, they do not defend say, the top 5 layers of surface blocks." Taken as 15 blocks to begin with, a setting.
- **Hits from outside the area do nothing,** and a message says why (173 A).
- **The guardian itself may fell trees in its own area** (180, 2026-12-17): "A guardian may feel trees in its own area, causing standard breaking behavior. They don't grow back. Nothing natively replants them. That is fine."
- **"When it comes back, it comes back where it was standing. It will never leave it's area, and it de-aggros and regens quickly if nobody is in it's area."** So its last place is kept, not only its home; if that place no longer holds it, it stands at home.
- Defaults he was told and did not change: a radius of about 48 blocks for the Leshy, wider than the 30 it senses; a message on going in and out; never placed where players have built or spent much time.

It comes near two other plans: a [ward](/systems/index.md) (B-064) keeps chosen mobs from spawning in a column, and claim raids (an idea of 2026-11-27) win an area from the wild. How the three stand to each other is open.

## How the tab gets models and animations

Mob models live in two forms[^jars]:

- **GeckoLib files** (Creeper Overhaul, Enderman Overhaul, Critters and Companions, most of Mowzie's, BWG, YUNG's): the model and its authored animations (idle, walk, attack, ...) ship as `.geo.json` and `.animation.json` in the jar. The tab reads them directly and plays every clip in the file, Molang expressions included (a small evaluator; what it can't read counts as 0 and is listed under the view).
- **Java code** (vanilla, Twilight Forest, Alex's Mobs and Alex's Caves on Citadel, Longwings, Rotten Creatures, Better End and Nether, V&V, Regions Unexplored): the model exists only while the game runs. The **mob dump** ([tools/mob-dump](../../tools/mob-dump/README.md)), a one-off client mod run with `/mobdump`, calls each mob's own renderer into a recording buffer, 40 frames idle and 40 walking, and writes the meshes, textures used, stats and hitbox. Animations the server triggers (attacks, sitting) aren't captured.

The dump never stays in the pack; run it again after adding or removing a mob mod, then rebuild the visualizer's data.

**The first dump** (2026-11-22)[^dump]: 478 entity types are `Mob` subclasses, and 472 of them captured a model. The player can't be created as a client entity. Five mobs drew nothing in their spawn state: Twilight's knight phantom, plateau boss, rising zombie and snow guardian, and Alex's Caves' underzealot. The plateau boss is a placeholder; the others are probably hidden or buried until they act (not checked). Create's package also drew nothing. 51 mobs have still clips only, since their walk moves no limbs (fliers, swimmers, slimes, the ender dragon). Four have clips cut short where the vertex count changed mid-capture (Mowzie's naga and sculptor, the nucleeper, the immortal). Two textures come from game code, not files, so their mobs show untextured: the player skin on Twilight's armored giant and giant miner, and one Easy NPC texture. The tab lists only non-misc mobs, so the armor stand and hat stand were captured but aren't shown. The data build with the dump took 8 seconds.

From the author's look (2026-11-22): the hoglin, both piglins and Easy NPC's two piglins swung side to side every frame. Outside the Nether these mobs shake as they start turning into zombies, and the renderer draws the shake (`isConverting`). The dump now captures them with AI off, since `isConverting` reads `isNoAi` in both classes (checked with `javap`). Re-captured the same evening, none of the 694 types shakes now. The piglins' and the allay's arms and ears drew over their bodies: they use `entity_translucent`, which the viewer had drawn without depth. The game draws it with depth, keeping only the glowing layers off it, and the viewer now does the same. The hoglin's thin strip along its back was not its mane, as first written here, but the stray hairline below (2026-11-23).

From the author's look (2026-11-23): the Roly-Poly drew as scattered flat slabs. Its texture is animated: 64×256 pixels, four 64×64 frames stacked, marked by a `.png.mcmeta` beside it. The game shows one frame at a time, so the model's UVs cover one frame, and the viewer had spread them over the whole strip. The data build now reads a texture's `.mcmeta` from wherever the texture was found, and the viewer shows only the first frame. Three mobs have animated textures: the Roly-Poly and Enderman Overhaul's spirit and soul sand valley enderman.

Also from the author's look (2026-11-23): stray hairlines in many models, and thin gaps where faces meet. Flat parts (a cube with one size 0, or vanilla's hoglin mane at 0.002 px) still have four edge faces with almost no width, and antialiasing drew those, and flat planes seen edge-on, as faint lines. Antialiasing also sampled just outside a face's patch of texture, read the transparent pixels around it, and the cutout test turned those into gaps at the seams. The viewer now leaves out faces narrower than 0.02 of a model pixel (8,987 of 55,512 captured quads, all in fours, one flat cube's edges each) and draws without antialiasing, as the game does.

## Open questions

- Which mobs the pack keeps, where, and with which drops: B-022 ([0011](/decisions/0011-fae-and-fantasy-mobs.md)), now with the catalogue to work from.
- Whether the tab should show In Control's runtime spawn rules ([0010](/decisions/0010-pack-visualizer.md), Open questions).
- Whether the five mobs that drew nothing can be captured after a few ticks or in an active state; the tab shows each one's reason meanwhile.

[^export]: The visualizer export (`minecraft/local/visualizer/entities.json`, not in git), 2026-11-22T19:18Z, with the biome spawn lists in `biomes/`; counted by `visualizer/scripts/lib/mobs.ts`.
[^jars]: The mob mods' jars, listed with `tools/jar.js` (2026-11-22).
[^dump]: The mob dump's index (`minecraft/local/visualizer/mobs/index.json`, not in git), 2026-11-23T00:05Z, complete.
