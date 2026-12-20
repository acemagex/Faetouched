---
type: Mod
title: Huge Structure Blocks
description: Raises the structure block's size limit from 48 to 512 blocks and lifts vanilla jigsaw depth and range limits.
resource: https://modrinth.com/mod/AMLtKGdJ
tags: [pack-tooling, optimization, utility]
mods: { hugestructureblocks: "1.1.6" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-24T21:01:10Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/huge-structure-blocks-neoforge-1.1.6.jar
    title: Installed jar, META-INF/neoforge.mods.toml, hugestructureblocks.mixins.json and the mixin classes (read with javap -v for the injection points)
  - id: vanilla
    resource: ../../../../../libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar
    title: Minecraft 1.21.1 with Mojang names, the classes the mixins target (JigsawStructure, JigsawPlacement, PlaceCommand, StructureBlockEntity, ServerboundSetStructureBlockPacket, StructureBlockRenderer, JigsawBlockEditScreen, ChunkGenerator)
  - id: yungsapi
    resource: ../../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: YUNG's API 5.1.9, YungJigsawStructure's codec ranges
  - id: modrinth
    resource: https://modrinth.com/mod/huge-structure-blocks
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: modrinth-page
    resource: https://api.modrinth.com/v2/project/AMLtKGdJ
    title: Modrinth project page body, read 2026-11-24
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: research
    resource: ../../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank (research, 2026-11-24), section 5 "Candidates"
---

# What it adds

Its summary: structure blocks up to 512 blocks, optimised.[^modrinth] All its changes are mixins into vanilla classes. The limit changes are marked `require = 0`, so a missed target fails silently instead of crashing; the jigsaw codec wrap, the block-entity cache hooks and the corner-search overwrite are required.[^jar]

- **Structure block, 48 to 512 per axis.** In `StructureBlockEntity.loadAdditional` the ±48 offset clamp becomes ±512 and the 0-48 size clamp 0-512 (`StructureBlockUnlimit`). The edit packet (`ServerboundSetStructureBlockPacket`) carries the offset and size as bytes clamped to ±48; the mod appends them again as ints, clamped to ±512 and 0-512 (`ClientUpdateStructureBlockUnlimit`), which changes the packet's format, so client and server both need the mod.[^jar][^vanilla]
- **Faster corner search (Detect).** Vanilla scans a box 80 blocks out in X and Z, over the full height, for corner-mode structure blocks; the mod overwrites `getRelatedCorners` to read a per-level cache of server-side structure blocks (`StructureBlockCache`, kept by `BlockEntityMixin` and `WorldMixin`), and takes the two nearest corners with the same name within 512 blocks.[^jar][^vanilla]
- **Outline render distance, 96 to 256 blocks** (`StructureBlockRenderMixin`, client only).[^jar][^vanilla]
- **Jigsaw structures (vanilla's type only).** In `JigsawStructure`'s codec both `Codec.intRange` calls become a plain `Codec.INT`, so `size` (vanilla 0-20) and `max_distance_from_center` (vanilla 1-128) take any integer; the validation that `max_distance_from_center` plus terrain-adaptation padding (12) stays at or below 128 now allows 512; and the two code-only constructors' default reach goes from 80 to 500 (`JigsawStructureUnlimit`). It targets only vanilla's `JigsawStructure`: YUNG's `yungsapi:yung_jigsaw` keeps its own codec (`size` 0-128, `max_distance_from_center` 1-128).[^jar][^vanilla][^yungsapi]
- **Jigsaw block and `/place jigsaw`.** The reach used by `JigsawPlacement.generateJigsaw` (the jigsaw block's Generate button and `/place jigsaw`) goes from 128 to 512 (`JigsawPlacementUnlimit`), and `/place jigsaw`'s `max_depth` argument from 1-20 to 1-2,147,483,647 (`PlaceCommandUnlimit`). The jigsaw block screen's Levels slider is untouched, so it still stops at 20.[^jar][^vanilla]
- Registers one creative tab (registered as `example`, titled "Structures") holding the structure block, jigsaw block and structure void (`HSBForge`, its only `DeferredRegister`); no items, blocks, data components or attachment types.[^jar] The mod page lists the same changes.[^modrinth-page]

# Role in the pack

Installed by the author on 2026-11-24 from the [structure research](../../../reference/research/2026-11-24-structure-generation.md)'s candidates, rated high for Structure Dev:[^research] it lets the [Structure Dev](/playbooks/structure-dev.md) world save pieces over 48 blocks, the playbook's "Not yet built" slice 4.

# Dependencies

None beyond NeoForge and Minecraft.[^jar][^meta]

# Config

No config files: none in `minecraft/config/`, and the jar has no config code.[^jar][^meta]

# Integration points

- None found. Its mixins target only vanilla classes; it doesn't touch YUNG's API, Lithostitched's alternate jigsaw type or Structurify. Structurify's jigsaw mixin modifies field reads in `JigsawStructure.findGenerationPoint`, a different point from this mod's codec, constructor and validation changes.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (only a creative tab).

# Open questions

- Not yet seen in game: the last game log (2026-11-23) predates the install. Check the log line "New structure size = 512" and save a piece over 48 blocks in the Structure Dev world.
- Detect only finds corner blocks whose block entities are loaded on the server (the cache fills on `setLevel` and empties on `setRemoved`, which chunk unloading calls), where vanilla read the blocks directly. Keep both corners in loaded chunks (inference from the bytecode).
- Raising a worldgen structure's `max_distance_from_center` past 128 is probably unsafe even though the codec now allows it: vanilla's `ChunkGenerator.createReferences` still looks for structure starts only 8 chunks around each chunk, so pieces further than that from the start chunk would likely not be placed (inference from the bytecode, untested).[^vanilla] In this pack vanilla jigsaw structures are assembled by Lithostitched's generator (see [Structure Layout Optimizer](/mods/structure_layout_optimizer.md)), which is passed the same value.
- Pack data that relies on the raised limits (a jigsaw `size` over 20, a reach over 128) would fail to load in any pack without this mod, the test and light packs included.
- The jar ships an access widener (`hugestructureblocks.accesswidener`, Yarn names) and a Fabric-style refmap; the NeoForge mixin config names no refmap and the mixins use Mojang names, so neither seems to be used here.

[^jar]: Installed jar `huge-structure-blocks-neoforge-1.1.6.jar`: neoforge.mods.toml, hugestructureblocks.mixins.json, the mixin classes' annotations and constants (javap -v), HSBForge and HugeStructureBlocksMod.
[^vanilla]: Minecraft 1.21.1 classes with Mojang names (Prism's client srg jar): the constants each mixin replaces, and `ChunkGenerator.createReferences`' 8-chunk radius.
[^yungsapi]: YUNG's API 5.1.9 jar, YungJigsawStructure's codec (`size` 0-128, `max_distance_from_center` 1-128).
[^modrinth]: Modrinth project summary for huge-structure-blocks, as stored in reference/mod-meta.json.
[^modrinth-page]: Modrinth project page body for huge-structure-blocks, read 2026-11-24.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs and registry counts.
[^research]: Structure research of 2026-11-24, section 5, "Candidates" table.
