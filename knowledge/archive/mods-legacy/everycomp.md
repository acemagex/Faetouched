---
type: Mod
title: Every Compat
description: Adds missing wood-type variants of blocks from other mods for every installed wood type (disabled 2026-11-18: launch time and EMI clutter).
resource: https://modrinth.com/mod/eiktJyw1
tags: [building, library, utility]
integrates: [beautify, chipped, create, dramaticdoors, farmersdelight, handcrafted, lolmcv, mcwbridges, mcwdoors, mcwfences, mcwlights, mcwroofs, mcwstairs, mcwwindows, regions_unexplored, twilightforest]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/everycomp-1.21-2.11.56-neoforge.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/every-compat
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/eiktJyw1
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: log
    resource: ../../../minecraft/logs/2026-10-09-5.log.gz
    title: Archived game log of a 2026-10-09 session (not in git)
  - id: gamewatch
    resource: ../../../.claude/game-watch.json
    title: game-watch settings (which log lines count as errors)
  - id: dumps
    resource: ../../../reference/dumps/full/tags.txt
    title: Generated tag dump, with reference/dumps/block.txt and item.txt
  - id: entries
    resource: ../../../minecraft/config/everycomp-entries.toml
    title: Every Compat's generated entries config, after the 2026-10-29 mod changes
  - id: crash1
    resource: ../../../minecraft/crash-reports/crash-2026-01-08_18.10.47-client.txt
    title: Crash report crash-2026-01-08_18.10.47-client.txt (not in git)
  - id: crash2
    resource: ../../../minecraft/crash-reports/crash-2026-01-09_17.00.27-client.txt
    title: Crash report crash-2026-01-09_17.00.27-client.txt (not in git)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/everycomp-client.toml, ../../../minecraft/config/everycomp-common.toml, ../../../minecraft/config/everycomp-entries.toml, ../../../minecraft/config/everycomp-hazardous.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.21-2.11.56, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- An addon that fills gaps in popular mods by adding their blocks in every wood type installed.[^page]
- Its Modrinth summary lists the mods it supports, including Quark, Twilight Forest, Twigs, Farmer's Delight and Macaw's.[^modrinth]
- Registers about 26,800 items and 27,000 blocks, up from about 19,000 each before the 2026-10-29 mod changes.[^meta]
- Those changes added three mods with many wood and stone types. Counting every module, it now generates 2,585 blocks from [BetterEnd](/mods/betterend.md)'s types, 2,970 from [BetterNether](/mods/betternether.md)'s and 2,121 from [The Twilight Forest](/mods/twilightforest.md)'s, plus 96 and 48 for the two Dynamic Trees addons for BetterEnd and BetterNether. Their entries in `everycomp-entries.toml` (`[types.wood_type.<mod>]`, `[types.stone_type.<mod>]` and `[types.leaves_type.<mod>]`) can switch them off when those mods are trimmed.[^dumps][^entries]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [moonlight](/mods/moonlight.md).

**Required by:** [stonezone](/mods/stonezone.md).

**Optional / integrates with:** [create](/mods/create.md), [mcwdoors](/mods/mcwdoors.md), [regions_unexplored](/mods/regions_unexplored.md).

# Config

- [minecraft/config/everycomp-client.toml](../../../minecraft/config/everycomp-client.toml): client settings
- [minecraft/config/everycomp-common.toml](../../../minecraft/config/everycomp-common.toml): common settings
- [minecraft/config/everycomp-entries.toml](../../../minecraft/config/everycomp-entries.toml): which entries are generated (by name)
- [minecraft/config/everycomp-hazardous.toml](../../../minecraft/config/everycomp-hazardous.toml): hazardous entries (by name)

# Integration points

Every integration is a module (a folder under `every_compat/modules/` in the jar) that adds another mod's wooden blocks in every installed wood type. The block dump shows which modules are active in the pack, by their `everycomp:<prefix>/` block IDs.[^jar][^dumps] The wood types come from whichever mods are installed (the block IDs name them, Biomes O' Plenty woods among them), so those mods are not module integrations.[^dumps]

