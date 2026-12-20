---
type: Playbook
title: Structure Dev
description: Building jigsaw structures with a Structure Dev world: a spec in structures/<name>/, tools/structure-dev.js drawing connected structure-block boxes with placeholder pieces, the author building inside them, /structuredev save, the export back into the pack, and wire writing the pools and the structure. First used on the fae treehouse village (B-044, B-045).
tags: [worldgen, structures, jigsaw, tooling]
mods: { paxi: "1.21.1-NeoForge-5.1.3", kubejs: "2101.7.2-build.381", yungsapi: "1.21.1-NeoForge-5.1.9" }
status: draft
files: [../../tools/structure-dev.js, ../../tools/test-structure-dev.js, ../../structures/fae_treehouse_village/spec.json, ../../minecraft/kubejs/server_scripts/structure_dev.js, ../../minecraft/config/paxi/datapacks/faetouched_structure_dev/data/faetouched/worldgen/world_preset/structure_dev.json, ../../minecraft/kubejs/data/faetouched/worldgen/structure/fae_treehouse_village.json]
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: yung-jar
    resource: ../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: YUNG's API 5.1.9 (YungJigsawStructure codec fields and its 116-block cap with vanilla terrain adaptation; YungJigsawSinglePoolElement requiring location and processors, projection through vanilla's codec)
  - id: mc-village
    resource: ../../../../libraries/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar
    title: Minecraft 1.21.1 client jar, data/minecraft/worldgen/structure/village_plains.json and template_pool/village/plains/streets.json (start height, surface projection, beard_thin, terrain-matching streets)
  - id: mc-jar
    resource: ../../../../libraries/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar
    title: Minecraft 1.21.1 client jar (obfuscated): the structure block entity's save method (writeToDisk flag), the block's redstone trigger passing false and the Save button's packet handler passing true, the template manager's folder names, flat and void presets, structure file format (DataVersion 3955)
  - id: bnf-jar
    resource: ../../minecraft/mods/YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar
    title: YUNG's Better Nether Fortresses 3.1.5, a real jigsaw piece (keep/keep_left_side.nbt) read by the tool's test
  - id: proposal
    resource: /archive/proposals/custom-structures.md
    title: Custom structures and a Structure Dev world (the plan this builds)
---

# Structure Dev

How a jigsaw structure's pieces get built: the author builds in game, inside boxes the tool lays out; Claude keeps the spec, the connectors and the JSON. The plan and its reasons are in the [proposal](/archive/proposals/custom-structures.md).

## The files

| Path | What it is |
|---|---|
| `structures/<name>/spec.json` | The structure: connectors, pieces (size, placeholder shape, jigsaws), the plan and the variant rows. Hand-written. |
| `structures/<name>/manifest.json` | Written by the tool: for each piece, `placeholder` or `author` (exported from a world), with its size. |
| `minecraft/kubejs/data/faetouched/structure/<name>/<kind>/<variant>.nbt` | The pieces the game loads: placeholders until the author's export replaces them. |
| `minecraft/kubejs/data/faetouched/structure/<name>/levels/<level>/<kind>/<variant>.nbt` | Written by `wire`: a copy of each levelled piece per level, its jigsaw pools filled in. Never edited or built in. |
| `minecraft/kubejs/data/faetouched/worldgen/template_pool/<name>/<pool>.json`, `worldgen/structure/<name>.json` | Written by `wire`: one pool per spec pool and the structure. No structure set yet, so nothing generates on its own. |
| `minecraft/config/paxi/datapacks/faetouched_structure_dev/` | The Structure Dev world type (`worldgen/world_preset/structure_dev.json`, added to the world type list by the `minecraft:normal` tag) and the generated dev functions under `function/dev/<name>/`. |
| `minecraft/kubejs/server_scripts/structure_dev.js` | `/structuredev save <name>` and `/structuredev list <name>`. |

## In game (the author)

