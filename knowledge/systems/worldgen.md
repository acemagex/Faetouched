---
type: Pack System
title: Worldgen
description: Terrain and biomes for the three dimensions as parts of Faerie (the Nether and End mapping is proposed); candidate mods, conflicts and the test plan. The author's overworld biome list is applied (decision 0012); terrain and the other dimensions aren't chosen yet.
tags: [worldgen, biomes, performance]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T21:27:35Z }
sources:
  - id: survey
    resource: https://api.modrinth.com/v2/search
    title: Modrinth API survey of 1.21.1 NeoForge worldgen mods, 2026-10-23 (about 280 hits over 60 queries; versions and dates per mod page)
  - id: moddex
    resource: https://moddex.gg/
    title: moddex.gg, checked 2026-10-23 as a tag and rating browser
  - id: wover
    resource: https://github.com/Reijin2312/WorldWeaver-New-Dawn/issues
    title: WorldWeaver New Dawn issue tracker (issues 7, 8, 13, 15)
  - id: tectonic
    resource: https://github.com/Apollounknowndev/tectonic/wiki/Config
    title: Tectonic config wiki
  - id: tb
    resource: https://github.com/Glitchfiend/TerraBlender/wiki/Getting-started
    title: TerraBlender wiki
  - id: export
    resource: ../../visualizer/public/data/biomes.json
    title: The visualizer's biome export (generating dimensions and tags per biome) and RU's common.json, 2026-10-31
---

# Goal

