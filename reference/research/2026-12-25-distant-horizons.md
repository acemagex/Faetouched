# Distant Horizons 3.5.0 with the whole pack (2026-12-25)

Whether Distant Horizons (DH) can give the pack a far view without costing smoothness. Read, then measured with hidden clients and test servers on 25 and 26 December, on the mod set before the evening's pack update of the 25th (NeoForge 21.1.265, Iris 1.8.14-beta.1, Sodium 0.8.15, C2ME 0.4.0-alpha.0.124, Unium 2.1, Immersive Portals 6.0.7, Complementary Reimagined r5.6.1). Written by claude-code/claude-opus-5-6.

## In short

1. **It works with the pack**, shaders included since Fixes 1.28.0, and through portals. No far land is drawn through a portal; DH leaves it out on purpose.
2. **No setting makes flight over new land as smooth as without it.** With its own land making off, two threads and Unium's shortcuts kept (Fixes 1.30.0) it makes three quarters of the chunks at 33 blocks a second and five sixths at 45 ([the deciding flight](#the-deciding-flight-with-both-fixes)). With its defaults kept but land making off it was about half and three quarters.
3. **Over new land there is no far land ahead** unless DH makes it itself, which is what costs the most. It pays off over land already seen, or made beforehand while standing still.
4. **Far trees look right**, Dynamic Trees included, but for the Twilight biomes: where DH makes that land itself, trees are probably missing.
5. **If it stays: land making off, distance 128, two threads, its updater off** ([settings](#settings)).
6. **Taking it out again leaves only its own files behind**, as far as read ([below](#what-it-leaves-in-a-world)).

## Shaders

Seen: Iris tried five times to build the shaders, for the overworld and the Nether, and each time wrote `Failed to create shader rendering pipeline, disabling shaders!` with `dh_terrain: ... ParsingException: Unexpected end of file!`. The game went on without shaders.

The trace leads through `DHTerrainTransformer.handler$can000$chunksfadein$modifyTransform`. Read in the class `DHTerrainTransformerMixin` of `chunksfadein-neoforge-3.0.30-1.21.jar`: it adds pieces of code to the far-land shader without asking whether the mod is on, while the code that writes those pieces (`FadeShader`) does ask. The pack has `mod-enabled = false` in `chunksfadein.properties`, so a piece comes out empty, and Iris' reader fails on an empty piece.

- **Mend:** Faetouched Fixes 1.28.0 (`chunksfadein_far_land_shaders`): the shaders run beside DH in every later client. Taking the jar out was never tried.
- Iris issue 3346 (shaders fail beside DH 3.3.0) is another fault, reported as mended in DH 3.3.1. Issue 3352 (the first shader build of a session doesn't know that DH is there, until R is pressed) was reported for Minecraft 1.21.11 and is still to be looked for here.

## Settings

| Setting | Value | Why |
|---|---|---|
| `generatorPlan` | `"DISABLED"` (default `"SURFACE_THEN_CHUNKS"`) | Far land appears only where somebody has been. Generation is what competes with C2ME and Unium |
| `lodChunkRenderDistanceRadius` | `128` (default 256) | Drawn at 6.7 ms a picture; 256 took 7.6 ms ([measured](#flown-over-the-far-land-that-was-made)) |
| `enableAutoUpdater` | `false` (default true) | Mod versions are the pack's business |
| `chunkGeneratorMode` | leave `"FEATURES"`, never `"INTERNAL_SERVER"` | That mode has the server make and save real chunks |
| `numberOfThreads` | `2` (default 8 here) | Fewer hitches; only obeyed with Fixes 1.30.0, see below |

- **An older settings file is thrown away.** 3.5.0 writes `_version = 6` and deletes a file with a lower number ("currently there is no config updater... so resetting config", `ConfigFileHandler`). The pack's file of October has 5, so the first start runs with the defaults: far generation and updater on. Seen in the client.
- **The thread setting is overruled.** With Chunky and C2ME both installed, DH sets its threads to at least half the processors and to C2ME's number, always running (`AbstractModInitializer`). Seen: "Found [7] C2ME threads", "Set DH thread count to: [8]". Without Chunky the player's own number would count.
- DH warns in chat and log about G1 and recommends ZGC. Our measurements reject ZGC ([Java's memory clearing](2026-12-25-java-memory-measured.md)). `showGarbageCollectorWarning = false` hides it.
- It also warns about Alex's Caves ("You may have to change Alex's config for DH to render") and Chunky. Neither was looked into.

## What it leaves in a world

- One `DistantHorizons.sqlite` for each dimension, in that dimension's `data` folder (`ServerLevelWrapper.getMcSaveFolder`). After four minutes with generation on: 11.9 MB for the overworld, 11.3 MB for the Nether, 61 KB each for the End and the Twilight Forest. Its settings file stays too.
- It registers no blocks, items, saved data, attachments or game rules. `FEATURES` builds its land in chunks of its own (`DhLitWorldGenRegion`), which are not saved.
- **Not checked:** a world opened after the mod was removed, and whether another mod's world generation writes to the real world while DH runs it on its own threads. With generation off that path doesn't run.

## Portals

- Merge request 85 ("Add immersive portals support") was closed, not merged. DH has a small answer of its own: `MixinImmersivePortalsRenderStates` keeps the player's real world and camera, and `AbstractImmersivePortalsAccessor` stops far land from being drawn while a portal's view is drawn.
- So land of the wrong dimension is not expected, and far land through a portal is not possible. Seen in the log: "Immersive Portals detected: some DH features will be disabled or may only partially function."
- **Seen** (hidden client `far-look`, 2026-12-26 05:49 to 05:53, Fixes 1.28.0, a Nether portal walked through both ways): the shaders came on, went off and came on again; Iris wrote twice "Unexpected; somehow the Opaque + Translucent pass ran with shaders on", and nothing was seen of it. No land of the wrong dimension was drawn. Through the portal from the Nether there is only sky where the far land should be; one second after stepping back it is there.
- Without shaders the Nether seen through the portal is little more than fog, while inside it the view is clear. Whether that comes from DH is unknown: there was no such picture without it.
- The run also had Immersive Portals' own errors in the Nether ("Chunk loading failure", "Reset the client stable timer"). They come without DH too: the author's own log from before it has 134 lines of "Chunk loading failure".

## World generation

- **Unium:** "Distant Horizons is installed: C2ME keeps the chunk scheduling, Unium only adds its fixes" (seen). What single player loses by that, whatever DH's own settings are: the climate memory (a surface biome lookup took 48.0 µs without it and 13.5 to 14.3 µs with it, 2026-12-16) and some 45 small shortcuts. It does **not** lose loading ahead (`prefetch`), which never runs beside C2ME, nor anything for Elytra and wings: Unium's wait-free flight is only for creative and spectator flying (`FlightZone.qualifies`). An older Unium with 21 of the shortcuts [showed no measurable gain](../../knowledge/archive/v1-snapshots/mods/unium.md) in single player. Unium 2.1 has no switch to keep them beside DH (2.0 had `-Dunium.distantHorizonsMode`). Not measured.
- **C2ME:** DH's quick surface generator can't use C2ME's compiled land formulas (`ClassCastException: DhCachedFunction cannot be cast to IFastCacheLike`). It catches this and says "falling back to slower uncached version". Seen once at the start of the overworld.
- **Twilight Forest:** `UndergroundPlantFeature` fails on a DH thread, logged once in each of the three runs of 2026-12-26 that made land: it looks for the nearest landmark in a neighbouring chunk that DH does not have. DH writes this down only once per start, so the log does not say how many chunks are hit. As read, the rest of that chunk's features are skipped, and the roots (`plant_roots`, `torch_berries`) come two steps before plants and trees. So far land that DH makes itself in the 11 overworld Twilight biomes with these roots (such as `dark_forest`, `enchanted_forest`, `swamp`) probably stays without trees in many chunks, until the real chunk has been loaded. Not looked at in a picture. With land making off it can't happen. The pack's hidden client with the author's settings logged it too (2026-12-26 05:44).
- **Structurify:** C2ME issue 609 is about `/locate` beside DH: its overlap check makes the threads wait for each other. Slow, not stuck; closed as not C2ME's.
- DH stops generating while the camera moves fast, while the chunk builder's queue is over 1,000, and while the server is behind.
- **Trees, as read:** DH asks for a block's shift only at one fixed place, so our leaning trees should stand upright far off. Dynamic Trees' own features should run in `FEATURES`. Seen since: [trees, far against near](#trees-far-against-near).

## At flying speed, as read

| How | Blocks a second, level or nearly |
|---|---|
| Hang glider | about 13 |
| Creative, sprinting | 21.6 |
| Icarus' wings, height held (looking 5 degrees up) | 26 |
| Rockets | 33 |
| Icarus' wings, looking straight ahead (sinks 2.7) | 40 |
| Icarus' wings, diving at 20 to 40 degrees | 49 to 55 |

Worked out from the game's gliding formula with each mod's push, not measured.

- **DH stops making far land above 20 blocks a second** (`pauseIfMovingQuickly`, `ThreadPoolUtil.cameraMovingFast`), and stops passing on changes too. So at every real flying speed it makes nothing new, and the far edge of what exists comes nearer. The work comes back on landing.
- What can cost while flying is therefore: drawing the far land, building its pieces anew as the player moves, reading them from the database, turning each new real chunk into far land, and what Unium no longer does.
- **Settings that bear on that:** distance, horizontal and vertical quality, generation on or off, and how far the second, dear pass of generation reaches (`surfaceRegenMaxDistancePercent`). The graphics card pays for transparency, ambient occlusion and block models.
- Distance, quality and generation can be changed while the game runs, through DH's programming interface (`DhApi.Delayed.configs`).

- **Threads:** with Chunky and C2ME there, DH sets its thread count to C2ME's (8 here) and `threadRunTimeRatio` to 1.0 at every start (`AbstractModInitializer`), whatever the file says. `threadPriority` stays the file's: 5 by default, one above C2ME's 4, so far land goes before real land. Windows has one step for 3 and 4, so giving way to C2ME takes 2. It needs a restart.

## Flown: with and without

Hidden client, shaders on, view 16, one glide at height 230: new land westwards at 33 and 45 blocks a second, back over it, standing. DH at distance 128 with generation off. Two flights without DH, one with it (2026-12-25, 19:39, 20:21 and 20:29). The two without lie close together.

| | Without DH (two flights) | With DH |
|---|---|---|
| Middle picture standing | 8.1, 8.1 ms | 12.4 ms |
| New land at 33: middle picture | 7.8, 7.8 ms | 10.0 ms |
| New land at 33: 60 Hz refreshes without a new picture, a minute | 24, 26 | 92 (one picture of 690 ms, EMI's list being built, is part of it) |
| New land at 45: the same | 29, 31 | 24 |
| Back at 45: the same | 29, 31 | 39 |
| Back at 33: the same | 39, 32 | 72 |
| New land made at 33, chunks a second | 39, 36 | 20 |
| New land made at 45 | 50, 48 | 36 |
| Processors in use at 33, standing at the end | 9.7 to 14.5, 3.7 | 15.3 to 15.6, 11.0 |
| Java memory in use at the end, after a collection | 3.4, 3.3 GB | 4.0 GB |

- **Real land falls behind.** The client's own land reached 96 blocks ahead over new land without DH and 32 to 48 with it (middle of the seconds). On the way back at 45 it was drawn 224 blocks ahead without DH; with it the nearest land was mostly not drawn yet. The player also met the edge of the land and was held there: 1,811 blocks instead of 2,207 in the same 72 seconds.
- **Far land as stored:** 0 blocks ahead over new land at both speeds, 2,272 on the way back.
- **Two more flights (2026-12-26, 03:28 and 03:37): without DH and Unium, and with DH held to two threads.** The computer was not quiet: other programs, Windows' virus scanner, Edge and the Claude app first among them, took 35 to 48% of the processor in the first and 23 to 29% in the second (10 to 20% in the earlier flights), so their chunks a second are too low to set beside the others. What a chunk costs the workers is a fairer measure (chunks a second divided by C2ME's processors in use, at 33 and at 45 blocks a second):

| Flight | Chunks a second | C2ME's processors | Chunks per processor-second |
|---|---|---|---|
| Without DH, with Unium (two) | 39, 36 / 50, 48 | 5.9, 5.7 / 6.5, 6.3 | 6.6, 6.3 / 7.7, 7.6 |
| Without DH, without Unium | 16 / 23 | 3.3 / 4.3 | 4.7 / 5.3 |
| With DH, default | 20 / 36 | 4.1 / 5.9 | 4.9 / 6.1 |
| With DH, `threadPriority` 2 | 22 / 37 | 4.6 / 5.9 | 4.8 / 6.3 |
| With DH, two threads | 19 / 30 | 4.0 / 5.6 | 4.8 / 5.3 |

- **Why, most likely both:** at 33 blocks a second a chunk costs the workers about a third more beside DH, as much as with Unium taken out, which fits Unium's missing shortcuts (a full processor makes each worker slower too, so this is no proof). The rest is the time that DH's own threads and the drawing take from the workers. No DH setting changes the first part: even with all of the workers' time back, 4.8 times 5.9 is 28 chunks a second, not 36 to 39.
- **Two threads mend the hitches, not the land:** the longest picture over new land was 63 ms at 33 and 47 ms at 45 (119 to 206 ms without DH), with 25 and 12 missed 60 Hz refreshes a minute (24 to 31 without). Over known land it was not better: 44 and 56 a minute (29 to 39 without). The file can't set this beside Chunky and C2ME; it needs a call to DH's API at every start.
- **What a mend for Unium would take** (read in 2.0.1's source and 2.1's classes, not built): `Companion.dhFixes` holds the choice, is empty until first asked, and `FixesMixinPlugin` could set it to false before Unium's own plugin asks: some 30 lines, a check of Unium's version, a test start and this flight again. Unium's author left the shortcuts out because DH's own land generation competed for the workers on another pack, which doesn't hold with generation off. The order in which the two plugins load is unread.
- The two first flights with DH had single pictures of 425 to 755 ms over new land. The longest is EMI building its list, once, some minutes after joining; the flight without DH and Unium had the same one (643 ms). It is not DH's doing.

## Far land made while standing still

Hidden client `far-fill`, 2026-12-26 03:55 to 04:06: distance 256, land making on ("surface, then chunks"), nine minutes in one place. Counted in DH's own database, by the step that each section carries:

| | Chunks | Stored per 4 by 4 chunks | When |
|---|---|---|---|
| Rough first pass (step -1) | 315,088, the rest of the square of 576 by 576 | 470 bytes | sections there within about three minutes |
| Finished land (step 9) | 16,672, about 65 chunks each way | 45.7 KB | 35 to 45 a second once the rough pass was over |

- At 40 a second the whole square takes over two hours, a distance of 128 about 20 minutes more, and all of it would take 1 GB of disk or more. The database held 130 MB at the end.
- **DH's own figures mislead:** the "44 chunks/sec" and "8 h" in its log are its mean time per chunk times its threads (`getEstimatedChunksPerSecond`), not a count.
- Smoothness while standing: middle picture 14 ms, the longest 727 ms once in the second stretch, 54 and 60 ms in the last two. Java memory after a collection: 3.8 GB.
- **What the picture shows beyond about 65 chunks is the rough pass**, trees included (`DhRoughFeatureGenerator`), so it proves nothing yet about how real trees look far off.
- One error and one warning, each logged once and caught by DH: Twilight Forest's `UndergroundPlantFeature` asks for a chunk that DH has not loaded, and Lithostitched's slope condition for one that is not there yet, upon which DH guesses the surface.

## Flown over the far land that was made

Hidden client `far-settings`, 2026-12-26 04:57 to 05:08, 33 blocks a second to and fro over the same 1,280 blocks, shaders on, view 16, land making off. **Only the second pass counts:** DH keeps far land in its own database and saves no chunks, so in the first pass the game still had to make the near land, and the flight outran it (the first "off" picture shows no ground at all). In the second pass the game's own land was drawn about 240 blocks ahead throughout. One stretch of 40 seconds each:

| | Middle picture | Pictures a second | Longest | Over 33 ms |
|---|---|---|---|---|
| Far land not drawn | 3.9 ms | 242 | 24 ms | 0 |
| 128, medium | 6.7 ms | 148 | 26 ms | 0 |
| 256, low | 6.2 ms | 163 | 29 ms | 0 |
| 256, medium | 7.6 ms | 129 | 55 ms | 1 |
| 256, high | 8.5 ms | 115 | 28 ms | 0 |

- **Drawing far land costs 2 to 5 ms a picture and no hitches.** Most of this far land was the rough pass; finished land holds far more and may cost more. The server stayed at 20 ticks a second.
- **The rough pass doesn't match the land:** the hills west of x -1,600 are bare snow and stone in it and a dense golden forest once the game has made them (pictures `west-d128` and `west-d256high`). Making far land for three minutes and switching it off is therefore no good choice.
- The one long picture of the run (557 ms, first pass) is EMI building its item list once, as in the flights above.

## Trees, far against near

Hidden client `far-trees`, 2026-12-26 05:16 to 05:27, shaders on, four forests, the game's own land cut off at 96 blocks. Each place was pictured as DH makes it (finished land only, `CHUNKS_ONLY`), with the real land, and as far land taken from the real land.

- **Dynamic Trees come out right:** kind, place, height and crown match block for block, in far land made by DH as in far land taken from real chunks. Leaves are paler and flatter, and flowers and small plants turn into specks of colour on the ground.
- **Some trunks take the colour of leaves** (a blue one under a purple crown, dark green ones), in both kinds of far land. Cause not looked into.
- **Leaning is not shown far off:** Pollard draws every tree with a small lean, while the blocks stand straight, and DH reads blocks. Far trees stand upright; in these pictures the difference can't be seen. Pollard was 0.5.0 here.
- **DH's own making leaves gaps:** in Terralith's jungle the giant stone arches are floating pieces, and in the rainforest some far trees are of other kinds than the real ones. Far land taken from the real chunks has them right, but for pieces not yet replaced 15 seconds later.

## Is the land the same with Unium's shortcuts kept

Test server, 2026-12-26, one seed, 2,401 chunks a run, two runs of each set-up: without DH, with DH as it is, and with DH and Fixes 1.30.0 (`unium_beside_dh`, two threads, land making off). 1,024 chunks compared block by block.

- **Two runs of the same set-up are never quite alike:** 2.2 to 2.4% of the blocks below 0 differ, 1.6 to 1.9% from 0 to 63 (mostly packed ice, deepslate, stone and tuff changing places), and about 10% of the chunks differ somewhere in their surface heights. Biomes are the same everywhere.
- **Kept against without DH** (all four pairs): 2.3% and 1.7 to 1.8%, about 10% of the chunks in surface heights, no biome. That is no more than the chance differences, so no change from the shortcuts was found. A change smaller than those would not show.
- **Chunks per processor-second:** 4.19 and 4.40 without DH, 3.36 and 3.62 with it, 3.80 and 3.85 with the shortcuts kept. They win back a bit under half of the loss.

## The deciding flight, with both fixes

Hidden clients `fly-kept` and `fly-out`, 2026-12-26 05:57 to 06:13, one after the other on a quiet computer, both with Fixes 1.30.0: DH with Unium's 22 shortcuts kept, two threads (seen on the client: "2 threads, as its settings say, instead of the 8 it chose"), distance 128, land making off, against no DH. Shaders on, view 16, the same glide. In brackets the two earlier flights without DH, by the same counting.

| | With DH and both fixes | Without DH |
|---|---|---|
| New chunks a second at 33 / 45 | 31 / 44 | 41 / 53 (39, 36 / 50, 48) |
| Chunks per C2ME processor-second at 33 / 45 | 6.0 / 6.9 | 6.8 / 8.0 (6.6, 6.3 / 7.7, 7.6) |
| 60 Hz refreshes missed a minute: new land at 33 / 45 | 45 / 36 | 13 / 35 (24, 26 / 29, 31) |
| The same back over known land at 45 / 33 | 33 / 40 | 4 / 8 (29, 31 / 39, 32) |
| Longest picture: new land at 33 / 45 | 386 / 115 ms | 157 / 206 ms (203, 119 / 206, 198) |
| Longest picture: known land at 45 / 33 | 112 / 113 ms | 45 / 54 ms |
| Middle picture over new land at 33 / 45 | 4.0 / 3.5 ms | 3.2 / 3.1 ms |
| Real land there ahead of the player at 33 / 45, middle | 64 / 80 blocks | 96 / 112 blocks |
| Real land drawn ahead, back at 45, middle | 128 blocks | 224 blocks |
| Processors in use at 33, standing | 15.0, 7.8 | 13.5, 4.7 |
| Java memory at the end, after a collection | 4.07 GB | 3.40 GB |

- **Not as smooth as without it.** The fixes bring new land from about half to three quarters of the speed at 33 (20 to 31 chunks a second) and from 36 to 44 at 45. What is left is DH's own work: its threads keep about 2 to 2.4 processors busy storing the land flown over, and the workers go short.
- **The longest pictures are not DH's in either flight:** JourneyMap writes its map to the disk in the drawing thread, 80 to 207 ms each time, with DH and without. The one of 386 ms is Sound Physics Remastered writing its own timings to the log.
- **Zombie Awareness stops the server.** `ZAUtil.spawnWaypoint` asks for a chunk that isn't made yet, and the server waits: 1,924 ms and 225 ms here, 189 ms in `fly-out`, 898 ms with DH's defaults, 488 ms at lower priority, 1,880 ms without DH and Unium. It comes without DH too, and was longest where new land came slowest. The pictures go on meanwhile; mobs and blocks stand still.
- One flight each, so a difference of a few missed refreshes means little. The chunks a second and per processor-second agree with the two earlier flights.

## Still to do

- A world opened after the mod is removed, a long session with it, and far land in other dimensions than the overworld and the Nether.
- Far land of the Twilight biomes in a picture; memory of the graphics card; the warnings about Alex's Caves and Chunky.
- Zombie Awareness' waits for chunks and JourneyMap's writing in the drawing thread: both hurt flight without DH too.

Scenes: `prototypes/performance/scenes/far-*.txt`.

## Sources

- DH 3.5.0's source (GitLab `distant-horizons-team`, tag 3.5.0, and its core), its changelog on Modrinth, merge request 85 and issue 1155. The discussion under the merge request couldn't be read.
- Iris issues 3346, 3352, 3480; ImmersivePortalsMod issue 1046; C2ME issue 609.
- Hidden client `far-prepare`, 2026-12-25 18:35 to 18:39, with DH's default settings. Jar SHA-1 `796018fcae060183766e11ae803f8064c722b9e3`, the same as Modrinth's.