1. **Create World**, World Type **Structure Dev**, creative mode, cheats on. The overworld is void with a small stone platform at spawn.
2. `/function faetouched:dev/fae_treehouse_village/layout`: sets day, no weather or mobs, loads the area, moves you near the origin, and two seconds later draws the boxes: each one a structure block at its corner (outline shown), a glass plate underneath and a sign with its kind and variant. Chains in the gaps show which doorways join.
3. `/function faetouched:dev/fae_treehouse_village/fill` once: pastes the placeholder pieces into the boxes. Placeholders hold no air, so they paste over what's there without clearing it; your own saved pieces (which the world's copies make it paste once they exist) do hold air and replace a box's contents. Run it at the start, not over work in progress.
4. Build inside the boxes. Jigsaw blocks are the doorways: keep them on the box faces where they are, or move one and say so; the export reports every change.
5. `/structuredev save fae_treehouse_village` writes every box to disk (within 16 chunks of you). Don't use redstone on the structure blocks: a powered structure block saves only to memory.[^mc-jar]
6. Tell Claude the world's folder name (under `minecraft/saves/`).
7. To see whole structures once Claude has exported and wired: in a normal creative world, stand in a biome the spec's `biomes` names (a forest for the village) and run `/place structure faetouched:<name>` a few times, moving between tries; each run picks pieces at random. Outside those biomes it fails: `/place` checks them.

A world's own saved pieces (`generated/faetouched/structures/`) win over the pack's inside that world, for `place template` and `/place structure` alike. So in the Structure Dev world, `/place structure` would build with the boxes' latest saves for most pieces, but the level copies only exist in the pack and lag until the next export and wire. Judge whole structures in a separate world.

