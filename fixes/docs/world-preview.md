---
title: "Faetouched Fixes: World Preview"
summary: "Six fixes that make World Preview's map the land its seed gives, keep a running world untouched by it, and keep the page moving."
kind: reference
status: active
updated: 2027-01-01
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/worldpreview/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/worldpreview/**
  - fixes/src/main/java/net/faetouched/fixes/fix/lithostitched/StandInSeed.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/lithostitched/CellularSeedMixin.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/lithostitched/WorldSeedMixin.java
  - prototypes/world-preview/**
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - fixes/docs/worldgen-and-c2me.md
---

# World Preview

World Preview draws a map of a seed before the world is made. For that it builds a server that never runs, the stand-in: `DummyMinecraftServer`, with a level of its own. It does so anew for each seed, dimension and change of a setting, with all of the game's data read again each time, so no two maps share anything of their registries.

Two more, `world_preview_put_away` (a map can be closed beside C2ME) and `world_preview_cooked_tags`, stand with [what else is mended about world generation](worldgen-and-c2me.md).

## `world_preview_quiet_server` (both sides)

- **Targets:** `world_preview 1.3.1`, `terrablender 4.1.0.8`, `structurify 2.0.43`.
- **Problem:** the stand-in is announced as if it were a world: `ServerLifecycleHooks.handleServerAboutToStart` when it is made, `handleServerStopped` when it is put away. That makes it the game's current server, reads every mod's server settings anew and tells every mod. At the end all of it is taken away again. Beside a running world, the world then has no settings and is no longer the current server. AStages drops its data at the announced end, so the next reading fails: no second map can be drawn before there is a world.
- **What the map needs of it is little:** TerraBlender lays out its regions there (`LevelUtils.initializeOnServerStart`), and Structurify learns the names of the structures (`StructurifyRegistryUpdater`).
- **Fix:** `StandIn.prepare` does these two for the stand-in alone, and neither announcement is made.
- **The biomes of each structure are looked up at once** (`StandIn.settle`, the last step, after Lithostitched's changes). Structurify does that on first use, in a record of the registries that belongs to the running world again by then, and keeps the answer. A structure would otherwise match none of the map's biomes.
- **Left out on purpose:** NeoForge's own changes to biomes and structures. In this pack the first add plants, creatures and weather, which no map shows, and there are none of the second. A mod that moves biomes or structures by them would be missing on the map.

## `world_preview_own_land` (both sides)

- **Targets:** `world_preview 1.3.1`, `lithostitched 1.8.1`.
- **Problem, the land:** the pack's own biome pools reach the world through Lithostitched, which changes the land as an integrated or dedicated server starts. The stand-in is neither, so its map lacks them, for every seed. World Preview also takes the generator's source of biomes before anybody has changed it.
- **Problem, the seed:** Lithostitched keeps one seed for the whole game (`LithostitchedInternalHooks.WORLD_SEED`), and its cell functions read it with every sample. A map beside a running world would give that world another seed in the middle of its land.
- **Fix:** Lithostitched is called for the stand-in, at the same point as for a world (`LandMixin`), and the map asks the generator for its source each time (`BiomeSourceMixin`). While a stand-in is made, its thread knows its seed (`StandInSeed`): the game's one seed stays as it is, and each cell function built then keeps the stand-in's, as do later copies of it.
- **For whoever writes another reader of `WORLD_SEED`:** ask `StandInSeed.of(function, WORLD_SEED)`. The dormant OpenCL translator does; the parked `litho_cellular_cells` does not.

## `world_preview_running_world` (both sides)

- **Targets:** `world_preview 1.3.1`, `wover 21.0.37`, `betterend 21.0.44`. KubeJS, Attribute Setter, Kiwi, LDLib2, Structurify and Immersive Portals are cared for where they are there.
- **Problem:** some mods take the data that was read last, or the server or level that was constructed last, for the running world's, with no announcement at all. KubeJS's scripts then read and write items with the map's registries, Wover writes the running world's settings into the stand-in's folder, BetterEnd forgets where the End's cave biomes lie, and Immersive Portals points at a server that never runs.
- **Fix:** `RunningWorld` notes these places and puts them back, once around the reading of a map's data (`ReadingMixin`) and once around the making of its stand-in (`RunningWorldMixin`).
- **Two lists.** `READ` holds what each reading of all data writes. It is put back with no world running too, since the world made after the map plays on with it. `WORLD` holds the rest, and is put back only while a world runs: the next one sets these anew, and the maps of the Nether and the End ask Wover and BetterEnd for the stand-in's data.
- **Never over what is newer.** `AnyReadingMixin` counts the readings of the whole game (`WorldLoader.load`). If a world or a page for a new one began to read after the map did, the map's note of `READ` is old and stays unused. So is either list once the world that ran has ended.
- **While data is read or a stand-in is made** (seconds) the places do hold the map's. A mod that asks in that time gets it. Immersive Portals asks in every tick, so it has a fix of its own, below.
- **A map put away too early:** "Create New World" pressed while the map was still being read let a stand-in come up beside the new world, and it stayed for as long as that was played. `PutAwayMixin` drops the reading.

## `world_preview_portals_server` (both sides)

- **Targets:** `world_preview 1.3.1`, `immersive_portals_core 6.0.7`.
- **Problem:** Immersive Portals notes each server as it is constructed (`MiscGlobals.refMinecraftServer`) and asks that one for its overworld in every tick. The stand-in has none. It is noted about 2 seconds before it is done and the note is put back, so the next tick of a running world failed (`getOverWorldOnServer()` is null), and the world ended.
- **Fix:** `MiscHelper.getServer`, the one place that reads the note, gives back the last server that was no stand-in, as long as it runs (`PortalsServerMixin`). With no world running it gives back the stand-in as before.
- **Where it matters:** wherever a map is drawn beside a running world. Wicket closes a world that waits behind its door before any data is read for a new one.

## `world_preview_one_reading` (both sides)

- **Targets:** `world_preview 1.3.1`.
- **Problem:** all of the game's data is read twice for each map. The first time is in the background. The second is for the stand-in's recipes, commands and functions, and the game's own thread waits for it, so the picture stands still. KubeJS runs all server scripts each time the files are opened, so they run twice as well.
- **Fix:** `OneReading` keeps what the first reading gave, and the files open that it was read from (`ReadBeforeMixin`). The stand-in takes both (`ReadOnceMixin`). It knows them by the registries of the land, which each reading makes anew. If they are others, World Preview opens and reads as before. Files that no stand-in came for are closed with the next reading, or as soon as the map is put away. The stand-in closes its files at its own end, which World Preview never did.
- **Beside `world_preview_cooked_tags`:** both wrap the same call. The second reading allows its functions no command that needs a right (level 0), so they fail there and mark the tags as cooked. The first reads at level 2, as the game's own page does. Whichever of the two lies outside, the mark stays as it was.
- **Each seed still has a reading of its own.** Mods keep the seed inside those registries, so two seeds must not share them.

## `world_preview_no_standstill` (client)

- **Targets:** `world_preview 1.3.1`.
- **Problem:** in the whole pack a stand-in takes 1.3 to 1.8 s to make. World Preview makes it on a thread of its own, and then lets the game's thread wait for it (`CompletableFuture.get` in the middle of `PreviewContainer.updateSettings_real`). So the picture stands still once for each seed, and with it the castle in which Wicket shows the map.
- **Fix:** the method ends where it would begin to wait, and runs once more, from its beginning to its end, when the stand-in is made (`NoStandstillMixin`, `Preparation`). In this second run it keeps the stand-in, takes the colours of the first run, since the biomes are numbered by them, and makes nothing. What it does before the wait takes a few milliseconds.
- **Meanwhile the map's place says "Initializing preview...",** as it does while the data is read. The map comes no sooner than before.
- **Nothing is done side by side that came one after the other before.** The data of the next map is read only when the making is over, since mods keep what belongs to the data read last in fields of their own.
- **Whoever leaves while a stand-in is being made waits for the rest of it,** with a picture that stands still, as before this fix: with another tab, with Escape, with "Create New World" or with the map's own settings. All of them have World Preview put away what it has (`WorkManager.cancel`), and a making can't be stopped halfway (`PutAwayInTurnMixin`). That map isn't drawn any more.

## The Word That the Map Is Right

With the first three fixes armed, and beside C2ME `world_preview_put_away` as well, Faetouched Fixes sends the mod `wicket` a message of NeoForge's (`InterModComms`, method `true_map`). A mod that shows this map in a place of its own waits for that word, so an update of any of these mods takes the map away instead of showing a wrong one. The word isn't sent either, and the log has an error, when a mod that is there no longer has one of the fields that `RunningWorld` notes.

What is sent is a `BooleanSupplier`: whether data is being read for a map right now or its stand-in is being made, one that was put away meanwhile included. Whoever makes a world waits until it says no.

## What Stays

- **The data of the last map stays in memory** until the next world or map takes its place, about 80 MB in the whole pack: some mods keep the recipes that were read last in a field of their own (Kiwi, Attribute Setter, Mouse Tweaks, FancyMenu). The levels themselves are let go ([how](worldgen-and-c2me.md)).
- **Structures on a map are not always those of the world.** Of two seeds that were held against their worlds, one map shows a canyon of Alex's Caves that its world lacks. On a map of another seed than the running world's, many of that mod's structures are missing. The land is right in both cases, and a world gets the same structures whether maps were drawn before it or not. The cause isn't known. World Preview shows structures only with its setting `sampleStructures` on (off in this pack).
- **Maps of the Nether and the End are not those of the world,** not even before there is one: at most places the biome is another.
- **Beside a running world, maps of the Nether and the End are not safe.** BetterNether keeps its caves, paths and cities in static fields, and BetterEnd its islands (`TerrainGenerator.initNoise`). A map of the overworld touches none of them.
- **KubeJS runs all server scripts anew with each reading** of the data, as it does for the game's own screen for a new world. What a mod's own data listener keeps is likewise what the map's reading gave; it comes from the same files.
- **"Create New World" pressed on World Preview's own page during a reading** (the first seconds of a map) may leave Wover, LDLib2 and Structurify with the map's registries in that new world, until it is opened again. Nobody waits there for the word above.
- **With `world_preview_quiet_server` switched off** the end of a map is still told to every mod, and a running world loses its settings, whatever the other fixes put back.
- **Village pieces that mods add as a server starts** (Farmer's Delight, Beautify, Biomes We've Gone) are not in the stand-in. This pack switches those villages off in Structurify's settings.
- **World Preview's views of the noise stay empty** with its setting `storeNoiseSamples` on (off by default, and in this pack). They know only the game's own source of biomes, and the map asks Lithostitched's, as the world does.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), [prototypes/world-preview](../../prototypes/world-preview/README.md).