Each dimension is part of Faerie (see [the vision](/design/vision.md)). The overworld is the realm itself (enchanted woods, mists, moors, bogs, crystal caves: the research brief's reading). For the Nether and End, the author leans toward reworking them, probably with [BetterNether](/mods/betternether.md) and [BetterEnd](/mods/betterend.md) trimmed down, and is open to Claude's proposal of the Nether as the hostile Unseelie lands and the End as the edge of the realm where the Veil is thinnest. The author re-enabled both on 2026-10-29 for B-013, with their libraries; which of their biomes and content to trim comes later. [Terralith](/mods/terralith.md) 2.6.2 is installed (2026-11-04, with dtterralith); BetterNether and BetterEnd stay for their dimensions (2026-11-18); Tectonic was turned down (2026-11-19). Performance matters: a small private server, with factories later.

# Findings (research, 2026-10-23)

Read from mod pages and issue trackers; nothing tested in game.[^survey]

- **moddex.gg** is a tag and rating browser with no compatibility or performance data, and its filters didn't narrow to NeoForge 1.21.1, so Modrinth was the main source.[^moddex]
- **Installed and toggleable:** Biomes O' Plenty (per-biome toggles; region weights 10, 8 and 2, no per-biome weight), Oh The Biomes We've Gone (toggles, three region weights), Regions Unexplored (groups, weights, climate placements), with TerraBlender and Lithostitched placing them; the two libraries coexist in every documented combination.[^tb] BetterNether and BetterEnd were installed but disabled and a few versions behind at the time; the author re-enabled them on 2026-10-29 at current versions, with BCLib, WorldWeaver and WunderLib reinstalled (their Mod concepts list every biome, structure and config switch).
- **WorldWeaver** (needed by BetterNether and BetterEnd) has open issues on NeoForge 1.21.1: other mods' biomes appearing in the Nether, BOP toggles ignored, a crash with Biolith and TerraBlender. Its maintainer calls Tectonic unsupported.[^wover] In this pack BetterNether, BetterEnd, WorldWeaver, Lithostitched and Regions Unexplored have run together on NeoForge 1.21.1 since 2026-10-29 (the author took Nether and End biome shots in game on 2026-10-30); Tectonic was never added (the author, 2026-11-19).
- **Terrain shapers compete**: Tectonic, Lithosphere, Larion, Hydrological and Terralith each own the terrain; pick at most one. Tectonic is very active, configurable in game (height, scales, caves, rivers) and documents compatibility with BOP, BWG and RU.[^tectonic] No performance numbers found for any of them.
- **Nether conflicts:** Incendium can't run with Amplified Nether (installed); Abyssaline Nether is exclusive by its author's word.
- **End conflicts:** Nullscape works only alongside BetterEnd; Stellarity, The Beyond and Astrological each take over End terrain; Unusual End and BetterEnd layer best. Enderscape has no current NeoForge 1.21.1 build.
- **Dynamic Trees addons** exist for BOP, BWG (beta), RU, Nature's Spirit, Terralith, BetterEnd and BetterNether, not for the smaller mods.
- **Orphan config:** `minecraft/config/biome_replacer.properties` did nothing, as Biome Replacer isn't installed; removed 2026-11-04 ([0012](/decisions/0012-disabling-biomes.md)).

**Tuning (2026-11-05):** how finely each level can be changed, what each tool does and which order to work in are in [How far worldgen can be tuned](/proposals/worldgen-tuning.md), awaiting the author's verdict. In a BetterX world the overworld is still `minecraft:noise` with `minecraft:overworld` settings; only the Nether and End use `wover:betterx`.

# Shortlists to test

- **Overworld:**
  1. BOP, BWG and RU trimmed to fae biomes (mystic grove, ominous woods, glowing grotto, moor and bog; enchanted tangle, forgotten forest, weeping witch forest, pale bog; alpha grove, fen, wisteria grove, willow forest, bioshroom caves, and similar), plus Wetland Whimsy for bogs and Tectonic for terrain. The pool's corrections and gaps are below.
  2. The same without Tectonic, or with Lithosphere, to measure the terrain cost.
  3. Terralith with Tectonic, to judge whether its real-world biomes dilute Faerie.
  4. Galosphere for crystal caves in any combination.
- **Nether:** BetterNether (updated libraries, BOP and RU Nether biomes off); Incendium Biomes Only with Gardens of the Dead and Pyrellium (Amplified Nether removed); Abyssaline Nether alone; Pyrellium with Gardens of the Dead and Amplified Nether (lowest conflict).
- **End:** BetterEnd trimmed to its eerie biomes; Unusual End with BOP's End biomes; Stellarity (check its 1.21.1 build); Nullscape with BetterEnd.

# The fae pool checked against the pack (2026-10-31)

The survey's overworld fae pool (its sections 3a and 9[^survey]) checked against what the installed mods register and generate, from the visualizer's biome export (`visualizer/public/data/biomes.json`), and grouped by kind.[^export]

**Corrections:**

- `regions_unexplored:glistering_meadow` is a Nether biome: RU 0.6.2 places it in place of soul sand valley (`can_replace: minecraft:soul_sand_valley`, weight 60, in `minecraft/config/regions_unexplored/common.json`). Out of the overworld pool; a candidate for the Unseelie Nether.
- `regions_unexplored:mauve_hills` is registered but generates nowhere: RU's `common.json` has no placement for it.
- `biomesoplenty:bog` and `biomesoplenty:auroral_garden` are off in BoP's `biome_toggles.json`; keeping them means switching them on (bog is a bog iron candidate).

**The pool as it stands** (37 overworld biomes): 16 dense forests, 11 wetlands, 3 snowy or icy (snowblossom grove, auroral garden, spires), 3 caves (glowing grotto, bioshroom caves, prismachasm), 2 open (temperate grove, origin valley), 1 jungle (fungal jungle), 1 ocean (hyacinth deeps); no beach, river, desert, savanna, badlands or mountain peak. By the biomes' real values (temperature and downfall in their definitions, 2026-11-04; the `c:is_*` climate tags are missing from 76 overworld biomes): 4 freezing, 5 cold, 22 temperate, 6 hot; 0 dry, 13 moderate, 24 wet.[^export]

**Gaps and overlaps, most important first:**

1. No coast: every shore falls back to vanilla beach and stony shore. Candidates: RU chalk cliffs, BoP dune beach or gravel beach.
2. Little open land: about three quarters is dense forest or wetland, which matters for factory space, travel and Dynamic Trees' cost. Candidates: vanilla meadow, flower forest, sunflower plains; RU flower fields, clover plains; BWG coconino meadow, amaranth grassland.
3. Nothing dry, and the 6 hot biomes are a jungle, two woods, a fen and two caves, so sand, red sand, terracotta, cactus and acacia come only from vanilla filler. A thematic frame Claude proposed: a golden summer band for the Seelie court against the snowy winter band of the Unseelie (BoP lush savanna, RU baobab savanna, or one desert).
4. Wetlands overlap (11, plus Wetland Whimsy if added): bog, pale bog, fen and muskeg; marsh, wetland, the two cypress biomes and white mangrove marshes. About five would cover it: one bog, fen, fungal fen, moor, one cypress swamp.
5. Five similar dark conifer forests (cika woods, black forest, weeping witch forest, skyris vale, ominous woods); keep the most distinct two or three.
6. No mountains: vanilla meadow and cherry grove are the fae-friendly mountain biomes.
7. Rivers undecided among three installed schemes: vanilla, Climate Rivers and RU's own rivers (cold, muddy, tropical).
8. Vanilla filler: TerraBlender fills every gap with vanilla biomes (vanilla region weight 6); the author's picks settled which vanilla biomes stay, and [0012](/decisions/0012-disabling-biomes.md) removes the rest.

The B-024 review page (`/biome-shots` in the visualizer) shows four in-game shots of each biome and records each one's pick or "disable" in `visualizer/biome-picks.json`.

# Test method

Fixed seed, fresh world per combination, same JVM arguments. Pregenerate the same radius with Chunky and compare its "Task finished" times; profile with spark during pregeneration; check `/locate biome` for each fae biome; record chunks per second per dimension, memory, tick time and log warnings, on a client and a dedicated server. [Chunky](/archive/mods-legacy/chunky.md) 1.4.23 and [spark](/archive/mods-legacy/spark.md) 1.10.124 are installed. The [test pack](/playbooks/test-pack.md) instances (B-007) would make the launches quick.

# Open questions

- Nether and End scope: settled for BetterNether and BetterEnd, which stay for their dimensions' worldgen only, with nothing else from them used and their machines and rituals to be disabled and hidden (the author, 2026-11-17 and 11-18; not done yet). Still open: the Nether's and End's wider role in the story (B-013, the F7 proposal awaiting a verdict).
- Which BetterNether and BetterEnd biomes and structures to keep (B-013)? Both have per-biome and per-structure toggles in their configs. Their items are settled: none are used (the author, 2026-11-17 and 11-18), and hiding them is still to do.
- Keep C2ME (installed). [Fast Noise](/archive/mods-legacy/zfastnoise.md) is installed (`zfastnoise` 1.0.13, added by the author by 2026-11-17) and Noisium is not; the WorldWeaver maintainer reports NeoForge crashes with Fast Noise, so watch for those: no crash report traces to it (the latest is of 2026-11-21; they name it only in their mod and data pack lists). Tectonic's cost is moot: it was turned down (2026-11-19).
- Fairy rings and glowing woods as datapack or Lithostitched features instead of more mods?
- Bog iron needs an ore feature in bog biomes: which bogs stay?

[^survey]: The full survey, with versions, dates and links per mod: [research file](../../reference/research/2026-10-24-biome-survey.md). Recheck versions before installing.
[^moddex]: moddex.gg listings and guidelines, 2026-10-23.
[^wover]: WorldWeaver New Dawn issues 7, 8, 13 and 15.
[^tectonic]: Tectonic wiki and Modrinth page (3.0.28 for NeoForge 1.21.1).
[^tb]: TerraBlender wiki; Lithostitched wiki.
[^export]: The visualizer's export of the game's biome registry (`dims` per biome: the dimensions whose biome source can place it) and `minecraft/config/regions_unexplored/common.json`, 2026-10-31; temperature and downfall from each biome's definition in `minecraft/local/visualizer/biomes/`, 2026-11-04.
