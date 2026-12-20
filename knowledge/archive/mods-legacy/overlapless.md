---
type: Mod
title: StructureOverlapless
description: Skips a structure whose box overlaps one already generated, first come first served; can also guard listed features.
resource: https://www.curseforge.com/projects/1451998
tags: [worldgen, structures]
integrates: []
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/overlapless-1.21.1-1.2.0.jar.disabled
    title: Installed jar, neoforge.mods.toml, overlapless.mixins.json, ChunkGeneratorMixin, FeatureMixin, ExistingStructures and Config (javap -v)
  - id: curseforge
    resource: https://www.curseforge.com/minecraft/mc-mods/structureoverlapless
    title: CurseForge project page, read 2026-11-26
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: neoforge
    resource: ../../../../../libraries/net/neoforged/neoforge/21.1.265/neoforge-21.1.265-client.jar
    title: NeoForge 21.1.265 client jar, ServerLevel.save (javap -c)
  - id: research
    resource: ../../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank (research, 2026-11-24), section 5 (Structurify settings)
files: [../../../minecraft/config/overlapless-common.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.21.1-1.2.0, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

By Kall (MIT).[^meta] A structure that would overlap one already generated is skipped, not moved; it affects only newly generated chunks.[^curseforge] Registers nothing.

- **How it decides** (`ChunkGenerator.tryGenerateStructure`, a wrap of `StructureManager.setStartForStructure`): after the structure's layout is built, its bounding box is checked against the boxes it has recorded, by chunk column with a Y range per structure (the log says "section", but it isn't per section). On a skip the start is never stored; otherwise its box is recorded for every chunk column it covers.[^jar] Read from vanilla's code, the structure set's attempt at that spot is used up, so nothing else is tried there (inference).
- **Features** (`Feature.place`, HEAD, cancellable): only features listed in `SkippableFeatures` are checked against recorded structures.[^jar]
- **Its memory isn't saved:** the recorded boxes live in memory and are **cleared on every `LevelEvent.Save`**.[^jar] NeoForge fires that event on every level save that isn't skipped, autosaves included,[^neoforge] so it only sees structures generated since the last save, and nothing across a restart.

# Role in the pack

Added by the author on 2026-11-26 with [SGI](/mods/structure_generation_improver.md) and [StructBlend](/mods/structblend.md). It doesn't touch terrain, so it doesn't conflict with either.

Disabled the same day, before any world ran with it (see "Why it's disabled").

# Dependencies

None declared; it uses MixinExtras, which NeoForge ships.[^jar] Server side (client optional).[^curseforge]

# Config

`minecraft/config/overlapless-common.toml`, section `[Overlapless]`:[^jar]

- `UnskippableStructures = []`: structure IDs that always generate.
- `SkippableFeatures = []`: feature IDs kept out of structures (the file's comment lists the vanilla feature types; not trees, ores or flowers).
- `PrintStructureSkipEventInLog = true`, `PrintFeatureSkipEventInLog = true`: one INFO line per skip ("Section at ... is occupied by structure X. Skipping the generation of Y").

# Integration points

No code for other mods.[^jar] It applies to every structure, YUNG's and Lithostitched's included; structure sets' spacing and exclusion zones are decided earlier and are unaffected. [Structurify](/mods/structurify.md) wraps the whole `tryGenerateStructure` method while this mod wraps a call inside it, so both should apply (untested). A write lock per stored start serialises that step across C2ME's workers, and every feature placement costs one registry lookup and set check; both small.[^jar]

# Test pack

`test`: it changes what worldgen produces.

# Why it's disabled

The author's call, 2026-11-26. It largely repeats what [Structurify](/mods/structurify.md) already does here (`prevent_structure_overlap: true`, padding 0),[^research] and it forgets every recorded structure on each save.[^jar][^neoforge] Its one addition, keeping listed features out of structures, wasn't needed. If it returns, put the pack's own structures in `UnskippableStructures` where they must always appear.

# Open questions

- None while disabled. It never ran in a world (the 2026-11-26 log loads it, then stops at the main menu).

[^jar]: Installed jar `overlapless-1.21.1-1.2.0.jar`: neoforge.mods.toml, overlapless.mixins.json, ChunkGeneratorMixin's `@WrapOperation`, FeatureMixin, ExistingStructures (its lock and the `shutdown(LevelEvent$Save)` handler that clears the map), Config (javap -v).
[^curseforge]: CurseForge project page for StructureOverlapless, read 2026-11-26.
[^research]: Structure research of 2026-11-24, section 5: the pack's Structurify settings.
[^meta]: reference/mod-meta.json: authors, licence, dependencies and configs.
[^neoforge]: NeoForge 21.1.265 client jar, `ServerLevel.save(ProgressListener, boolean, boolean)` (javap -c): it posts `LevelEvent$Save` unless the third argument (skip save) is true.
