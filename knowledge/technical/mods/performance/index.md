---
title: Performance & Rendering Mods
summary: Chunk generation, rendering, shader, threading, and compatibility library mods (10 curated docs).
kind: router
status: active
updated: 2026-12-24
---

# Performance & Rendering Mods

Worldgen acceleration, client rendering/shaders, threading diagnostics, and core compatibility libraries. **Start with [What Makes the Pack Hitch](../../hitches.md)** for what costs smoothness and how to measure a change.

Research: [every performance mod for 1.21.1](../../../../reference/research/2026-12-24-performance-mods.md) and [Java memory and collectors](../../../../reference/research/2026-12-24-java-memory.md) (2026-12-24, proposals only).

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

**What every mod does each tick and frame** (read, not measured), with the twenty worst: [the audit of 2026-12-24](../../../../reference/research/2026-12-24-tick-and-frame-audit.md).
