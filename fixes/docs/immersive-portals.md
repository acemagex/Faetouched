---
title: "Faetouched Fixes: Immersive Portals"
summary: "Eight fixes for Immersive Portals 6.0.7: beside Sodium 0.8, Flywheel, Entity Culling, BadOptimizations, Unium and Photon, and for mods told of a crossing."
kind: reference
status: active
updated: 2026-12-28
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/immersiveportals/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/immersiveportals/**
  - fixes/src/main/java/net/faetouched/fixes/core/MixinRemoval.java
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - knowledge/technical/mods/performance/immersive_portals.md
---

# Immersive Portals Fixes

Immersive Portals `6.0.7` is built for Sodium 0.6 and stops the game beside Sodium `0.8.15`. Six of these eight fixes are client-only, the far land and crossing fixes run on both sides, and every one is gated on `immersive_portals_core 6.0.7`, so nothing changes in a game without the mod.

**The common cause:** a portal draws the world several times in one frame, from different places and dimensions. Sodium, Flywheel, Entity Culling and BadOptimizations each keep one answer for the one view they expect.

## `immersive_portals_sodium`

- **Targets:** `sodium 0.8.15+mc1.21.1`.
- **Problem:** Two mixins of `imm_ptl_compat.mixins.json` (`MixinSodiumOcclusionCuller`, `MixinSodiumViewport`) aim at code Sodium 0.8 no longer has, and the game stops. Sodium 0.8 also caches draw commands per region, so a portal into the same dimension erases terrain from the portal and from the player's own view.
- **Fix:** `MixinRemoval` takes the two entries out of the config while Mixin selects configs; `OcclusionCullerMixin` and `ViewportMixin` replace them. `MultiDrawBatchMixin` and `DefaultChunkRendererMixin` rebuild a cached batch when another view's render list filled it (`ViewOwner`). The owner sits on the batch because Iris swaps batches for its shadow pass every frame.
- **Difference from the original:** Outside portal views Sodium's own cave culling stays on. `6.0.7` turns it off for the whole game. At one spot in a generated world the game draws 654 sections instead of 966 in the air, and 676 instead of 763 in a sealed room underground.

## `immersive_portals_nested`

- **Problem:** `6.0.7` blocks `LevelRenderer.allChanged` while a portal is drawn, also for a dimension created at that moment. A portal seen through a portal into a dimension not visited yet crashes (`getSectionRenderDispatcher()` is null).
- **Fix:** `WorldRenderInfo.isRendering()` answers false while a client world is being created.

## `immersive_portals_flywheel`

- **Targets:** `flywheel 1.0.6` (nested in Create `6.0.10`).
- **Problem:** Flywheel draws one level from one view, and takes machines off the ordinary draw list when a chunk is built. Create's moving parts are missing through portals.
- **Fix:** Views through portals use Create's ordinary renderers, machines stay listed, and Flywheel keeps the player's own view.

## `immersive_portals_culling`

- **Targets:** `entityculling 1.12.3`.
- **Problem:** Entity Culling judges each entity and block entity from the player's own eyes. What a wall hides from the player is missing through a portal too.
- **Fix:** What a portal view draws is marked visible with Entity Culling's own `setCulled(false)`, which lapses after one second. The two mixins have priority 500 to run ahead of its check.

## `immersive_portals_lightmap`

- **Targets:** `badoptimizations 3.0.1`.
- **Problem:** One static record (`CommonColorFactors`) says whether light or sky colour changed, and the first dimension to ask uses it up. Other dimensions keep their first value: a full-bright room, a dim overworld or a black sky.
- **Fix:** While several dimensions are loaded, and during and just after a portal view (`SharedColors`), the record always answers "changed", as the game does without BadOptimizations.
- **Limit:** Rain in the sky colour comes from the player's own dimension.

## `immersive_portals_photon`

- **Targets:** `photon 2.2.14`, `ldlib2 2.2.52`. **Keep Photon there:** with `2.2.15` (and LDLib2 `2.2.54.a`) this fix stands aside, and once it is let in, effects under shaders are gone as soon as a portal is in view (seen 2027-01-01; the mend is in [issue 700](https://github.com/acemagex/Faetouched/issues/700)).
- **Problem:** No Photon effect ever moves or shows. Photon hands them to the game as particles that name no world, and Immersive Portals moves and draws a particle only in its own.
- **Fix, world and place:** Immersive Portals is told the world Photon keeps for the effect. In a view through a portal it is also told where the effect is, since the box it asks stays at 0, 0, 0.
- **Fix, depth:** Immersive Portals gives the screen a stencil, and OpenGL refuses Photon's copies of a depth in another format: effects would show through walls, and its lights lose the picture. The copy now has the screen's format, whatever the graphics card. It is taken again after the portals, so an effect behind a portal stays hidden.
- **Fix, late layer:** Photon lays its effects over the finished view (`fx_composite_mode = "LATE"`) and wipes that layer once a frame. It is wiped after each portal's view too, or those effects would be laid down twice.
- **Fix, time:** Only the tick of the player's own world counts for Photon. Immersive Portals ticks particles once more for each other world near a portal, and Photon takes an effect that seems to miss ticks for gone.
- **A world that ends** while the game runs on takes its effects with it. Immersive Portals leaves its particles in the engine for good.
- **Tried** on 2026-12-28 in hidden clients, with and without the pack's shaders ([the scene](../../prototypes/portal-crossing/README.md)): effects show before the player, beside a portal and through it, and a wall or a portal hides them. Without the fix all is dark.
- **Limit under a shader pack:** a portal hides an effect in front of it; only its glow shows past the edge. Immersive Portals then lays portals over the finished picture and asks only the depth, which such an effect doesn't write.
- **Limits, from the code:** While a portal is in view, a screen effect of Photon's shows only inside it, and lights lose their glow and no longer light Photon's own particles. An effect in a world with no portal within 10 blocks of the player stands still. An effect across a portal's plane is not cut.

## `immersive_portals_far_land` (both sides)

- **Targets:** `unium 2.1`. Needs `distantPreviews = true` in `minecraft/config/unium-common.toml`; the pack keeps it `false` by the author's choice (2026-12-23), so there is no far land, with or without portals, and this fix changes nothing visible.
- **Problem:** Beside Immersive Portals the far land disappears in every world: only finished chunks show. Unium's hooks sit in the game's client chunk store, and `ImmPtlClientChunkMap` replaces it, so the client refuses far land. The server half fails too: Immersive Portals wraps chunk packets with their dimension, so Unium misses them or takes another dimension's chunks for the player's own.
- **Fix, client:** `FarLandChunkStoreMixin` gives the replacement store the same bookkeeping, for the player's own dimension only. Far land of a dimension is dropped when the player leaves it (`FarLandClient`).
- **Fix, server:** Unium sees the unwrapped packets of the player's dimension only (`FarLandServer`). Far land is sent tagged with its dimension, never over a real chunk the client already holds, and no farther than the player's own view distance. What the player leaves behind is taken back once a second.
- **Trees:** `unium_dt_preview` works with it unchanged.
- **Both sides need it:** on a server without this fix (or with it switched off), a client that has it receives far land that nothing takes back until the player changes world.
- **Limit:** Views into other dimensions show real chunks only. A portal within one dimension shares the store, so far land near the player may show through it.

## `immersive_portals_crossing_events` (both sides)

- **Problem:** Immersive Portals moves whoever walks through a portal itself (`ServerTeleportationManager`) and posts neither of NeoForge's events for a change of dimension. Mods that wait for them miss the crossing: Heddle, Stint and Trellis, KubeJS's stage sync, FTB Quests' dimension tasks, AStages' dimension locks and others. Advancements do count, since Immersive Portals fires those triggers.
- **Fix, after:** `PlayerChangedDimensionEvent` is posted once, at the very end of the teleport, when the player's level is the new one. From and to are noted at the move, so a listener that moves the player on changes neither.
- **Fix, before:** `EntityTravelToDimensionEvent`, which mods can refuse, is asked for players, mobs, items and empty vehicles. A refused player is put back by Immersive Portals' own check; anything else stays where it is.
- **Fix, ender pearls:** Immersive Portals adds a teleport of its own to a pearl that lands in another dimension than its thrower. Minecraft 1.21 already does that, so the addition only acted when the game's own change had been refused, and overruled the refusal. `MixinRemoval` takes it out.
- **Never twice:** Immersive Portals leaves `ServerPlayer.changeDimension` alone, so commands and ordinary changes post their own events and never pass through this code.
- **Tested in a client** (Immersive Portals without the pack's other mods, 2026-12-24, [the test](../../prototypes/portal-crossing/README.md)), fix off and on: on foot there and back and on a horse, nothing is posted without it and each event once with it. A command posts each once either way. A refused walker, rider, item and pearl thrower stay, at the same place on both sides, and a refused rider keeps the horse and can steer away. The pack's listeners were read, not run.
- **Limits:** The event before is not asked for a ridden vehicle, for the passengers of a mob, or for a teleport another mod starts through Immersive Portals' own code. A refused player who keeps walking is asked again, and Immersive Portals logs an error line each time.
- **Not mended:** Immersive Portals sends no respawn, difficulty, ability or effect packets at a crossing, since the client keeps the same player. No fault from that is known.

## What Stays Broken

- **A portal cannot show another save or another server.** Both sides must be dimensions of the world the player is in.
- **`Chunk loading failure` in the log** is a false alarm. Immersive Portals asks a chunk whether it is ticking, and C2ME answers "not loaded" until it starts that last step, though the chunk itself is there (a real load error is thrown elsewhere). In three flights over new land it came 437, 571 and 746 times: every chunk named had already loaded, and at the end of the last two runs all of those in view were loaded and all near the player ticking. Without C2ME it comes now and then as a world is entered (three times in each of two runs): the game too answers "not loaded" until it begins that step, as the mod's own source notes.
- **One `OpenGL Error1282` as a shader pack is switched on** is an old error found late. The welcome screen that the mod shows once per install asks for `immersive_portals:icon.png`, which its jar holds in the wrong place; Iris then binds a texture that isn't there (`<texture> is not a valid texture name`). OpenGL keeps an error until somebody asks, and the first to ask is the mod's own check before it draws portals under Iris. Read from the code and the logs of two runs, not tried without the screen.
- **Shader packs draw a whole extra view per portal.** Immersive Portals warns that Complementary may break; the views tested draw correctly.
- **A contraption or minecart halfway through a portal** may be drawn whole on both sides: Flywheel does not cut at the portal's plane. From source, not observed. Immersive Portals CE falls back to ordinary renderers there.

## Checked and Not Checked

- **In a scripted single-player client:** portals in one dimension, to the nether and nested to the End; walking through; a flat and a generated world; Complementary Reimagined `r5.6.1` on, off and toggled with portals loaded. Checked on an Nvidia card only; `6.0.7` picks another depth format on AMD and Intel.
- **Far land, in the same client at view distance 16:** new land, fast flight, crossing to the nether and back. Three seconds after coming back the client held 921 chunks, and 177 with the fix off. After two minutes at most 32 previews were left, all just past the edge of view. The first run, before the view distance rule, is not counted: 562 were left there. With Complementary the result is the same in one run; in another a server stall outlasted the crossing.
- **On a dedicated server:** the mod loads with the full pack. No player and no portal.
- **Not checked:** multiplayer (far land included), mirrors, scaled or rotating portals, moving contraptions, long sessions, and two repairs of Immersive Portals CE that are not adopted (block updates arriving while a section is first built, chunk events pending over a renderer reload).

## Cost

Mean frame time of 600 frames in a flat world, 1280×720 on an RTX 3060, in two runs. The times move a lot with whatever else the computer does, so read them as a rough size only:

| Scene | No portal in view | One portal in view |
|---|---|---|
| Shaders off | 0.86 and 0.95 ms | 1.54 and 1.80 ms |
| Complementary | 3.44 and 8.42 ms | 6.02 and 8.90 ms |

A portal seen through a portal with Complementary takes about 25 ms (one run).

Far land costs frame time while land is still generating, because more land is drawn. Mean of 600 frames in three parts of one flight, view distance 16. One run each, two for the rows with far land beside Immersive Portals:

| Game | Part 1 | Part 2 | Part 3 |
|---|---|---|---|
| Immersive Portals, far land on | 5.1 and 8.2 ms | 3.2 and 7.5 ms | 4.5 and 7.7 ms |
| Immersive Portals, far land off | 3.0 ms | 1.8 ms | 1.7 ms |
| No Immersive Portals, far land on | 3.6 ms | 3.3 ms | 2.4 ms |
| Complementary, far land on | 9.2 and 10.7 ms | 8.2 and 20.4 ms | 19.5 and 8.1 ms |
| Complementary, far land off | 6.9 ms | 6.4 ms | 5.8 ms |

Four earlier runs are left out because their flight differed (the player fell to the ground, or the server used a shorter view distance). They were slower and spread wider than the differences above: 7.7 to 155 ms with far land, 7.2 to 24 ms without it, 4.3 to 27 ms without Immersive Portals. Memory was not compared: with far land on, the game held 2.8 GB after a garbage collection with 690 previews loaded and 3.0 GB later with none, but no run with it off was measured.

**Server stalls:** the single-player server can stop for seconds while new land generates. Immersive Portals does not cause it: over the same seed and flight, far land off and shaders off, three runs with it had 6 to 9 stalls of a second or more (longest 2.9 to 3.8 s, 13 to 17 s in all) and three without it 9 to 23 (longest 3.7 to 8.2 s, 18 to 53 s in all). Another project's tests overlapped the start of one run without it (pair 2), but ended 69 s before its flight, so these flight figures stand; that run's world-start figure does not count. Most of the sampled waiting was the pack's own gas script asking for a chunk that was still generating ([Machines & Gear](../../knowledge/gameplay/gases/machines-and-gear.md)). With that wait removed, one run beside Immersive Portals had 2 stalls (longest 3.1 s, 5.5 s in all), both as the player arrived by teleport. Earlier runs with far land on had single stalls of up to 120 s with this fix and 23 s without Immersive Portals. During a stall far land left behind stays, and a portal does not let the player through.

## Remove When

The pack moves to a release or fork that supports Sodium 0.8, or drops Immersive Portals. A changed version of any target switches its fix off; without `immersive_portals_sodium` the game does not start beside Immersive Portals.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java). The Sodium and Flywheel approaches are adapted from Immersive Portals and Immersive Portals CE under the Apache License 2.0: [licence and notice](../src/main/resources/META-INF/licenses/immersive_portals.txt).