The plan view is **exploded**: joined pieces sit 3 blocks apart (the spec's `gap`) instead of touching, so every outline, plate and structure block has room. A house that stands inside its deck's box in the real structure is pulled up clear of the deck.

## Claude's side

- `node tools/structure-dev.js layout structures/<name>/spec.json` writes the three functions and any missing placeholder pieces. It never overwrites an existing piece, and never one the manifest marks as the author's, even with `--force-placeholders`.
- `node tools/structure-dev.js check structures/<name>/spec.json` checks the spec (sizes within 48, jigsaws on the faces they point through, known connectors, every target naming a connector), the plan (each join's jigsaws face each other and the parent's target is the child's name, as the game requires; no boxes overlap) and that the functions are current.
- `node tools/structure-dev.js export structures/<name>/spec.json --world "<folder>"` reads the saved pieces from `<world>/generated/faetouched/structures/<name>/` (the folder the game's template manager writes; a `structure/` folder is read too, `structures/` winning). A piece still identical to its placeholder is skipped (the save command saves every box, touched or not); the comparison goes by block names and jigsaw data, not block states, because the game saves fuller states than a placeholder holds, so a change to block states alone (turning stairs, say) counts as untouched. A piece that matches the spec's size and connectors is copied into the pack and marked `author` in the manifest. A piece that differs (size, a missing, moved, extra or changed jigsaw) is listed and **not** copied, exit 1: update the spec to what was built, or rerun with `--accept` once the author confirms the change.
- Export lists the blocks each copied piece changed from its placeholder (`-x,y,z=block` gone, `+x,y,z=block` new), so a change the game made by itself shows up: the first save copied the crossroads because its lantern couldn't stand on a dirt path and dropped.
- An unreadable `manifest.json` stops `layout` and `export` rather than counting as empty, since it is what protects the author's pieces.
- `node tools/structure-dev.js wire structures/<name>/spec.json` (after every export or spec change) checks the math and writes the level copies, the pools and the structure. The math reads the jigsaws from the piece files, the author's builds included, since they are what the game uses: every jigsaw's pool exists, every piece in a pool can join every jigsaw that draws from it (a jigsaw named the target, facing a way the game can turn to meet it: up takes down, any side takes any side), every pool is used, and every piece is reachable from the start pool within `size` joins. A join into a cell inside the parent's own box (a house on its deck's pad) must also fit wholly inside that box under some rotation, as the game requires: if no piece of the pool fits, that is a problem; if only some don't (the hall never fits the small deck), it is a note, since the game just picks another. If anything fails it writes nothing. It is stricter than the game in two ways: a pool shared by jigsaws with different targets fails (keep one pool per connector), and a jigsaw can't draw from a pool outside the spec. It doesn't check `max_distance_from_center` or collisions between pieces outside a parent's box (slice 3). A file in the wiring's folders that it no longer writes is reported for `tools/recycle.ps1`, never deleted. `check` runs `wire --check` too.
- `node tools/test-structure-dev.js` runs the tests (plan joins, broken-copy controls, the NBT round trip, a real YUNG piece, layout, export and wire run in a temporary folder through `STRUCTURE_DEV_ROOT`, and a broken village for each wiring check).

### Spec rules

- Coordinates are x east, y up, z south, inside the piece's box.
- **The plan never rotates.** A child joins by a jigsaw facing opposite its parent's, so each box in the world is the piece exactly as saved. Write each piece in the orientation it has in the plan (`deck/wide`'s root faces west because it hangs on the trunk's east mount); the game rotates pieces freely when it generates.
- Horizontal doorways sit in the walking surface and become `final` when generated (planks, dirt path).
- Each piece has one box. A piece used twice in a real structure appears once in the plan; the other variants stand in the `rows` beyond the plan's south edge.
- A pool may use `{level}`; a per-level map (`{ "l1": ..., "l2": ... }`) picks a pool per level. Placeholders and exported pieces carry `level` and `by_level` in their place, since pool IDs can't hold braces. A piece file stores its pools inside its jigsaw blocks, so one file can't serve two levels: `wire` writes a copy per level (`levels/<level>/...`), matching each jigsaw to the spec by its position and changing nothing else in the file. A jigsaw in a levelled piece that the spec doesn't have stops `wire`: add it to the spec.
- Each piece lists its `pools`; the start piece's pool is the `wiring`'s `start_pool`. `projection` is `rigid` (the default) or `terrain_matching` (flat pieces that follow the ground, like the village's paths; a rigid piece joined to one sits at the ground's height there, as vanilla villages' houses do). `weight` (1-150, default 1) sets how often a piece is drawn from its pools.
- The `wiring` block holds the structure's settings: `engine` (`yungsapi:yung_jigsaw`, depth up to 128, or `minecraft:jigsaw`, up to 20), `size`, `max_distance_from_center` (at most 116 with terrain adaptation), `biomes`, `start_height` and `project_start_to_heightmap` (the village copies vanilla's plains village: height 0 at `WORLD_SURFACE_WG`), `terrain_adaptation` and `processors`.[^yung-jar][^mc-village] Lithostitched's engine isn't wired yet.
- Placeholder shapes are `["fill" | "walls" | "sphere", block, a, b]` ops, drawn in order (air erases), with the jigsaws on top. Placeholders are Claude's, made by script (the author's call, 2026-11-23); the author's builds replace them.
- A placeholder must survive being placed: a block that needs support (lantern, torch, ladder, flower) needs a full block under or behind it. A dirt path is slightly lower than a full block, so the crossroads' lantern dropped and the path under it turned to dirt; it now stands on mossy cobblestone.

## Making it sit well

Why structures float, slice hills, sit on rivers or fill with leaves, and every setting that helps, are in [Structure placement](/apis/structure-placement.md); its "Rules for the pack's structures" apply to every spec. For the pieces the author builds, that means:

- **Ground pieces carry their ground:** a foundation or apron below the floor (the beard only fills about 4-6 blocks), roots under a tree's base, and the floor at the piece's layer 1 (layer 0 and below get filled, 1 and up carved).
- **Elevated pieces stand on legs, not mounds:** put a marker block where a post meets the ground and let Better Nether Fortresses' pillar processor extend it down (the spec's processors; `wire` doesn't write per-piece processors yet), and give the piece no terrain adaptation.
- **Air only where it's needed:** save air in rooms and a few blocks above walkways, and `structure_void` everywhere else in the box, so the piece doesn't slice trees that are already standing. Command Structures' `/fillstructurevoid <radius>` fills a box's empty space with void in one go; then put air back where clearance is needed.
- **Paths are flat and terrain-matching,** with doorways in the walking surface, and a water rule turns them into planks or a bridge block over water.

## Testing a structure

`/place structure` builds into finished chunks, so it shows layout and terrain but not generation order (trees from neighbouring chunks) or the placement checks of a real start. Test both ways:

1. **`/place structure faetouched:<name>`** on a slope, beside a river and in dense forest (BOP or Terralith with Dynamic Trees), several times each. It runs the structure's own engine (YUNG's), its terrain adaptation and its biome list.
   - [Command Structures](/archive/mods-legacy/command_structures.md) (permission level 2) helps around it: `/spawnpieces <path> [location] [savepieces] [floorblock] [fillerblock] [rowlength] [spacing]` lays out every piece under a structure folder in rows, a quick look at all variants; `/fillstructurevoid <radius>` fills the air around you with structure void, the fast way to give a box void where it needs no clearance before `/structuredev save`.
   - Its `/spawnstructure <location> <pool> [depth] [heightmapsnap] ... [randomseed]` places from a pool into existing chunks with a repeatable seed, but through vanilla's jigsaw code with reach fixed at 80, no terrain adaptation, no checks and no `/locate`: YUNG's piece settings are probably ignored and, with `disableprocessors`, YUNG pieces are skipped. Use it for vanilla-engine structures, not the village.
