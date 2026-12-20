# The server's side: ticking, chunks, light, networking

What runs on the server (in single player, the hidden server inside the game): creatures, blocks, chunks, light. Read on 2026-12-17 by a researcher (Sonnet) through Modrinth's API (`/v2/project/<slug>/version` filtered to 1.21.1 and NeoForge), the projects' GitHub repositories and issue trackers, Async's jar and source, `minecraft/config/c2me.toml`, and `javap` on the installed game jar. **READ:** the page, API answer, code or config was read. **SAW:** a search result or a page's claim only. GitHub stopped answering issue searches partway (unauthenticated limit), so some trackers are unread and marked so. Nothing was tried in the game.

## In the pack now

| Mod | Version | What it does here |
|---|---|---|
| C2ME | 0.4.0-alpha.0.124 | Every setting in `c2me.toml` is `"default"` (READ): faster world generation (its compiler for the land's maths, aquifers, the End's biome cache), chunks saved and loaded off the server thread, its threads at below-normal priority, and a guard that crashes the game on unsafe use of the world's random source from another thread. **Its OpenCL module is in the jar but disabled.** Its own config notes that one setting (`optimizeStructureWeightSampler`) is incompatible with Twilight Forest 4.8.3345, and that C2ME turns it off for that reason |
| Lithium | 0.15.4 | Many small rewrites of the game's own code: collisions, creature AI pieces, block ticks, hoppers |
| ModernFix | 5.27.27 | Faster start, less memory; its big memory switch is off ([the client file](2-client.md)) |
| FerriteCore | 7.0.3 | Less memory for block states and models |
| ScalableLux | 0.3.0-alpha.0.8 | The light engine, with light updates on several threads if allowed |
| Structure Layout Optimizer | 1.0.13 | Faster placing of jigsaw structures |
| zfastnoise | 1.0.13 | Faster noise for world generation |
| AI Improvements | 0.5.3 | Cheaper goals for vanilla creatures |
| Clumps | 19.0.0.1 | Joins experience orbs |
| spark | 1.10.124 | **The profiler.** Says which mod and which method takes the tick's time |

**Checked, not in the pack:** Moonrise, Async, Starlight, Noisium, Saturn, Krypton, VMP, ServerCore, Neruina, Open Parties and Claims.

## What exists for NeoForge 1.21.1, and a verdict each

| Mod | What it does | 1.21.1 NeoForge build | Licence | Stability, by its own tracker | Clashes in this pack | Verdict |
|---|---|---|---|---|---|---|
| **Async** (AxalotLDev) | Ticks creatures on several cores at once (below) | 0.2.0 alpha, 2026-02 | GPL-3 | Its own page: "may lead to incorrect entity behavior and crashes". Open: freezes and deadlocks, three reports with Create, hangs with ScalableLux | Moonrise and Open Parties and Claims by its own list; ScalableLux hangs reported; Dynamic Trees and the suite untested | **Avoid** in the pack. A measured test on a copy, at most. READ |
| **Moonrise** (Tuinity) | Paper's chunk system, collisions and light, as a mod | Only a beta of 2025-10; its README says 1.21.1 is **not supported** | GPL-3 | Its maintainer on a Create crash: 1.21.1 isn't supported, and Ponder's code clashes with it; Create 6.0.6 crashed at load | **Replaces C2ME and ScalableLux** by its own README | **Avoid**. READ |
| ServerCore | Creatures far away tick less, villagers simplified, spawning and view distance tuned; by default changes nothing | 1.5.19, a release, 2026-06 | MIT | Stable releases; open: a block-update desync, a memory leak | None found with Create | **Try**, later, with its distance setting off; little gain alone in single player. READ |
| Neruina | When one creature or block crashes on its tick, it is frozen instead of the whole world. Safety, not speed | 3.3.5 | MIT | Unread | None known | **Try**, as a safety net. SAW |
| Let Me Despawn | Creatures that picked items up may despawn again, dropping them | 1.26.11.1; needs Almanac | LGPL-3 | 4 open issues, none crashes | None known | **Try**; a small change to play. READ |
| Packet Fixer | Raises limits on packet sizes | 3.3.1, on both sides | MIT | Unread | | **Leave** until a "packet too large" error. READ (page) |
| Noisium | Faster land generation | 2.3.0 (2024); its repository is archived | LGPL-3 | | Overlaps C2ME's compiler, probably (not tested) | **Leave**. READ |
| Krypton Reno | Leaner networking | 0.2.28.1, a release | LGPL-3 | 4 open, no crashes | | **Leave** for single player; try on the dedicated server. READ |
| VMP (unofficial NeoForge port) | Many players at once: chunk sending, tracking | 0.2.0 beta, alpha, no source | MIT | Unknown | | **Leave**; the Fabric original through Sinytra Connector: **avoid**. READ (API) |
| Sepals | Rewrites villager brains and nearby-creature sensing | 1.0.15 alpha | GPL-3 | Open crashes with Lithium | Lithium | **Avoid**. READ |
| NoTick, Does It Tick | Far creatures and blocks stop ticking, with lists | Yes | LGPL-3 | NoTick: none open | May freeze Create's machines and modded creatures | **Leave**, unless spark shows creatures' time is the problem. READ (pages) |
| Create Threaded Trains | Create's trains on their own thread | 1.0.0, 2025-11 | GPL-3 | 17 open, 10 crashes or freezes; its page warns about add-ons | Create Power Loader: an open deadlock report | **Avoid**. READ |
| HariMT | A fork of Async; its 1.21.1 NeoForge build "experimental" | 2.1.0 alpha | GPL-3 | Unread | Moonrise | **Avoid**. SAW |
| Alternate Current, Saturn, TT20, Tritium | Redstone dust; memory; timers bent to the tick rate (hides lag); an all-in-one | Yes | | | | **Leave**: no big redstone; ModernFix and FerriteCore cover memory; TT20 hides lag rather than cures it. READ or SAW |
| Starlight, Canary, Async Locator, LazyDFU, ThreadTweak, Carpet, Smooth Chunk Save | | **No 1.21.1 NeoForge build** (Starlight lives on inside Moonrise; Radium exists but Lithium has its own NeoForge build now) | | | | Nothing to install |

