---
title: "Faetouched Fixes: World Preview"
summary: "Four fixes that make World Preview's map the land its seed gives, keep a running world untouched by it, and shorten the wait."
kind: reference
status: active
updated: 2026-12-31
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/worldpreview/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/worldpreview/**
  - fixes/src/main/java/net/faetouched/fixes/fix/lithostitched/StandInSeed.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/lithostitched/**
  - prototypes/world-preview/**
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - fixes/docs/worldgen-and-c2me.md
---

# World Preview

World Preview draws a map of a seed before the world is made. For that it builds a server that never runs, the stand-in: `DummyMinecraftServer`, with a level of its own. It does so anew for each seed, dimension and change of a setting, with all of the game's data read again each time, so no two maps share anything of their registries.

## `world_preview_quiet_server` (both sides)

- **Targets:** `world_preview 1.3.1`, `terrablender 4.1.0.8`, `structurify 2.0.43`.
- **Problem:** the stand-in is announced as if it were a world: `ServerLifecycleHooks.handleServerAboutToStart` when it is made, `handleServerStopped` when it is put away. That makes it the game's current server, reads every mod's server settings anew and tells every mod. At the end all of it is taken away again. Beside a running world, the world then has no settings and is no longer the current server.
- **What the map needs of it is little:** TerraBlender lays out its regions there (`LevelUtils.initializeOnServerStart`), and Structurify learns the names of the structures (`StructurifyRegistryUpdater`).
- **Fix:** `StandIn.prepare` does these two for the stand-in alone, and neither announcement is made.
- **Left out on purpose:** NeoForge's own changes to biomes and structures. In this pack the first add plants, creatures and weather, which no map shows, and there are none of the second. A mod that moves biomes or structures by them would be missing on the map.

## `world_preview_own_land` (both sides)

- **Targets:** `world_preview 1.3.1`, `lithostitched 1.8.1`.
- **Problem, the land:** the pack's own biome pools reach the world through Lithostitched, which changes the land as an integrated or dedicated server starts. The stand-in is neither, so its map lacks them, for every seed. World Preview also takes the generator's source of biomes before anybody has changed it.
- **Problem, the seed:** Lithostitched keeps one seed for the whole game (`LithostitchedInternalHooks.WORLD_SEED`), and its cell functions read it with every sample. A map beside a running world would give that world another seed in the middle of its land.
- **Fix:** Lithostitched is called for the stand-in, at the same point as for a world (`LandMixin`), and the map asks the generator for its source each time (`BiomeSourceMixin`). While a stand-in is made, its thread knows its seed (`StandInSeed`): the game's one seed stays as it is, and each cell function built then keeps the stand-in's.
- **For whoever writes another reader of `WORLD_SEED`:** ask `StandInSeed.of(function, WORLD_SEED)`. The dormant OpenCL translator does; the parked `litho_cellular_cells` does not.

## `world_preview_running_world` (both sides)

- **Targets:** `world_preview 1.3.1`, `wover 21.0.37`, `betterend 21.0.44`. Immersive Portals is cared for where it is there (written against `6.0.7`).
- **Problem:** some mods take the server or level that was constructed last for the running one, with no announcement at all. Wover then writes the running world's settings into the stand-in's folder, BetterEnd forgets where the End's cave biomes lie, and Immersive Portals points at a server that never runs.
- **Fix:** while a world runs, `RunningWorld` notes these places before a stand-in is made and puts them back after. With no world running it does nothing: the maps of the Nether and the End ask these mods for the stand-in's data.
- **For as long as a stand-in is being made** (seconds) the places do hold the stand-in's. A mod that asks in that time gets it.
- **A map put away too early:** "Create New World" pressed while the map was still being read let a stand-in come up beside the new world, and it stayed for as long as that was played. `PutAwayMixin` drops the reading.

## `world_preview_one_reading` (both sides)

- **Targets:** `world_preview 1.3.1`.
- **Problem:** all of the game's data is read twice for each map. The first time is in the background. The second is for the stand-in's recipes, commands and functions, and the game's own thread waits for it, so the picture stands still.
- **Fix:** `OneReading` notes what the first reading gave (`ReadBeforeMixin`), and the stand-in takes that (`ReadOnceMixin`). It knows it by the registries of the land, which each reading makes anew. If they are others, World Preview reads as before.
- **Each seed still has a reading of its own.** Mods keep the seed inside those registries, so two seeds must not share them.

## The Word That the Map Is Right

With the first three fixes armed, Faetouched Fixes sends the mod `wicket` a message of NeoForge's (`InterModComms`, method `true_map`, the word `world_preview`). A mod that shows this map in a place of its own waits for that word, so an update of any of these mods takes the map away instead of showing a wrong one.

## What Stays

- **Beside a running world, maps of the Nether and the End are not safe.** BetterNether keeps its caves, paths and cities in static fields, and BetterEnd its islands (`TerrainGenerator.initNoise`). A map of the overworld touches none of them.
- **KubeJS runs all server scripts anew with each reading** of the data, as it does for the game's own screen for a new world.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), [prototypes/world-preview](../../prototypes/world-preview/README.md).