- [Beautify!](/mods/beautify.md): blinds, picture frames and trellises (`bd/`, 186 blocks).[^jar][^dumps]
- [Chipped](/mods/chipped.md): Chipped's wood variants and their tags (`ch/`, 11,385 blocks); also the source of the log noise below.[^jar][^dumps]
- [Create](/mods/create.md): windows and window panes (`c/`, 124 blocks); Create is an optional dependency.[^meta][^jar][^dumps]
- [Dramatic Doors](/mods/dramaticdoors.md): tall and short doors, mostly of Macaw's door styles (`dd/` and `ddm/`, 1,118 blocks).[^jar][^dumps]
- [Farmer's Delight](/mods/farmersdelight.md): cabinets (`fd/`, 60 blocks).[^modrinth][^jar][^dumps]
- [Handcrafted](/mods/handcrafted.md): benches, chairs, trims and other furniture (`hc/`, 930 blocks).[^jar][^dumps]
- [More Chests Variants](/mods/lolmcv.md): chests and trapped chests (`mcv/`, 124 blocks), from the `lieonlion` module.[^jar][^dumps]
- [Macaw's Bridges](/mods/mcwbridges.md): bridges and piers (`mcb/`, 364 blocks).[^modrinth][^jar][^dumps]
- [Macaw's Doors](/mods/mcwdoors.md): doors (`mcd/`, 1,364 blocks); an optional dependency.[^meta][^jar][^dumps]
- [Macaw's Fences and Walls](/mods/mcwfences.md): hedges, fences and gates (`mcf/`, 699 blocks).[^modrinth][^jar][^dumps]
- [Macaw's Lights and Lamps](/mods/mcwlights.md): ceiling fan lights and tiki torches (`mcl/`, 182 blocks).[^modrinth][^jar][^dumps]
- [Macaw's Roofs](/mods/mcwroofs.md): roofs (`mcr/`, 868 blocks).[^modrinth][^jar][^dumps]
- [Macaw's Stairs](/mods/mcwstairs.md): stairs, balconies and railings (`mws/`, 480 blocks).[^modrinth][^jar][^dumps]
- [Macaw's Windows](/mods/mcwwindows.md): windows, shutters, blinds and curtain rods (`mcw/`, 1,104 blocks).[^modrinth][^jar][^dumps]
- [Regions Unexplored](/mods/regions_unexplored.md): branches and shrubs (`ru/`, 96 blocks); an optional dependency.[^meta][^jar][^dumps]
- [The Twilight Forest](/mods/twilightforest.md) (installed 2026-10-29): banisters, drying racks and hollow logs (`tf/`, 407 blocks, counted 2026-10-29).[^dumps]
- The per-module counts above were taken on 2026-10-20, before the 2026-10-29 mod changes, and have grown since (Chipped's `ch/` alone is now 15,561 blocks).[^dumps]
- Also has modules for dozens of mods that are not in the pack, among them Quark, Twigs, Another Furniture, Decorative Blocks, MrCrayfish's Furniture, Valhelsia, Architect's Palette and Storage Drawers.[^jar][^modrinth]
- **Known log noise** (checked 2026-10-09): 151 Chipped tags fail to load, one per leaves block of three Dynamic Trees addons, and each is logged twice per resource reload, so about 300 WARN lines per reload ("Couldn't load certain entries within the tag everycomp:ch/…"). The session checked had three reloads and 906 such lines (dtbwg 432, dtru 246, dtbop 228).[^log]
  - The cause: it builds Chipped item tags for the leaves of Dynamic Trees addon woods. Those leaves are blocks with no item; `dtru:palm_leaves` is in the block dump but not the item dump.[^dumps]
  - [Load My F***ing Tags](/mods/lmft.md) turns each failure into a warning (logged by `io.wispforest.lmft.LMFTCommon` at WARN), so the only effect is log noise. KubeJS also logs each tag at ERROR ("Couldn't load tag everycomp:ch/… as it is missing following references"), about 150 lines per reload.[^log]
  - game-watch ignores both: no pattern matches the WARN lines, and an exclude pattern ("Couldn't load tag everycomp:") silences the ERROR ones.[^gamewatch]

# Test pack

`test`: adds 26793 items, 26952 blocks, no recipe types.

# Why it's disabled

The author disabled it on 2026-11-18, with Stone Zone and Chipped, for launch time and EMI clutter: the pack has enough building blocks without every variant of every block. The client launch roughly halved between the last run with them (2026-11-17: resource reload 70.7 s, launch 105.9 s by ModernFix) and the first without (2026-11-18: 19.4 s and 52.6 s). Four mods went off in between (these three and Crafting Recipes For Create) and one was added (Create: Gas canisters), so the saving is theirs, with the variant generators the likely cost; read from the two launch logs' timestamps.

# Open questions

Every Compat is disabled since 2026-11-18 (launch time and EMI clutter, the author's call): these lines stay as the record and won't be checked.

- Whether to silence the Chipped module's tag warnings is undecided (listed in [Now](/now.md)); the recommendation is to leave them.
- Both crashes: "Every Compat encountered an error loading a module", thrown when its error screen was closed (`ErrorMessageScreen.onClose`), version 1.21-2.11.23; neither report names the module or the error. Still possible: unknown; the installed 1.21-2.11.56 is newer.[^crash1][^crash2]
- latest.log: 656 "Failed to generate log texture ... Image is not allocated" lines, each paired with a Moonlight "Tried to save a non allocated texture image" line, for Chipped-module log textures (example: Chipped's oak firewood log top, for Create Diesel Generators' chip wood). Still possible (newest log); whether those blocks show missing textures in game is unchecked.[^latestlog]
- latest.log: 9 palette or texture failures for Twilight Forest's canopy wood (texture file not found). Still possible.[^latestlog]
- latest.log: 37 "Block ... has no item. This likely means getBlockTypeOf was called too early. This is a bug" lines for Dynamic Trees addon leaves (example: Oh The Biomes We've Gone's pine leaves, from dtbwg). Still possible.[^latestlog]
- latest.log: 8 overlay failures (6 "apply overlays & generate texture", 2 "apply overlays to texture") and 3 texture failures (1 "Failed to get Log Texture", 2 "Failed to get texture") (missing texture files). Still possible.[^latestlog]
- latest.log: 2 notices that Every Compat's blocks are more than a third of all registered blocks, the Chipped module the largest (3,956 blocks). Still possible.[^latestlog]
- latest.log: 1 "[server entry set] ... SimpleEntrySet ...: Cannot read field \"location\" because \"res\" is null", straight after a missing Dramatic Doors tall Macaw door loot table (see [Dramatic Doors](/mods/dramaticdoors.md)), with 17 more failures of the same cause reported at WARN. Still possible.[^latestlog]
- latest.log: 1 "37 of our blockstates have states with no model" (the Chipped-module apple leaves for the Dynamic Trees addons) and 1 "129 of our models could not be loaded" (the first examples are Stone Zone's Macaw bridge and fence models for Biomes O' Plenty and BetterEnd stones; see [Stone Zone](/mods/stonezone.md)). Still possible: those blocks may show missing models.[^latestlog]
- latest.log: the KubeJS tag errors described above appear 163 times in this log. Still possible (known noise).[^latestlog]

[^jar]: Installed jar `everycomp-1.21-2.11.56-neoforge.jar`, mod metadata and its `modules/` packages.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^log]: `minecraft/logs/2026-10-09-5.log.gz`, a 2026-10-09 session with three resource reloads; lines counted per addon. Each reload logs the tags on a worker thread, then on the main thread. `2026-10-08-1.log.gz` (one reload) has 302.
[^gamewatch]: `.claude/game-watch.json`: its include and exclude patterns, applied to these lines.
[^dumps]: `reference/dumps/full/tags.txt` (the `#everycomp:ch/dtru/palm_leaves` tag), `reference/dumps/block.txt` (block counts per module prefix, counted 2026-10-20; the `tf/` module, the Chipped total and the per-mod wood and stone counts on 2026-10-29) and `reference/dumps/item.txt`.
[^entries]: `minecraft/config/everycomp-entries.toml`: its `wood_type`, `stone_type` and `leaves_type` sections for betterend, betternether and twilightforest (and `leaves_type` for the two Dynamic Trees addons), every entry `true`.
[^crash1]: `minecraft/crash-reports/crash-2026-01-08_18.10.47-client.txt`, read 2026-11-03.
[^crash2]: `minecraft/crash-reports/crash-2026-01-09_17.00.27-client.txt`, read 2026-11-03.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