2. With Dynamic Trees `debug = true` (`minecraft/config/dynamictrees-common.toml`), each tree attempt is marked by a concrete circle, which shows whether a clearing filter works.
3. Once the structure has a structure set: new chunks with Chunky on a fixed square, then `/locate` and fly the copies. `/structurify debug enable` with `debug_mode flatness|biome|overlap` draws each check's samples.
4. Grep the log for "Detected setBlock in a far chunk" (a feature reaching past its 3x3 chunks) and "Couldn't find template pool" (a jigsaw pointing nowhere), and take a spark profile if chunk generation slows.
5. A `/place` that fails for no visible reason may be a Structurify check refusing the site (unconfirmed whether checks run for `/place`).

## Not yet built

- **A structure set**, so a structure generates in new worlds by itself (spacing, separation, salt). Left out on purpose while the pieces are placeholders; the author decides when. Give it a unique salt and a minimum distance from 0,0 from the start.
- **Per-piece terrain adaptation and processors in `wire`:** YUNG's `enhanced_terrain_adaptation` (`yungsapi:none` on elevated pieces) and processor lists per spec piece, needed by B-047's fixes.
- **Slice 3**, simulation: assemble the structure many times offline and report piece counts, dead ends and footprint.
- **Slice 4**, big pieces and per-biome palettes through processors; Lithostitched's engine for structures that need a piece exactly N times. [Huge Structure Blocks](/archive/mods-legacy/hugestructureblocks.md) (installed 2026-11-24) raises the structure block's size and offset to 512, so big pieces can be saved directly instead of merged; `tools/structure-dev.js check` still caps a piece at 48 blocks per axis and needs the new limit (B-060). It also lifts vanilla's jigsaw `size` and reach limits but not YUNG's (`size` 0-128, reach 1-128), and a reach past 128 probably leaves far pieces unplaced, since a chunk looks for structure starts only 8 chunks around it.

## Before a release

Paxi applies its datapacks to every world, so a released pack would offer the Structure Dev world type and the dev functions to players. Leave `minecraft/config/paxi/datapacks/faetouched_structure_dev/` and `minecraft/kubejs/server_scripts/structure_dev.js` out of release builds (the command needs operator rights, so it is harmless, only clutter).

## Open questions

- Answered in game (2026-11-23): the Structure Dev world type shows at Create World; `/structuredev save` writes every box to `generated/faetouched/structures/`; `/place structure` builds the wired village, and only in the structure's biomes (forests), so `/place` does check biomes.
- The placement quirks the author saw on the first `/place` tests (B-047, not yet described). [The structure research](../../reference/research/2026-11-24-structure-generation.md) (2026-11-24) predicts the likely ones from the mechanics (rigid pieces hung from one height sample, `beard_thin`'s 4-6 block reach, paths on water, forest leaves and Dynamic Trees branches in the pieces) and lists fixes cheapest first in its section 6, all untested; two of them need `wire` to write per-piece terrain adaptation and processor lists.
- Uneven ground: rigid tree pieces don't follow terrain. `beard_thin` fills earth under rigid pieces and clears above them, so a landing tree over a dip should get a mound rather than float; how it looks needs the game.

[^mc-jar]: Minecraft 1.21.1 client jar: the structure block entity's save method takes a write-to-disk flag; the block's redstone handler passes false (memory only) and the Save button's packet handler passes true.
[^yung-jar]: YUNG's API 5.1.9 jar, read with `node tools/jar.js class`: `YungJigsawStructure`'s codec (vanilla structure settings, `start_pool`, optional `start_jigsaw_name`, `size` 0-128, `start_height`, optional `project_start_to_heightmap`, `max_distance_from_center` 1-128, and the messages "must not exceed 116 when using vanilla terrain_adaptation" and "cannot use both vanilla terrain_adaptation and enhanced_terrain_adaptation"); `YungJigsawSinglePoolElement` requires `location` and `processors`, and `projection` through vanilla's element codec.
[^mc-village]: Minecraft 1.21.1 client jar: `village_plains.json` (`start_height` absolute 0, `project_start_to_heightmap` WORLD_SURFACE_WG, `terrain_adaptation` beard_thin, `max_distance_from_center` 80) and the plains streets pool (terrain_matching elements, `fallback` minecraft:empty).
