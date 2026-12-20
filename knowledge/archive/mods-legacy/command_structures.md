---
type: Mod
title: Command Structures
description: Operator commands that spawn a jigsaw structure from a template pool, lay out NBT pieces in a grid and line up mobs.
resource: https://modrinth.com/mod/WEfvvlnl
tags: [pack-tooling, utility, worldgen]
mods: { command_structures: "4.4.2+1.21.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-24T21:01:10Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/command_structures-4.4.2+1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml, command_structures.mixins.json and the four command classes
  - id: source
    resource: https://github.com/TelepathicGrunt/CommandStructures/tree/1.21-Arch
    title: Source on the 1.21-Arch branch (gradle.properties mod_version 4.4.2, minecraft_version 1.21.1), the commands' Java files, read 2026-11-24
  - id: yungsapi
    resource: ../../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: YUNG's API 5.1.9, YungJigsawPoolElement and YungJigsawSinglePoolElement class hierarchy
  - id: modrinth
    resource: https://modrinth.com/mod/commandstructures
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: modrinth-page
    resource: https://api.modrinth.com/v2/project/WEfvvlnl
    title: Modrinth project page body (argument descriptions), read 2026-11-24
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: research
    resource: ../../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank (research, 2026-11-24), section 5 "Candidates"
---

# What it adds

Its summary: spawn jigsaw structures by command.[^modrinth] Four commands, each needing permission level 2 (operators and cheats). Arguments in brackets are optional, but each needs the ones before it.[^jar][^source]

- **`/spawnstructure <location> <startpoolresourcelocation> [depth] [heightmapsnap] [legacyboundingboxrule] [disableprocessors] [sendchunklightingpacket] [randomseed]`**: builds a layout from a **template pool** (not a structure) with vanilla's `JigsawPlacement.addPieces`, then calls each piece's `postProcess` with an infinite bounding box straight into the live level, so it builds into chunks that already exist. Defaults: depth 10 (no upper bound), the rest false. Fixed settings: reach 80, no pool aliases, zero dimension padding, waterlogging ignored. `heightmapsnap` projects the start onto the `WORLD_SURFACE_WG` heightmap; `legacyboundingboxrule` is vanilla's village expansion hack; `disableprocessors` swaps each vanilla single pool element's processors for `minecraft:empty` while it places; `sendchunklightingpacket` resends nearby chunks to players. `randomseed` (a long) seeds both the layout and the processors, so the same seed repeats the same layout anywhere; without it the layout uses the world seed and the start chunk, and the processors a fresh random seed each run.[^source][^modrinth-page]
- **`/spawnpieces <resourcelocationpath> [location] [savepieces] [floorblock] [fillerblock] [rowlength] [spacing]`**: lays out every `.nbt` template under `data/<namespace>/structure/<path>` (a prefix match, so a folder or one file) in a grid, each through a structure block in Load mode that is then left in Save mode. It first overwrites the whole area: floor block (default barrier) and filler block (default air) up to the spacing's height. Defaults: 13 per row, spacing the largest template width plus 1. `savepieces` re-saves every piece to the world's `generated` folder. It lays out templates by folder, not a pool's elements.[^source][^modrinth-page]
- **`/spawnmobs <namespace or all> [location] [rowlength] [livingentities]`**: one of every entity type in a namespace, in a grid 12 blocks apart over a barrier floor, frozen (no AI, no gravity, invulnerable, persistent).[^source]
- **`/fillstructurevoid <radius>`**: flood-fills air connected to the player's position with structure void, within the radius; enclosed rooms stay air. It reports to the player without a null check, so from the console it would likely fail (inference from the source).[^source]
- Adds a log filter on the root logger that drops every "Trying to mark a block for PostProcessing @" message, from any mod (`LogSpamFiltering`).[^jar]
- The mod page also lists `/spawnfeature`, `/spawnplacedfeature` and `spawnrawstructure`, marked 1.18 only; none is in this jar.[^modrinth-page][^jar]

# Role in the pack

Installed by the author on 2026-11-24 from the [structure research](../../../reference/research/2026-11-24-structure-generation.md)'s candidates, rated high for testing structures in game.[^research] Structure workflow: [Structure Dev](/playbooks/structure-dev.md).

# Dependencies

None beyond Minecraft.[^jar][^meta]

# Config

No config files.[^jar][^meta]

# Integration points

- None found. Its two mixins are accessors into vanilla (`ChunkMap`'s view distance, `SinglePoolElement`'s processors).[^jar]
- With YUNG's API: `/spawnstructure` will take a YUNG start pool, since YUNG's pools are ordinary template pools, but it assembles them with vanilla's placer, not YUNG's `JigsawStructureAssembler`. YUNG's `yungsapi:yung_single_element` extends `StructurePoolElement` directly (through `YungJigsawPoolElement`), so vanilla can place it, but YUNG-only element settings (max count, depth limits, conditions, ignore bounds, dead-end pools, modifiers, enhanced terrain adaptation) are probably ignored, and with `disableprocessors` true only vanilla single pool elements are placed at all, so YUNG pieces would be skipped (inference from the source and YUNG's classes, untested).[^source][^yungsapi]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (commands only).

# Open questions

- Not yet used in game: the last game log (2026-11-23) predates the install.
- What it places is not a structure: no structure start is written, so `/locate` won't find it, and structure spawns, the structure's terrain adaptation (beard), its biome and placement checks and its structure type's own settings (a YUNG or Lithostitched jigsaw's) are all skipped. `/place structure` is the test of the real thing; this is for looking at layouts and pieces.
- How a YUNG structure's layout from `/spawnstructure` compares with the same structure from `/place structure` (for the fae treehouse village) is untested.
- `/spawnstructure`'s reach is fixed at 80 in its own call, so [Huge Structure Blocks](/mods/hugestructureblocks.md)' raised limits don't apply to it.
- The log filter hides a worldgen warning pack-wide, which could hide a real problem while debugging structures.

[^jar]: Installed jar `command_structures-4.4.2+1.21.1.jar`: neoforge.mods.toml, command_structures.mixins.json, the command classes' strings and members, CommandStructuresNeoForge, LogSpamFiltering.
[^source]: CommandStructures source, branch 1.21-Arch (version 4.4.2 for 1.21.1): StructureSpawnCommand, SpawnPiecesCommand, SpawnMobsCommand and FillStructureVoidCommand.
[^yungsapi]: YUNG's API 5.1.9 jar: YungJigsawSinglePoolElement extends YungJigsawPoolElement extends StructurePoolElement; the element settings live in YungJigsawPoolElement.
[^modrinth]: Modrinth project summary for commandstructures, as stored in reference/mod-meta.json.
[^modrinth-page]: Modrinth project page body for commandstructures (argument descriptions), read 2026-11-24.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs and registry counts.
[^research]: Structure research of 2026-11-24, section 5, "Candidates" table.