**C2ME's own open issues that touch this pack** (READ): a server-thread hang with Create Aeronautics (opened 2026-12-16), a hang when a chunk unloads inside a waiting chunk request, and a race in spawning preparation. None is a reason to remove it; they are what to look for if the game ever hangs.

**Path finding on other cores, as a mod: none found.** Async's patch (`PathFinderMixin`) only makes the game's path finder safe to call from its worker threads. Leaf and Petal, which do it properly, are server programs built on Paper, not mods, and cannot run NeoForge mods.

## What ticking creatures on several cores does to mods that assume one

How Async does it (READ, its source for 1.21.1):

- **Each tick's creatures are split into batches** that run on a pool of threads (about the number of the computer's cores divided by 1.6, one fewer in single player); the server thread helps, and then waits until every batch is done. So it is parallel inside the creatures' part of the tick, with a wall at its end.
- **Kept on the server thread:** players, arrows and other projectiles, anything carrying a player, creatures going through a portal, falling blocks, shulkers, boats; and by its settings TNT, dropped items and experience. **Modded creatures run in parallel by default** (`synchronizeUnannotatedModEntities = false`), unless a mod marks them.
- **To make the game's own data safe** it changes about 90 places: shared lists and maps become ones that several threads may use, locks are added, the game's random source is made safe, and pieces of Brain, goals and Lithium are patched.
- **What it cannot make safe: every other mod's code.** A mod's own lists and caches, its events fired from a creature's tick, its calls into the world: all assume one thread, and Async cannot see them. Its own tracker shows the result: races in maps, deadlocks, freezes, a worker waiting for a chunk only the server thread can give while the server thread waits for the worker.
- **For this pack:** the suite's own mods could be made safe for it (Instinct, Cantrip, Heddle's rules called from a creature's tick); the other 270 mods cannot be checked, and Create, Dynamic Trees (whose felling sets a shared static mode while it runs, READ in note 10's research), KubeJS and EntityJS scripts that run in creatures' ticks are exactly the kind of code that breaks. A crash once in hours of play, in a place no log explains, is the likely face of it.

## What the game already does off the server thread

READ with `javap` on the installed game jar, the names only: chunk work (`ChunkMap`'s world-generation queue and its sorter), light (`ThreadedLevelLightEngine`'s queue) and saving and loading chunks (`IOWorker`). Making new land runs on a shared pool of workers, and networking on its own threads (from the game's known shape, not read here). **Everything else stays on the one server thread:** creatures and block entities ticking, random and planned block ticks, spawning, path finding, and each dimension after the other. That is the part only Async or Moonrise touch, and neither is safe here today.

## Not read

Reddit, nexusmods and vorpx (unread); CurseForge pages; the issue trackers of Does It Tick, HariMT, Neruina and part of ServerCore's (GitHub's limit); MCMT's source and the Paper forks; Create 6.0.10 under Moonrise (the crash is inferred from 6.0.6); Async with Dynamic Trees (no data; a line in its changelog about synchronising Create has no match in its jar, unexplained); Sinytra Connector running Fabric server mods; whether Noisium overlaps C2ME and Unium.
