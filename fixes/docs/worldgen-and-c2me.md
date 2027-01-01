---
title: "Faetouched Fixes: Worldgen, Unium & C2ME Patches"
summary: "Worldgen performance, Unium Dynamic Trees previews, Structurify's height cache, Better Caves' floor, dormant C2ME OpenCL translators, and 2 parked worldgen fixes."
kind: reference
status: active
updated: 2026-12-31
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/c2me/**
  - fixes/src/main/java/net/faetouched/fixes/fix/lithostitched/**
  - fixes/src/main/java/net/faetouched/fixes/fix/minecraft/**
  - fixes/src/main/java/net/faetouched/fixes/fix/structurify/**
  - fixes/src/main/java/net/faetouched/fixes/fix/unium/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/bettercaves/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/worldpreview/**
depends_on:
  - fixes/docs/architecture.md
---

# Worldgen, Unium & C2ME Fixes

Covers the 6 active worldgen/preview fixes, 1 dormant OpenCL fix, and 2 parked fixes kept in `fixes/src/` outside `Fixes.ALL`. How Lithostitched's biome lookup asks for less memory is in [less-memory.md](less-memory.md).

## Active Fixes

### `litho_parameter_order` (both sides)

- **Targets:** `lithostitched 1.8.1`.
- **Problem:** `ParameterMap` stores climate parameters and density functions in a `HashMap` keyed by DFU `Either`s whose hash codes rely on per-launch identity hashes. When a density function hashes ahead of climate parameters, all 104 pool injectors evaluate expensive density functions before cheap climate rejections — causing per-launch chunkgen variance from `3.0` to `5.5` chunks/CPU-s.
- **Fix:** Constructor and `mapAll` mixins build a deterministic entry order: climate parameters first (`CONTINENTALNESS`, `EROSION`, `WEIRDNESS`, `HUMIDITY`, `TEMPERATURE`, `DEPTH`), then density functions in JSON insertion order. `@WrapOperation` supplies this order to `matches()`. Because `matches()` is a pure short-circuit AND over memoized values, outputs are mathematically identical.
- **Verification & gain:** `ParameterOrderTest` (20,000 random injectors), `731,220,896` headless verify checks with `0` mismatches (`-Dfaetouched.fixes.litho_parameter_order.verify=true` loads `ParameterMapVerifyMixin`). Headless benchmarks: **+41.7%** chunks/CPU-s without Unium (`5.05` vs `3.56`), **+72%** alongside Unium (`5.48` vs `3.19`, `61` vs `35` chunks/s wall clock), identical biomes.
- **Remove when:** Upstream Lithostitched orders `ParameterMap` deterministically.

### `unium_dt_preview` (both sides)

- **Targets:** `unium 2.1` and `2.0.1` + `dynamictrees 1.7.2` (both sides because single-player's integrated server builds distant previews).
- **Problem:** Unium's distant preview paints canopies from vanilla tree features (removed by Dynamic Trees) or 3 stock blobs on its own hash grid — placing trees in the wrong spots and `0.8`–`6.3` blocks short.
- **Fix (`BiomePreviewCanopyMixin` → `DtPreviewTrees` + `DiscSource` + `TreeShape`):**
  - **Spots (`DiscSource`):** Reads existing Dynamic Trees Poisson-disc layouts or lays out new chunks via Dynamic Trees' shared provider (below a `60,000`-chunk cap, never mutating saved/loaded chunks; saved/border chunks use a private copy). `-Dfaetouched.fixes.unium_dt_preview.share=false` forces private layouts everywhere.
  - **Whole crowns (`1.16.0`):** Computes all 9 chunks (`3×3`) uniformly and caches each tree's ground height and shape once (`DtPreviewTrees.Decided`) so crowns crossing chunk borders are never sliced in half (`0` cut trees vs `51–60` cut in `1.15.0`); trees overlapping loaded/decorated real chunks are omitted whole. `-Dfaetouched.fixes.unium_dt_preview.whole=false` reverts to `1.15.0` painting.
  - **Species & shapes (`TreeShape`):** Samples Dynamic Trees' biome selector (including pack-hosted trees) using deterministic `(worldSeed, spot)` randomness, traces the stored `JoCode`, applies branch-end rot, and paints plain logs + leaves. Fails back cleanly to Unium on unsupported dimensions or `-Dunium.previewTrees=false`.
- **How like the real ones they are, the author's measure:** the same mix of species and heights as the forest that grows there, not the same tree in the same place.
- **What it remembers:** decided trees and shapes last until the world is left or `/reload`, which refills Dynamic Trees' species and tree codes. Previews a player already has stay as they are until Unium builds them again.
- **After an error:** the log names it once and Unium paints its own crowns until the world is left or `/reload`. A `/reload` while previews are being built can cause that error itself; painting starts again when the reload is through.
- **Open, in Dynamic Trees:** `BiomeDatabase.getEntry` fills a biome's entry without a lock, so a second thread can read it half filled and find no tree there. World generation threads can meet it without this fix; previews ask from more threads. Shown with Dynamic Trees' own class, never seen to last in 20 rounds of 8 threads.
- **Commands & probes:** `/fttrees` prints live preview stats; `-Dfaetouched.fixes.unium_dt_preview.probe=true` enables `/fttrees parity <label> <biome> <x> <z> [inner]` (with `paint=unium` baseline switch).
- **Cost note:** Headless whole-crown painting averaged `8.4 ms`/preview chunk (`1.4 ms` with `whole=false`) on Unium's preview worker threads; in-game `1.15.0` ran `10.5–24.2 ms`/chunk near explored land (disk queue wait). Watch `/fttrees` timing in game on `1.16.0+`.
- **Remove when:** Unium supports Dynamic Trees natively.

### `structurify_height_cache` (both sides)

- **Targets:** `structurify 2.0.43`.
- **Problem:** `ChunkGeneratorHeightCache` remembers up to 16,384 terrain heights on each thread. Every entry's key holds the chunk being made, the generator and the random state, and compares them by identity, so it can only ever answer for that same chunk object, yet keeps the chunk in memory until 16,384 newer entries push it out. With C2ME's several workers one player lost gigabytes to it ([issue 98](https://github.com/Faboslav/structurify/issues/98): 10,110 finished chunks, 2.07 GB after 22 minutes). No setting of Structurify's turns the cache off.
- **Fix:** `HeightCacheMixin` sends the cache's private `get` and `put` to `WeakHeightCache`: the same size and the same order of forgetting, with the three objects held weakly. An entry whose chunk is gone matches nothing and keeps its place until it is pushed out, so every question gets the answer it got before, and the land is the same.
- **Tests:** `WeakHeightCacheTest` asks it and Structurify's own class the same 400,000 questions, past the size limit and with chunks finished on the way, and compares every answer; runs the mixin's own handlers; shows Structurify's keeping 100 chunks and this one none; and holds the mixin's two targets against the jar.
- **Seen in a log as:** `Applied` with `HeightCacheMixin`, only once a structure has asked for a height (the class loads then, on a generation thread). `armed` at the start says only that the version matched.
- **Measured on a server** (163 of the pack's jars, seed 4242, 900 chunks made, 2026-12-24), off and on: 266 and 41 unfinished chunk objects left, 7.3 MB less in memory (about 33 KB for each kept chunk, so roughly 8 MB for every 1,000 chunks made), and the same 3 structures piece by piece. Far less than in issue 98; the full pack and a long journey are not measured.
- **Remove when:** Structurify's cache lets chunks go (`structurifysOwnCacheKeepsEveryChunk` fails then).

### `world_preview_put_away` (both sides)

- **Targets:** `world_preview 1.3.1` beside `c2me 0.4.0-alpha.0.124+1.21.1`. Without C2ME a map closes by itself, but the second problem stays.
- **Problem:** World Preview makes the level that it draws a seed's map from on one thread and closes it on another (`WorkManager.cancel`). C2ME lets only the thread that made a level save its chunks: "Async update chunks". World Preview hands the error on, so the page for a new world can't be left once its map was drawn, and by a key or a click the error ends the game.
- **And:** for each map it makes two levels. The first is there only so that other mods notice a level being made, and is never closed. Mods note it then and let go only when a level closes, so each map left one behind with all of its data, about 200 MB in the whole pack.
- **Fix:** as `SampleUtils.close` begins, the level is handed over to the thread that closes it (`ClosingThreadMixin`, `ChunkThreadAccess`). The other thread has nothing more to do by then. The first level is remembered as it is made, and closed in the same place before the second.
- **Tests:** `node prototypes/wicket-title/run.js door page`: a client with both mods draws a map and leaves the page with Escape, twice; with the fix off the error must come. `run.js pack door maps` counts what stays after each of three maps.
- **Measured in the whole pack** (2027-01-01): no level is left after any of three maps, where three were before. What is in use grew by 282, 133 and 66 MB, so less each time. In a full list of the memory no level is reached from anywhere.
- **Remove when:** World Preview closes both levels, on the thread that made them.

### `world_preview_cooked_tags` (both sides)

- **Targets:** `world_preview 1.3.1` beside `lmft 1.1.1+1.21.9`.
- **Problem:** the server behind a drawn map allows no command that needs a right (level 0), so functions fail there, and tags that name them lack an entry (`minecraft:load` of No Villager Trades). Load My F***ing Tags keeps one mark for the whole game, which only `/reload` lifts. So from the first drawn map on, every world says in the chat that "some tags are a bit cooked", though its own are whole.
- **Fix:** the mark is put back as it was once that server has read its data (`CookedTagsMixin`, `CookedTagsAccess`). The log still names the functions that failed. A real world reads its tags itself and sets the mark as before, and so does the page for a new world.
- **Tests:** `node prototypes/wicket-title/run.js pack door`: the map is drawn between worlds, and the chat of those that follow must not hold the line.
- **Remove when:** World Preview gives that server its commands, or the tag mod asks anew for each world.

### `bettercaves_world_floor` (both sides)

- **Targets:** `bettercaves 1.21.1-NeoForge-3.1.7`.
- **Problem:** a chunk of new Twilight Forest land fails (`Error upgrading chunk ... to "minecraft:carvers"`, `IndexOutOfBoundsException: bitIndex < 0` in `CarvingMask.set`), and the server waits for it without end. Better Caves adds its caves to every biome of `#minecraft:is_overworld`. The pack puts twelve Twilight biomes into that tag, and the Twilight dimension uses the same biomes. Its floor is -32, while the caves reach down to -63 (`bottom_y`), and the carving mask counts from the floor. The dimension is closed, but a command or an old portal still leads there.
- **Fix:** `carveBlock` does nothing below the chunk's own floor. In the overworld (floor -64) nothing changes.
- **Remove when:** Better Caves stops at the dimension's floor itself.

## Dormant Fix (In `Fixes.ALL`, Target Disabled)

### `c2me_opencl_lithostitched` (both sides)

- **Targets:** `c2me`, `c2me_opts_dfc`, `c2me_opts_accel_opencl` (`0.4.0-alpha.0.124+1.21.1`) + `lithostitched 1.8.1`. Arms **only** when the pack's disabled C2ME OpenCL add-on is re-enabled (requires Java 25 and `openclAccel.allowIncompatibilityFallback = true` in `config/c2me.toml`).
- **Fix:** Registers OpenCL C translators for C2ME's reposition node (`shift`) and Lithostitched's `cellular` function into C2ME's MIT compiler (`OpenCLCGenData.REGISTRY` + `McToAstMixin`/`CellularFrontend` — never modifying the ARR add-on), plus a `ChunkMap` pre-world coverage check listing all untranslatable nodes in one report.
- **Why OpenCL stays disabled, first of all:** beside Structure Generation Improver the world hangs. No land near a structure can be made (`ClassCastException` in `OpenCLStructs`, "Error upgrading chunk", the author's game of 2026-12-18), and no fix of ours exists ([c2me.md](../../knowledge/technical/mods/performance/c2me.md)).
- **Exactness, the second reason:** The cellular translator matched Lithostitched bit-for-bit over `18,350,080` samples on RTX 3060 (`CellularOpenClTest` + `prototypes/c2me-opencl/`). However, full-world verify runs (`-Dfaetouched.fixes.c2me_opencl_lithostitched.verify=true`) found 1,064 of 2,834 chunks that differ from the processor's, all in the water, lava, air and stone of underground pools; the processor against itself differs in 43. About 270 of them come from Better Caves' liquid regions, which the card never runs, and 795 are left without those. The runs point at the add-on's own code for such pools, which is likely and not proven. CPU gain was ~`+10%` chunks/server-CPU-s.

## Parked Fixes (Kept in `fixes/src/`, Excluded from `Fixes.ALL`)

Neither of the two parked fixes is listed in `Fixes.ALL` or applied at runtime. Re-enabling one requires adding it back to `Fixes.ALL` and verifying against current target versions.

| Fix ID | Targets | Reason Parked |
|---|---|---|
| `litho_cellular_cells` | `lithostitched 1.8.1` | Lock-free 4,096-entry cache of `CellularDensityFunction` cell points. Exact (`55.2M` verify checks, `1.4M` unit samples, `0` mismatches), but gave no measurable gain on top of `litho_parameter_order` (author call, 2026-12-16). |
| `surface_stored_biomes` | `minecraft 1.21.1`, `lithostitched 1.8.1`, `biomeswevegone 2.6.3` (pack now on `2.6.4`) | Answers surface-step biome lookups from stored chunk biomes. **Not exact** in verify mode (`14` mismatches in `144,097` lookups: stored biome can differ from biome source). Status note in `prototypes/unium-bench/B-111-RESUME.md`. |

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), archived v1 audit [faetouched_fixes.md](../../knowledge/archive/fixes-v1/faetouched_fixes.md).
