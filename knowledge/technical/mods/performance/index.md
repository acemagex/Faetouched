---
title: Performance & Rendering Mods
summary: Chunk generation, rendering, shader, threading, and compatibility library mods (10 curated docs).
kind: router
status: active
updated: 2026-12-27
---

# Performance & Rendering Mods

Worldgen acceleration, client rendering/shaders, threading diagnostics, and core compatibility libraries. **Start with [What Makes the Pack Hitch](../../hitches.md)** for what costs smoothness and how to measure a change.

Research: [every performance mod for 1.21.1](../../../../reference/research/2026-12-24-performance-mods.md) and [Java memory and collectors](../../../../reference/research/2026-12-24-java-memory.md) (2026-12-24, proposals only), and [the collectors measured](../../../../reference/research/2026-12-25-java-memory-measured.md) (2026-12-25).

| Mod | Summary |
|---|---|
| [Azimuth API](azimuth.md) | Create addon API library that extends the capability and accessibility of Create's systems. |
| [Concurrent Chunk Management Engine](c2me.md) | A NeoForge mod that improves chunk loading and world generation performance (C2ME). |
| [Common Network](commonnetworking.md) | Library that unifies networking code across Forge and Fabric for other mods. |
| [Immersive Portals](immersive_portals.md) | See-through portals between dimensions (6.0.7); needs Faetouched Fixes 1.18.0, or 1.20.0 with far land. |
| [Iris](iris.md) | A shader pack loader compatible with most OptiFine shader packs. |
| [Lithium](lithium.md) | Free and open-source game-logic optimisation mod with many performance improvements. |
| [ModernFix](modernfix.md) | All-in-one mod that improves performance, reduces memory use and fixes many bugs. |
| [Sodium](sodium.md) | Rendering engine replacement that improves frame rates and reduces lag spikes. |
| [Structure Layout Optimizer](structure_layout_optimizer.md) | Speeds up vanilla jigsaw layout and the placing of big structure NBT pieces, meant to leave what generates unchanged. |
| [Unium](unium.md) | Chunk generation & world loading optimizer (2.1): runs as C2ME's companion in singleplayer; dedicated servers require -Dunium.leadOnServer=false. |

**Far land** beyond the view distance: [off, and how to bring it back](unium.md#far-land-both-ways-are-off).

## Settings Kept for Smoothness

The author's call, 2026-12-24. Each switches off work that nothing in the pack uses, or that costs more than it brings.

| Setting | What it saves | What is lost |
|---|---|---|
| `"backgroundProfiler": false` in [spark/config.json](../../../../minecraft/config/spark/config.json) | spark stops the whole game 100 times a second to take its picture of the server thread; on a busy computer each stop gets long. | The history from before a problem. `/spark profiler start` still works. |
| `cloudBlockPrecipitationDistance = 0` in [twilightforest-common.toml](../../../../minecraft/config/twilightforest-common.toml) and [-client.toml](../../../../minecraft/config/twilightforest-client.toml) | The search for Twilight Forest's own cloud blocks: around the camera twice a second, and up to 32 blocks upwards whenever the game asks whether it rains somewhere and it does not. | Rain and snow falling out of those blocks. Normal weather stays the game's own ([why](../mobs-and-combat/twilightforest.md#config)). |
| `"forceMobsToPickUp": false` in [immersive_melodies.json](../../../../minecraft/config/immersive_melodies.json) | For every creature on every tick, the question whether it may take an instrument from the ground, and for zombies, skeletons and piglins a search for dropped items. | They no longer go for dropped instruments. Some still appear with one. |
| `cacheRetentionTicks = 10000` in [incontrol-server.toml](../../../../minecraft/config/incontrol-server.toml) | In Control counts every creature every 10 ticks, for rules that count; the pack has no rules. | Nothing. **Back to 10 before writing a rule that counts.** |
| `mixin.perf.thread_priorities=false` in [modernfix-mixins.properties](../../../../minecraft/config/modernfix-mixins.properties) | ModernFix gives the server thread and Minecraft's workers a low rank. On a busy computer they then wait for a processor, and the average tick takes two to six times as long ([figures](../../../../reference/research/2026-12-24-spark-and-thread-ranks.md#modernfixs-switch-with-raised-helpers)). | The picture's right of way over the world. In three flights it brought no fewer late pictures. |

## Setting Kept So Land Arrives Whole

`mixin.perf.biome=false` in [zfastnoise.mixin.properties](../../../../minecraft/config/zfastnoise.mixin.properties). With it on, Fast Noise 1.0.13 stores a 16-high layer where nine or more biomes meet in a form the player's side can't read, and that piece of new land is lost. The disconnects of November 2026 on new land very likely had the same cause. Off, the game stores biomes itself, for at most 0.05 ms more per chunk. `mixin.perf.noise`, the faster terrain noise, stays on. Proof and numbers: [issue 381](https://github.com/acemagex/Faetouched/issues/381). Turn it on again only when a newer Fast Noise mends it.

## Setting Kept So the Sky Blends

`enable_sky_color_caching: false` in `minecraft/config/badoptimizations.txt` (BadOptimizations 3.0.1; the file is not in git, so set it by hand in a new copy). With it on, the mod keeps one sky colour as long as eight points around the camera, 8 to 12 blocks off, share it. A narrow biome strip between those points is missed: in bamboo between two Twilight Forest biomes the whole picture snapped from bright green to dark purple within one frame, at one step (seen by the author, 2026-12-25; read in the mod's code and in the saved biomes there). Off, the game blends the colour of all biomes nearby. The cost per frame is not measured.

**What every mod does each tick and frame:** [measured in seven places](../../../../reference/research/2026-12-25-what-each-mod-costs.md) (2026-12-25), and [read in their code](../../../../reference/research/2026-12-24-tick-and-frame-audit.md), with the twenty worst (2026-12-24).
