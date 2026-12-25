# What the mods do every tick and every frame

**Asked** for the night of 2026-12-24: go through the code of every enabled mod for work done every tick or every frame, and name the worst. **Read, not measured:** the verdicts and proposals come from code and settings. The performance session then looked for the first ten in its recordings; what it saw stands in a part of its own.

## The answer in short

- **spark's background profiler is the first thing to switch off.** It stops the whole game 100 times a second, and the recordings show those stops growing long on a busy computer.
- **No other mod stands out alone.** Of 283 enabled jars, 7 are marked heavy (expected to show in a recording), 27 are worth watching in one kind of scene, 152 do a little, 95 do nothing worth a word, and 2 were not read.
- **The dearest work belongs to features this pack does not use:** a loading screen mod that asks the same question for every picture on the HUD, a menu mod that hooks all drawing, a profiler that never sleeps, a search for clouds that are not there.
- **Most of it can be mended without changing play,** because the same answer is worked out again and again. A few settings are free.
- **Our own mods are quiet when idle.** Our own gas script has one regular burst (row 16).

## The twenty worst

spark stands first because of the recordings; the rest stand in the order I expected from the code. *Sure* is about what the code does; how much it costs stays open until it is recorded.

| # | Mod and place | What it does, in plain words | Proposal | Sure |
|---|---|---|---|---|
| 1 | **spark**, `JavaSampler.run` | Its background profiler takes a picture of the server thread 100 times a second for as long as a world is open. Each picture stops every thread of the game for a moment. | **Setting:** `"backgroundProfiler": false` in `config/spark/config.json`. `/spark profiler start` still works. Lost: the history that is already running when a problem starts. | high, and seen in recordings |
| 2 | **Smooth Loading Screen**, `juxtui.util.WidgetSkin.fullUiLoaded` | Before each picture of the HUD or a menu is drawn it goes through the whole list of mods to see whether another mod is there, and never remembers the answer. The reader counted about 45 pictures on a full HUD, each asking twice. | **Mend:** remember the answer. Or leave the mod out; it is only for looks. | high |
| 3 | **FancyMenu**, `MixinPoseStack` | Adds its own bookkeeping to every step of placing things on screen, for every part of every creature. Only Drippy Loading Screen needs the mod here. | **Mend:** skip it outside FancyMenu's own screens. Or leave both mods out. | high; the share of a frame is open |
| 4 | **Sound Physics Remastered**, `SoundPhysics.evaluateEnvironment` | Sends up to 48 rays with 8 bounces through the world for each new sound, on the sound thread. The next sound that starts waits for that thread, and the frame with it. The pack's numbers are above the mod's own. | **Setting:** 32 rays, 4 bounces, no ambient sounds. It changes the echoes, so listen first. | medium |
| 5 | **Alex's Caves**, `EntityMixin.ac_collide` | Replaces how every creature and item bumps into things, in every dimension, for the sake of its own moving metal blocks: one more search for each move, and Lithium's faster way is lost. | **Mend:** leave the game's own result alone while no such block is loaded. | high |
| 6 | **Zombie Awareness**, `ZAUtil.getSenseNearEntity` | Every 5 ticks each idle monster on its list gathers every entity within 64 blocks, then throws the list away 9 times out of 10. Zombies do it one time in three. Worst at night and in caves. | **Mend:** roll the chance first, and ask only for scents. Until then `tickRateAILoop` 5 to 20, which makes monsters slower to notice. | high |
| 7 | **Twilight Forest**, `CloudEvents.tickWeatherEffects` | Twice a second, in every dimension, looks through 21 x 21 columns around the camera for its own cloud blocks. All in one tick. | **Setting:** `cloudBlockPrecipitationDistance = 0` in `twilightforest-client.toml` and `twilightforest-common.toml`. Lost: rain falling out of cloud blocks. | high |
| 8 | **Fairy Lights**, `ClientEventHandler.collectFasteners` | Every frame walks every machine, chest and sign in the 25 to 36 chunks around the player to see whether you look at a string of lights, also when there is none. | **Mend:** return at once when no light is hung. | high |
| 9 | **BCLib**, `RecipeManagerMixin.bcl_sort` | Before each ordinary recipe search it tests every recipe of that kind, and unless two fit the game then searches again. Create's presses, mills, crushers and fans search this way. | **Mend:** let the game's own search answer first. It decides which of two fitting recipes wins, so that must stay as it is. | high; the cost grows with the base |
| 10 | **LambDynamicLights**, `LambDynLights.getLightmapWithDynamicLight` | While chunks are drawn anew, looks for a moving light near each block, behind one lock that all the workers share, even with no light in the world. | **Mend:** answer at once when there is no light. | medium |
| 11 | **YUNG's Cave Biomes**, `frosted_caves.AquiferMixin` | For new land, asks up to 315 times a chunk which biome is there, only to turn lava into water in Frosted Caves. Alex's Caves makes each such question dearer (`MultiNoiseBiomeSourceMixin`). | **Mend:** ask only where the fluid is lava. The land stays the same. | high |
| 12 | **Particle Rain**, `ParticleSpawner.tickBlockFX` | In rain, looks up the biome for each kind of particle before asking whether that kind belongs there at all: up to about 16,000 times a tick in open air. | **Mend:** ask the cheap question first. Nothing changes on screen. | high |
| 13 | **Create**, `FunnelBlockEntity.activateExtractor`, `ArmBlockEntity.searchForItem` | Funnels, chutes and arms at rest search their chests again every tick. Item vaults are remembered, chests are not. | **Nothing** in code; in big bases use vaults behind funnels. | medium |
| 14 | **Immersive Melodies**, `MobEntityMixin` | For every monster and animal on every tick, turns the name of its kind into text to see whether it may pick up instruments; zombies, skeletons and piglins then search for dropped items as well. | **Setting:** `forceMobsToPickUp = false` in `immersive_melodies.json`. Lost: monsters no longer go and take dropped instruments. | high |
| 15 | **Citadel**, `LevelMixin.citadel_guardEntityTick` | Fetches its saved data and marks it as changed once for every entity on every tick. | **Mend:** once a tick. The fix `citadel_tick_rate` does not cover this. | medium |
| 16 | **Our gas script**, `gasFanScanAround` in `faetouched_gases.js` | About every 5 seconds for each player, turns the name of every machine and chest in 13 x 13 chunks into text, looking for fans, all in one tick. | **Mend** in the script: compare the block itself, and spread the chunks over the 100 ticks. | high |
| 17 | **Iris**, `GraphTranslucencyRenderOrderManager.getRenderOrder` | Works out anew each frame in which order see-through layers are drawn, also with shaders off. Many different creatures in view is the bad case. | **Nothing** until a recording shows it. | medium |
| 18 | **Dynamic Trees**, `LevelPoissonDiscProvider.getPoissonDiscs` | Spaces the trees of new land behind one lock for each dimension, so the workers may queue there. | **Nothing** until a recording shows threads waiting. | medium |
| 19 | **Watut**, `RenderHelper.renderWithTooltipEnd` | Draws each newly opened screen a second time and waits for the graphics card to hand the picture back, also when playing alone. | **Setting:** `dontSendDetailedGUIInfo = true` in `watut-client.toml`. Lost: other players see no live picture of your screen. | high |
| 20 | **No Villager Trades**, `sinyo.nvt:20t` | Once a second writes out everything about every loaded villager to see whether it has trades. | **Mend:** clear the trades once at start and leave the pack out. | high |

**Just outside the twenty:** In Control counts every entity every 10 ticks although all the pack's rule files are empty (setting `cacheRetentionTicks = 10000` in `incontrol-server.toml`, back to 10 before writing a rule that counts); Creeper Overhaul's creepers look for things to fear even when their kind fears nothing; EMI sorts the craftable recipes at each change of the inventory with a screen open; AgriCraft draws each crop anew every frame, which only a large farm could show.

**Already known from recordings, so not ranked:** a thread of KubeJS's own web server asks for visitors in a loop that never sleeps and takes nearly one whole processor (measured 2026-12-23); JourneyMap writes map pictures on the drawing thread.

## Two faults found on the way

- **Oil Canister takes flight away,** `JetpackFlightHandler.handleServer`: on every tick, each survival player who does not wear its jetpack loses the permission to fly and gets a packet that says so. Any other item that gives survival flight through the game's own permission cannot work beside it. **Mend:** reset once, when the jetpack comes off. *Sure: high from the code, not tried in the game.*
- **AttributeSetter could hang a game,** `AttributeInstanceMixin.updateDependents`: when playing alone, the client and the server share one list that is not safe for two threads. No hang was seen. **Mend:** return early when nothing depends on the changed value. *Sure: medium.*

**Watch when a setting changes: Immersive Portals** ticks every chunk in view, whatever the simulation distance says. Nothing extra at view 8 with simulation 12; at view 16 it is 1,089 chunks instead of 625.

## What the recordings saw

From the performance session on 2026-12-24: 29 runs, creative flight, hidden window, HUD shown. Its recorder looks only while a frame (over about 30 ms) or a tick is late, so this shows who is there in late moments, **not what a normal frame costs**.

**spark: large.** Java's own log has exactly 100 stops a second in every phase after loading. Nearly all of a stop (96%) is waiting until every running thread has halted, so it grows with the threads that wait for a processor:

| Threads waiting for a processor | Share of time stopped | Longest stop |
|---|---|---|
| quiet computer | 0.5 to 2% (middle stop 0.12 ms) | 5 to 27 ms |
| 20 | 3 to 6% | |
| 27 to 32 (new land, busy computer) | 26 to 28% | 280 ms |
| 35 to 47 (Nether, midday) | 38 to 83% | 5.3 s |

In those busy runs 37 to 80% of the late frames' time lies inside such stops. **Not proven as the cause yet:** a full computer lengthens both. Runs with spark on and off in turns are queued.

| Row | Seen in late moments |
|---|---|
| 2 Smooth Loading Screen | Yes, small: 0.6% of the looks at the drawing thread, in all scenes, never most of a late frame |
| 3 FancyMenu | Yes, very small in the pose stack. On the server its structure search and packets fill 10 late ticks |
| 4 Sound Physics | Not tested: the test client is muted and no scene is noisy |
| 5 Alex's Caves | Yes, small: 1% of the looks at the server, fills 15 late ticks. The whole mod is 3.4% and fills 98, with its dinosaurs' own ticks |
| 6 Zombie Awareness | Yes, small: 0.4%, fills 8. Flying in creative, so survival may show more |
| 7 Twilight Forest | Yes, very small, and never a long tick of its own, so my guess of a regular hitch is not borne out |
| 8 Fairy Lights | Yes, very small; the test base is small |
| 9 BCLib | Not seen; no scene has a fan over items without a recipe |
| 10 LambDynamicLights | Very small on the drawing thread; the chunk builders are not recorded |

JourneyMap, unread here, is 2.3% of the looks at the drawing thread and fills 61 late frames, mostly writing map pictures. StreamsReflowing, also unread, is 1% at the server, besides 1.6 to 1.9 processors on its own threads over new land.

## Five proposals, in order

| # | Do this | Gain | Risk | Effort |
|---|---|---|---|---|
| 1 | **Four free settings:** rows 1, 7 and 14, and In Control's | 100 stops a second gone, a burst twice a second gone, less for each monster | None in ordinary play; clouds stop raining and monsters stop collecting instruments. spark's running history is gone when a problem starts | Minutes |
| 2 | **A frame batch in Faetouched Fixes:** rows 2, 3 and 8 | Every frame, most with the HUD on and many creatures or machines in view | Low; each keeps its answer | About a day with tests |
| 3 | **A server batch in Faetouched Fixes:** rows 5, 6, 9 and 15, with both faults above | Every tick, most at night, near farms and in Create bases; survival flight works | Low to medium; collisions and the choice between two recipes need care | Two days with tests |
| 4 | **Sound Physics' numbers:** row 4 | Fewer held frames when much sounds at once | Echoes change; the author's ear decides | Minutes, and a listen |
| 5 | **A new land batch in Faetouched Fixes:** rows 10, 11 and 12 | Flying over new land, and rain | Low; land and picture must stay identical, and a test can prove it | One to two days with tests |

**Switch spark off first, and record again after it:** its stops lie inside the other numbers. **Decided since by [the table of normal frames and ticks](2026-12-25-what-each-mod-costs.md) (2026-12-25):** of proposals 2 and 3 only row 2 is worth a mend. The rows of FancyMenu, Fairy Lights, Alex's Caves, Zombie Awareness, BCLib and Citadel are small in normal frames and ticks too. The two faults are worth mending in any case.

**Mods that do nothing here,** by their settings: Chunks Fade In (switched off), Reliable Remover (no rules), Item Obliterator (only the shipped example), Surveyor (no mod uses it). Leaving them out saves little; the author's choice.

## How to check each with a recorder

- **Rows 2, 3, 8:** stand still in a base with creatures in view, HUD shown and then hidden (F1). Look for `getAllMods`, `MixinPoseStack` handlers and `collectFasteners` on the drawing thread.
- **Row 4:** a noisy place. Look for the drawing thread waiting under `SoundEngine.play`.
- **Rows 5, 6, 14, 15:** the surface at night, then a monster farm. Look for `ac_collide`, `getSenseNearEntity`, `immersiveMelodies$injectBaseTick` and `citadel_guardEntityTick`.
- **Row 1:** start the game with `-Xlog:safepoint` and count the stops named ThreadDump, with the setting on and off.
- **Row 9:** a Create base with a processing fan and items lying in its stream that have no recipe. Look for `bcl_sort`.
- **Rows 7, 16:** stand still for a minute and look at single long ticks, not the average.
- **Rows 10, 11, 18:** fly over new land. Look for `getLightmapWithDynamicLight`, `getNoiseBiome` by caller, and threads waiting in `getPoissonDiscs`.
- **Row 12:** rain on open ground.
- **Neruina** appears in nearly every call stack because it wraps each tick. The time under it is not its own.

## How it was done, and what could not be checked

1. `tools/hot-paths.js` opened every enabled jar, nested ones too, listed what the game calls each tick, frame or chunk, and followed the calls from there ([how to use it](../../knowledge/guides/reading-mod-jars.md)).
2. Four readers went through the code of the 134 mods with something to read. I read our own mods and the small rest. I checked rows 2, 3, 5, 6, 7, 8, 9, 14 and 20 and the Oil Canister fault again in the installed jars, and the settings of rows 1, 4, 7 and 14.
3. The list below says how each mod was read: **code** (source or bytecode), or **scan** (only the tool's list, because it showed next to nothing).

- **Two mods were not read, because their licences forbid it:** StreamsReflowing and JourneyMap. A recording can still show what they cost.
- **No numbers on time from the reading.** Counts such as "16,000 a tick" are the most the code can do, not what it did.
- **The tool does not see** calls from one mod into another, reflection, or settings that switch code off. A mod marked "scan" could hide something there.
- **Some sources are of a neighbouring version;** where it mattered the installed jar was read.
- **Earlier work this builds on:** [the speed study](2026-12-17-speed/README.md) of the game's own ticking and drawing.

## Every mod

**heavy:** expected to show in a recording. **watch:** in one kind of scene. **small:** a little. **none:** nothing worth a word.

| Mod | Verdict | When | Read as | What it does then |
|---|---|---|---|---|
| Alexs Caves Neo | heavy | tick | code | A hook at the head of Entity.collide replaces the collision result for every entity in every dimension, although it only matters near the mod's own moving metal blocks: it searches for nearby entities twice, joins the lists into a new one and resolves steps itself, which also cuts out Lithium's later, lazier search. |
| FancyMenu | heavy | frame | code | It hooks pushPose, popPose, scale, mulPose and translate of the game's pose stack for all drawing, not only menus. |
| Smooth Loading Screen | heavy | frame | code | Before every interface sprite is drawn, its nested JuxtUI library asks whether the full JuxtUI mod is installed. |
| Sound Physics Remastered | heavy | now and then | code | For every sound that starts, it casts rays through the blocks around it on the sound thread: with this pack's settings up to 48 rays with 8 bounces each, 864 ray casts of up to 256 blocks, plus up to 9 blocking checks. |
| spark | heavy | now and then | code | The background profiler samples ALL the time, in singleplayer too. |
| The Twilight Forest | heavy | tick | code | Twice a second, in one client tick and in every dimension, it looks through 21 x 21 columns of 52 blocks around the camera for its own cloud blocks, up to about 45,900 block lookups in open air, so a regular small hitch can be expected. |
| Zombie Awareness | heavy | tick | code | Every 5 ticks each listed monster (22 types) that has no target and stands without a path lists ALL entities in a box reaching 64 blocks to every side, and only then rolls a 10 percent chance to use the list, so 9 of 10 lists are thrown away. |
| AgriCraft | watch | frame | code | Every crop is a block entity drawn anew each frame instead of being part of the chunk mesh, and each draw builds and parses the model names (sticks, plant, weeds) again. |
| AttributeSetter | watch | now and then | code | No steady cost; a risk of a hang, see the faults above. |
| BCLib | watch | tick | code | Before each ordinary recipe search it tests ALL recipes of that type, sorts the hits and keeps the answer only when two or more fit. |
| Better End | watch | tick | code | Every loaded vent, on client and server, looks for living entities in a column 25 blocks high (85 when active) every tick, and walks blocks when one is inside. |
| Chimes | watch | tick | code | Every wind chime searches, every tick and on both the server and the client, for phantoms in a box of 51 by 51 by 51 blocks around it, before it checks anything else. |
| Citadel | watch | tick | code | For every entity on every tick it asks its tick-rate tracker, which on the server builds a new factory, looks up its saved data and marks that data changed, then walks two normally empty lists. |
| Create | watch | tick | code | Every moving part ticks, cheaply. Funnels, chutes and arms at rest search their chests again every tick. |
| Create: Copycats+ | watch | chunk | code | Its hook on BlockState.canOcclude runs for every block of every mod, not only copycats: it compares the block's name and class and makes one callback object each time. |
| Create: Gas canisters | watch | tick | code | For every survival player who does NOT wear this mod's jetpack, the server runs its full reset every tick: gravity on, permission to fly off, flying off, and an abilities packet to that player, 20 a second each. |
| Create: Power Loader | watch | tick | code | Every train is walked each tick, but carriages without a loader stop at once. A carriage with a brass loader rebuilds its wanted set each tick (3 by 3 chunks around both bogey points) and compares it with the last one. |
| Creeper Overhaul | watch | tick | code | Each of the mod's creepers, about every second tick, collects all entities in a box grown by 6, 3 and 6 blocks around it to see if one is to be avoided, also when its kind fears nothing. |
| Dynamic Trees | watch | chunk | code | For each new chunk it lays out the tree spacing under one lock per dimension, comparing all discs of the 9 chunks around with each other and asking the biome source for every new disc inside that lock, so world generation threads queue behind each other there. |
| EMI | watch | frame | code | Only while a container screen is open. Twice a frame it works out which screen areas are taken, and it makes a stack object for each slot. |
| Fairy Lights | watch | frame | code | Every frame, fairy lights or not, it walks every block entity of the 25 to 36 chunks around the player and searches a box of 67 blocks for its fence knots, to see whether you look at a string of lights. |
| Immersive Melodies | watch | tick | code | For EVERY mob every tick, on both sides, it makes the mob type's name as text and looks it up in a list, to see if the kind may pick up instruments. |
| Immersive Portals for (Neo)Forge | watch | tick | code | It replaces the game's own player chunk loading, chunk tracking and creature tracking in every world, portal or not. |
| Iris | watch | frame | code | Even with shaders off, all entity and block-entity drawing goes through Iris's own buffer source, with a graph update and an ordered-map lookup for each layer asked for. |
| Just Enough Structures | watch | now and then | code | Next to nothing in steady play. After a change of mods it builds its loot list anew and EMI reloads on the drawing thread: about one second, once. |
| LambDynamicLights | watch | chunk | code | While chunk sections are built, Sodium's light lookup reaches this mod's hook for each block it lights that is not solid: the hook takes one shared read lock and looks through 27 neighbouring cells, even when no light source exists. |
| Lithostitched | watch | chunk | code | Every biome lookup while chunks are made goes through its injector biome source and parameter lists. It also lays out all vanilla-type jigsaw structures itself, with sorting and streams per piece. |
| Lode | watch | chunk | code | Plans and writes the ore veins of each new chunk on the server thread when it first loads. A chunk that already has its veins costs one lookup. |
| No Villager Trades | watch | every second | files | A data pack, no code. Once a second its function asks every loaded villager whether its saved data holds trades. |
| Oh The Biomes We've Gone | watch | chunk | code | For every new chunk, on the world worker, two extra steps ask the biome source for the biome of 256 columns and build new noise tables, only to find two rare biomes (crag gardens and basalt barrera). |
| Particle Rain | watch | tick | code | The game tries 1,334 random positions per client tick, and at each one in open air this mod loops over its particle kinds and looks up the biome again for every kind the weather allows (12 of its 16 in plain rain) before asking whether that kind belongs on blocks at all: up to about 16,000 biome lookups in one tick. |
| Structure Generation Improver | watch | chunk | code | Every new chunk looks through the structure starts of 17 x 17 = 289 chunks around it. |
| What Are They Up To (Watut) | watch | now and then | code | Each time a new screen other than chat is opened, it draws the whole screen a second time to an off-screen picture, blurs it twice and reads it back from the graphics card, which makes the drawing thread wait for the card. |
| YUNG's Cave Biomes | watch | chunk | code | Each time the game works out the fluid of an underground water cell, it asks the biome source for the biome there, only to turn lava into water in Frosted Caves. |
| AI Improvements | small | now and then | code | Runs a few type tests once when an entity joins and swaps in a look controller that uses a table for angles, which makes later ticks slightly cheaper. |
| Aileron | small | tick | code | For each gliding player it looks down up to 38 blocks every tick for a campfire. The hotbar drawing looks for the elytra three times a frame, going through the accessory slots. |
| Almanac | small | frame | code | Hooks ItemStack copy, split and comparison and Slot.getItem, but each call only reads one switch and returns, because its item fix is off in this pack. |
| Amendments | small | tick | code | Swimming tests for players at the water surface, and a check when a creature jumps in water. Cauldron and lantern work only when something touches them. |
| Anneal | small | tick | code | One small step for each station block. |
| Apothic Attributes | small | tick | code | Per entity per tick one check for stored damage data. |
| AppleSkin | small | tick | code | One type check per living entity per tick, two map lookups per player on the server and a packet when hunger values changed; its bars are drawn with the HUD each frame. |
| Astages | small | tick | code | The pack defines no stages or restrictions, so the loops over restrictions are empty and no file is touched each tick: a player's stages are read from disk once and then kept in a map. **Added by the performance session, 2026-12-24:** its hook into every block lookup (`LevelChunkSection.getBlockState`) asks on each call which thread group it is in, before it reads its own setting, so the check is paid with the feature off. One flight put the mod at about 1.3 of 9.5 ms a tick in a forest, an estimate from looks; a flight with and without the hook is still to come. |
| Athena | small | frame | scan | 1 entry point; the dearest is ModelBakery.lambda$bakeModels$6, with little behind it. |
| Azimuth API | small | block changed | scan | At each block change it looks whether a machine stood there. The pack has a page about this mod. |
| Bad Wither No Cookie Reloaded | small | now and then | code | For each sound that starts it copies its settings, builds a debug text even with debug off, and compares the sound with 6 names and a short list. |
| BadOptimizations | small | frame | scan | An optimiser: it skips work the game repeats. |
| BaguetteLib | small | now and then | code | At a real pickup it walks the player's inventory up to twice and sends two events. Nothing each tick was found. The source read is a slightly older commit than the jar. |
| Balm | small | tick | code | A library that passes events on. Tick listeners are only added when a mod asks for that kind of tick. |
| Beautify! | small | block | scan | 8 entry points; the dearest is Block.neighborChanged, with little behind it. |
| Better Biome Reblend | small | frame | scan | 3 entry points; the dearest is SodiumGameOptionPages.quality, with little behind it. |
| Better Combat | small | tick | code | While the local player holds a weapon with attack data, the client does one small entity search per tick to colour the crosshair. |
| Better Nether | small | chunk | code | Tree and bush features per placement in Nether biomes. Flying pigs look for food items within 16 blocks when the goal is checked, skulls look for the nearest player each tick. |
| BetterDays | small | tick | code | While it runs the clock it sends the time to each player every tick, where the game itself does so once a second. One tiny message. |
| Biomes O' Plenty | small | chunk | code | Only feature placements on world workers: splatters up to radius 7, walks of 16 by 16 columns, and webbing in a cube of radius 7 with neighbour tests. |
| Bookshelf | small | tick | code | One type test for each block a creature's path search classifies. The large entry only runs when data packs are loaded. |
| Caelus API | small | tick | scan | 5 entry points; the dearest is LocalPlayer.aiStep, with little behind it. |
| Cantrip | small | tick | code | Each tick one session lookup for each player and one map lookup for each dimension; the searches for creatures and rays run only for a cast, a bolt or a summon. |
| Clumps | small | tick | code | Uses the game's own orb search (every 20 ticks per orb) and lets all orbs join, so there are fewer orbs than without it. Each join rebuilds a small table of values. |
| Collective | small | tick | code | Map lookups and empty list tests per dimension and server tick, and an early return for creatures that join a world. |
| Comforts | small | frame | scan | 10 entry points; the dearest is BlockEntityRenderer.render, with little behind it. |
| Concurrent Chunk Management Engine | small | chunk | code | Chunk loading and generation run on its own worker threads by design; that is the mod's purpose, and new land costs worker time. |
| Connectivity Mod | small | chunk | scan | 4 entry points; the dearest is LevelChunk.replaceWithPacketData, with little behind it. |
| CorgiLib | small | tick | code | One look at an empty list for each ticking chunk. |
| CosmeticArmours | small | tick | code | 19 advancement checks run every tick for every player on both sides. Counted in the code: up to 66 searches of the whole inventory and about 110 worn-slot checks per player per tick. |
| Create Bits 'n' Bobs | small | frame | code | For each Create block entity drawn by the ordinary renderer it does one behaviour lookup per frame. |
| Create cobblestone | small | frame | code | Each generator in view draws its block four times as an item, plus the shaft, on every frame. Each generator also makes one new item stack a tick. |
| Create Deco | small | block | scan | 8 entry points; the dearest is Block.tick, with little behind it. |
| Create Diesel Generators | small | tick | code | A pumpjack hole checks the pipe below it once a second, engines compare a few numbers each tick, and fermenters and distillers look for recipes only when one starts or ends. |
| Create Heat JS | small | frame | scan | 2 entry points; the dearest is MixingCategory.draw, with little behind it. |
| Create Ore Excavation | small | tick | code | An idle machine checks its state about every 12 ticks and sends an update every 20. |
| Create: Better Belt | small | tick | scan | 6 entry points; the dearest is BeltConnectorHandler.tick, with little behind it. |
| Create: Mobile Packages | small | tick | code | Each bee port works out arrival times every tick by going through all requests and all bees of the dimension with several new lists, though only its screen shows them. |
| CreativeCore | small | now and then | code | One or two type checks before the game's own shape joins, item drawing and block lighting. Its tick and frame lists serve other CreativeCore mods, and none is installed. |
| Cupboard mod | small | tick | code | Compares the clock each tick and asks the file watcher once a second whether a config file changed. Each entity added to a world makes a lower-case copy of the thread's name. |
| Curios API | small | tick | code | The tick listener is called for every living creature on both sides, but only players have slots in this pack, so for any other creature it ends after one capability call and a map lookup. |
| Cut Through | small | frame | scan | One more look ray in some frames. |
| Do a Barrel Roll | small | tick | code | Two reads and a compare for each tracked entity each server tick, with a packet only when the roll changed; a few key and state checks per client tick. |
| Double Doors | small | tick | code | Its neighbour-update listener does NOT search an area for every block update: it checks whether the block is a pressure plate, button or lever and returns otherwise. |
| Dramatic Doors | small | tick | code | A mob with the open-door goal looks at two more blocks when it checks a door. The path type hook is mostly not reached because Lithium answers first, and the loot hook is one type check per block broken. |
| Dynamic Sound Culling | small | tick | scan | 4 entry points; the dearest is SoundEngine.tick, with little behind it. |
| Dynamic Trees - Oh The Biomes We've Gone | small | block tick | scan | As Dynamic Trees Plus, for its own caps. |
| Dynamic Trees for The Twilight Forest | small | tick | code | A core that is switched on works once every 20 ticks; the sorting core then asks for a block entity at each of 33 x 33 x 33 = 35,937 positions, all in one tick. |
| Dynamic Trees Plus | small | block tick | scan | A mushroom cap looks at the blocks around it when it is told to tick. |
| Easy Anvils | small | frame | scan | 6 entry points; the dearest is BlockEntityRenderer.render, with little behind it. |
| Easy Model Entities | small | frame | code | Draws its own entities (used by Easy NPC) and remembers up to 4096 worked-out states. |
| Easy NPC | small | tick | code | Each server tick it notes day and weather for every dimension in a new small record and runs a few counters and empty list tests. Everything else runs only for its own NPCs. |
| Easy NPC: Config UI | small | tick | scan | 65 entry points; the dearest is Item.inventoryTick, with little behind it. |
| EasyNPC x FTB Quests Compat | small | frame | scan | 3 entry points; the dearest is AdvancedDialogConfigurationScreen$DialogList$Entry.render, with little behind it. |
| Effortless Building | small | frame | code | On every frame, even with building modes off, it casts one ray from the eye up to its reach and runs one block through its rules, then throws the result away. |
| EMI++ | small | frame | code | While EMI's item list shows, it makes a new tab bar object and draws its tab icons on every frame, and draws borders around opened groups. |
| EntityCulling | small | frame | scan | Works out on a thread of its own what is hidden, every 10 ms, and skips drawing it. Saves more than it costs. |
| EntityJS | small | tick | code | It hooks about 50 methods of Entity, LivingEntity and Mob, the drawing of each entity included, and each hook ends after testing two fields when no script changes that creature type. |
| Explorer's Compass Enhance | small | tick | code | Each client tick it checks the held items, and each compass in an inventory does a small state check. |
| Faetouched Fixes | small | frame | code | Each fix sits where its mod works and takes work away. The far-trees probe listens each tick but leaves at once unless its Java switch is on. |
| Farmer's Delight | small | tick | code | A heated cooking pot with ingredients asks for its recipe every tick; the last one found is tried first, but ingredients that match nothing go through all cooking recipes each tick. |
| Fast Noise | small | chunk | code | An optimiser. It replaces the loop that fills a chunk with stone and fluids by one that writes whole sections and builds the height maps at the end, and does the same for the biome fill. |
| Ferrite Core | small | chunk | code | Saves memory. If its small thread detector is on, each lock of a block storage becomes a short synchronized block on that storage. |
| Forgified Fabric API | small | now and then | code | Adds one block lookup and one map lookup when a path type is asked, mostly passed over because Lithium answers first, and one extra step for each End biome lookup while End land is made. |
| Forgiving Void | small | tick | scan | 1 entry point; the dearest is TickPhase.Start, with little behind it. |
| FramedBlocks | small | frame | code | Each frame its overlay layer asks 11 small overlays whether they apply, and the ghost block is drawn only while a framed item is held and a block is looked at. |
| FTB Quests | small | tick | code | Per player each tick it goes through the list of self-testing tasks and tests those whose interval is due; with none it returns at once. |
| Fzzy Config | small | its own thread | code | A timer of its own runs about twice a second; the tick listener does work only when a setting is sent. |
| GeckoLib 4 | small | frame | scan | 15 entry points; the dearest is Model.renderToBuffer, with little behind it. |
| GeckolibBetterFPS | small | frame | scan | 4 entry points; the dearest is GeoRenderer.renderCube, with little behind it. |
| GlitchCore | small | frame | scan | 13 entry points; the dearest is GuiGraphics.renderTooltipInternal, with little behind it. |
| Gravestone Curios Compatibility | small | tick | scan | 1 entry point; the dearest is PlayerTickEvent, with little behind it. |
| Gravestone Mod | small | frame | code | Bakes a new head model for each grave in view on every frame. |
| Haft and Helm | small | tick | code | A look at the held tool each tick; bench work only every few ticks and only at a bench. |
| Heddle | small | frame | code | About ten small listeners each frame and tick. With no scene, outline or pick shown each leaves after one or two comparisons. With a scene shown it does one long ray and tests each part of each scene once a frame. |
| Highlight | small | frame | scan | 3 entry points; the dearest is RenderHighlightEvent, with little behind it. |
| Icarus | small | tick | scan | 15 entry points; the dearest is PlayerTickEvent, with little behind it. |
| Icarus: Re-Winged | small | frame | scan | 8 entry points; the dearest is WingsLayer.render, with little behind it. |
| ImmediatelyFast | small | frame | code | Collects interface drawing into batches: a few hash lookups and one name check for each buffer asked for, and a sort of the layers when a batch ends. |
| Immersive Paintings | small | frame | code | A few map lookups under an uncontended lock for each painting drawn. When the painting list arrives on joining, it reads and decodes the stored pictures from disk. |
| InControl | small | tick | code | Work done although nothing uses it: every 10 ticks, in every dimension, it goes through all loaded entities and counts the creatures by kind and by mod, while all twelve rule files of this pack are empty. |
| Instinct | small | tick | code | For every creature on both sides one check whether it has a look or a mind attached. The walk over all creatures runs once after a reload. |
| Item Obliterator | small | tick | code | Every tick, for every filled inventory slot of every player, it builds the item's id as text and compares it with the ban list, which holds only the shipped example entry. |
| Jade | small | tick | code | The overlay is switched off in this pack's settings, so its tick stops before the look ray and the frame hook finds nothing to draw. |
| Joy of Painting | small | frame | code | Draws each canvas from a texture it keeps. The hanging check runs every 51 ticks on the server. |
| Keeper Wisps | small | tick | code | Each wisp searches for players within 6 blocks every tick and makes two small maps and copies of them, also with nobody near; its wander goal looks for its owner now and then. |
| Kiwi Library | small | frame | code | Frame views return unless the player is in creative or spectator with a chainmail helmet, or in builder mode. Block shape updates get one extra settings lookup. |
| Knack | small | tick | code | Each tick, for each player: a hash of the held item with all its data, to find its knacks in a cache, and a small map of wanted speeds. |
| KubeJS | small | frame | code | Every hook asks first whether a script listens, so an event without a listener costs one test. |
| KubeJS Diesel Generators | small | tick | code | While a distillation recipe runs, each heat test makes a list of the positions under the tank and asks them for heat. |
| Let Me Despawn | small | now and then | code | Its hook sits just before the point where a mob is really removed, so it does not run for every mob every tick. A search of 7 by 7 chunks for a trial spawner happens only for trial spawner mobs without a known spawner. |
| Lighting Wand 🌟 | small | tick | scan | 3 entry points; the dearest is Entity.tick, with little behind it. |
| Lithium | small | tick | code | Only faster replacements of what the game does anyway; I read a few hooks and the settings, not every one. The experimental group is off by default and not turned on here. |
| Longwings | small | tick | code | The large block searches (up to 17 x 17 x 17 for light, 15 x 15 x 15 for flowers and food) are asked for rarely: the random test comes first, 5 in 1750, 1 in 10,000 and 5 in 2550 per question. |
| LowDragLib2 | small | frame | code | A few checks each frame that return at once without an open LDLib window or batched interface parts. Its own thread per dimension runs every 50 ms only while async machines are registered, and sleeps between runs. |
| Macaw's Bridges | small | block | scan | 6 entry points; the dearest is Block.updateShape, with little behind it. |
| Macaw's Doors | small | block | scan | 2 entry points; the dearest is Block.neighborChanged, with little behind it. |
| Macaw's Fences and Walls | small | block | scan | 5 entry points; the dearest is Block.updateShape, with little behind it. |
| Macaw's Lights and Lamps | small | block | scan | 14 entry points; the dearest is Block.updateShape, with little behind it. |
| Macaw's Roofs | small | block | scan | 13 entry points; the dearest is Block.randomTick, with little behind it. |
| Macaw's Windows | small | block | scan | 7 entry points; the dearest is Block.updateShape, with little behind it. |
| MezzConfig | small | tick | scan | 1 entry point; the dearest is ClientTickEvent, with little behind it. |
| ModernFix | small | chunk | code | An optimiser. For each surface step it collects the biomes of the 3 by 3 chunks around once, so that surface rules for absent biomes are skipped, which saves more than it costs. |
| Moonlight Lib | small | tick | code | With map smoothing on, every upload of a texture made in memory also builds smaller copies of it on the drawing thread, and that includes the game's 16 x 16 light texture, not only maps. |
| More Chests Variants (MCV) | small | frame | scan | Builds a text key for each chest drawn. |
| More Culling | small | frame | code | Draws item frames and paintings with hidden faces left out: one or a few block lookups for each. In rain it tests each rain column against the view. |
| MultiBeds | small | frame | code | For each such bed it builds a few text keys and looks up a remembered model on every frame. |
| Multiblocked2 | small | tick | code | On every server block change it fetches its saved data and makes two hash lookups and a small empty array, then stops unless the position belongs to a multiblock. |
| Necronomicon API | small | now and then | code | Each time an item's display name is asked it looks up two item components and checks the item's type twice; the animated name is built only for items that use the feature. |
| Neruina - Ticking Entity Fixer | small | tick | code | Wraps each of these ticks in one more call that first reads an 'errored' mark and catches exceptions. A random tick also looks the block up in the list of failed blocks. |
| Oh The Trees You'll Grow | small | chunk | code | A placed template tree maps its whole canopy, tests each log against the pieces of every structure nearby and later schedules a block tick for every leaf on the server thread. |
| Patchouli | small | frame | code | Each frame it checks whether the main hand holds a book; only with a book in hand does it copy the looked-at block's item and look up the entry for it. |
| Photon | small | frame | code | With no Photon effect on screen its frame hooks return at once. With effects queued it makes one full-screen depth copy a frame, and with lights it marches a voxel shadow grid inside a fixed budget. |
| Platform | small | tick | scan | 35 entry points; the dearest is TickEvents.SERVER_TICK_POST, with little behind it. |
| playerAnimator | small | frame | code | Resets the pose of each drawn player and applies animations when one plays; ticks each player's animation stack. |
| Polymorph | small | tick | code | Its recipe hook does real work only for furnaces (all vanilla-type ones) and crafters: it has its own list of the last 10 inputs, so the full search happens only for a new input, but each lookup rebuilds a small sorted set of results. |
| Ponder for KubeJS | small | frame | code | PonderJS adds no frame work of its own in the report. |
| Puzzles Lib | small | tick | scan | 111 entry points; the dearest is PlayLevelSoundEvent, with little behind it. |
| Quad | small | tick | scan | 7 entry points; the dearest is CatLieOnBedGoal.isValidTarget, with little behind it. |
| Qualia | small | tick | code | Each time the game asks an item for its attributes, one map lookup; no more unless a file names that item. Each client tick, one walk over the creatures drawn, only when a look file exists, and a second one for particles. |
| Regions Unexplored | small | chunk | code | Only feature placements on world workers, a bounded area per placement. The largest one read walks 18 by 18 columns per depth layer with small neighbour checks. |
| Reliable Recount | small | frame | code | Each item count drawn gets a styled text and two width measurements. |
| Reliable Remover | small | tick | code | Each living entity compares the stack in each equipment slot by identity with the one it saw last tick. Item entities and players build a few id strings per stack every 20 ticks, and loot lists are copied once per loot roll. |
| Resourceful Lib | small | frame | scan | 3 entry points; the dearest is RenderHighlightEvent, with little behind it. |
| Rolling Down in the Deep | small | tick | code | Key checks per client tick, and a check whether a moving creature is the local player. |
| ScalableLux | small | chunk | code | Replaces the light engine and lights chunks on the chunk system's workers. A light change made by the server thread is queued with a short lock and handed over. |
| ShetiPhianCore | small | tick | code | Every collision-shape question checks whether the block is a carpet, and only for a carpet on scaffolding does more. For each living entity it adds one lookup of the block below. |
| Smooth Swapping | small | frame | code | Only while a container is open: compares every slot with its old stack twice a frame, and for each item drawn walks over all slots twice to find its place, so items times slots. |
| Sodium | small | frame | code | The pack's chunk drawing itself: visibility search, upload of finished sections and draw calls each frame, with mesh building on worker threads that sleep when idle. |
| Sophisticated Backpacks | small | tick | code | For every living creature each tick (monsters twice) it reads the creature's saved mod data by name, to ask whether it carries a jukebox backpack, although monsters never get backpacks in this pack. |
| Sophisticated Building | small | tick | code | On the server, each tick per player, it searches the backpacks for a building upgrade and for tools, copies each tool found and makes a text for it, only to see whether anything changed since the last tick. |
| Sophisticated Core | small | tick | code | Clears a small cache and looks at each player's held item once per tick; the sound and highlight parts return when nothing plays or is marked. |
| Spice of Life Onion | small | screen | scan | 5 entry points; the dearest is ItemTooltipEvent, with little behind it. |
| Stint | small | tick | code | Each server tick it looks at the first deadline of a queue. Each chunk load and each creature that joins puts one small task on the server. |
| Structure Layout Optimizer | small | chunk | code | An optimiser: it swaps the slow shape joins of jigsaw structures for a box tree and shortens template block lists. Lithostitched handles the vanilla jigsaw type with its own generator, so this one acts only on the other callers. |
| Structurify | small | chunk | code | Copies the list of structures once per structure set for each chunk and looks up spacing settings by name. The overlap check records every 16-block section a structure piece covers in shared maps. |
| Strut Your Stuff (Struts) | small | frame | code | With Create's Flywheel drawing, a strut keeps its mesh until its connections or light change. Each tick the client tests the look line against every known strut. |
| Supplementaries | small | tick | code | Each tick per player it asks Curios and then the whole inventory for a quiver, and every 27 ticks adds up the sacks. An open faucet tries its behaviours again after each cooldown. |
| Supplementaries Squared | small | frame | scan | 4 entry points; the dearest is BlockEntityRenderer.render, with little behind it. |
| Surveyor Map Framework | small | tick | code | In singleplayer its maps are not created, so its chunk listeners return at a null test. It still casts a block ray up to the full view distance for each player every 8 ticks on the server thread, and throws the result away. |
| TerraBlender | small | chunk | scan | 5 entry points; the dearest is NoiseGeneratorSettings.surfaceRule, with little behind it. |
| Tooltip overhaul | small | frame | code | While a tooltip shows, it builds the whole context, layout and animation anew each frame instead of keeping them for the same item. |
| Trellis | small | tick | code | Each tick it goes over the running gardens; the client looks at the picked plot only while one is picked with the tool in hand. |
| Unium | small | chunk | code | With C2ME in singleplayer it runs as a companion, so only its companion mixins apply: cheap memos for climate lookups, tag bit sets, packet and flight helpers. |
| Wall-Jump TXF | small | tick | code | While the player is in the air it makes four small collision checks each tick. |
| Waystones | small | tick | code | For every entity each tick it checks a stored warp plate and counts a cooldown down: a few field reads. A warp plate looks for entities on it only while it is warping or switched off by redstone. |
| WorldWeaver | small | chunk | code | In the End every biome lookup computes the island density and a cell map with a shared cache. When a chunk's points of interest are checked, it goes through the stored bed homes of that section once. |
| YUNG's API | small | chunk | code | Near its structures it makes new boxes per piece for every density sample. |
| YUNG's Better Caves | small | chunk | scan | Takes part in carving new land on the world workers; judged by the speed studies of new land, not here. |
| YUNG's Better End Island | small | tick | code | Replaces the game's dragon fight tick with nearly the same work, in the End only and with players near. Elsewhere it is one dimension check per world tick. |
| YUNG's Better Nether Fortresses | small | chunk | code | Block processors run for the blocks of a fortress piece, and pillars walk down until they meet ground. One extra block test per monster spawn try, with a structure lookup only on nether bricks. |
| YUNG's Bridges | small | chunk | code | For a bridge try it tests up to 16 times (16 minus width) places at sea level; most fail at the first block test. |
| Addons Lib | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| AgriCraft Create Compat | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Amplified Nether | none | never | scan | No code in it: data or pictures only. |
| Architectury | none | screen | scan | Works in its screens only, apart from cheap checks. |
| AStages FTB Quests | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| AttributeFix | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Better Climbing | none | tick | scan | Works in its screens only, apart from cheap checks. |
| BetterF3 | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Chunks Fade In | none | frame | code | The mod is switched off in this pack, so its frame hooks return on the first check. |
| Chunky | none | only on command | scan | Makes land ahead of time when told to; otherwise idle. |
| Climate Rivers | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Cloth Config v15 API | none | now and then | code | A library for settings screens; it draws only while one of those is open. |
| Cobweb | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Command Structures | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Common Network | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Configurable | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Configured | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Controlling | none | screen | scan | Works in its screens only, apart from cheap checks. |
| CoroUtil | none | tick | code | One flag check per client tick once all configs have been loaded. Nothing for creatures, players or blocks was found running. |
| Crafting Tweaks | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Create Liquid Fuel | none | tick | scan | Works in its screens only, apart from cheap checks. |
| Create Mechanical Extruder | none | frame | scan | Works in its screens only, apart from cheap checks. |
| Create: Bells & Whistles | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Create: Trimmed | none | never | scan | No code in it: data or pictures only. |
| CreateBetterFps | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Cyclops Core | none | now and then | code | The version message handler removes itself after it has shown its list once. What remains is a look at registered keys on a key press and a null check in the vertex builder. |
| Default Options | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Ding | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Drippy Loading Screen | none | now and then | code | Works only while the game's loading screen shows. There it can wait up to 5 s for a texture. |
| Dynamic Trees - Biomes O' Plenty | none | block | scan | Works in its screens only, apart from cheap checks. |
| Dynamic Trees - Terralith | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Dynamic Trees for Better End | none | block | scan | Works in its screens only, apart from cheap checks. |
| Dynamic Trees for Better Nether | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Dynamic Trees for Regions Unexplored | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Easy NPC: Bundle | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| EMI Addon: Extra Mod Integrations | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| EMI Enchanting | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| EMI Loot | none | tick | scan | Works in its screens only, apart from cheap checks. |
| EMI Ores | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| EMIffect | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| EnchantmentDescriptions | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Extended Wrenches | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Farmer's Cutting: Biomes O' Plenty | none | never | scan | No code in it: data or pictures only. |
| Farmer's Cutting: Oh The Biomes We've Gone | none | never | scan | No code in it: data or pictures only. |
| Farmer's Cutting: Regions Unexplored | none | never | scan | No code in it: data or pictures only. |
| Fast IP Ping | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Feature Recycler | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| FTB Library | none | screen | scan | Works in its screens only, apart from cheap checks. |
| FTB Teams (NeoForge) | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| FTB XMod Compat | none | chunk | scan | Works in its screens only, apart from cheap checks. |
| Hang Glider | none | tick | scan | Works in its screens only, apart from cheap checks. |
| Harvest with ease | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Huge Structure Blocks | none | chunk | scan | Works in its screens only, apart from cheap checks. |
| iChunUtil | none | its own thread | code | Its file watcher waits and sleeps between looks. |
| Icon Exporter | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Inventory Essentials | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Jade Addons | none | frame | scan | Works in its screens only, apart from cheap checks. |
| Just Enough Breeding | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Just Enough Items | none | now and then | code | JEI's own lists and screens never start here: EMI skips the step in which JEI's gui plugin sets up its overlays and events, so the frame and tick findings are not reached. |
| Konkrete | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Kotlin for Forge | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Ksyxis | none | tick | scan | Works in its screens only, apart from cheap checks. |
| KubeJS Create | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Leaves Be Gone | none | tick | scan | Works in its screens only, apart from cheap checks. |
| Load My F***ing Tags | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Macaw's Stairs | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| McQoy | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Mechanicals Lib | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Melody | none | tick | scan | Works in its screens only, apart from cheap checks. |
| Mending + Infinity | none | never | scan | No code in it: data or pictures only. |
| Model Gap Fix | none | frame | scan | Works in its screens only, apart from cheap checks. |
| Mouse Tweaks | none | screen | scan | Works in its screens only, apart from cheap checks. |
| NetherPortalFix | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Paxi | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Placebo | none | tick | scan | Works in its screens only, apart from cheap checks. |
| Prickle | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Reliable Recipes | none | tick | scan | Works in its screens only, apart from cheap checks. |
| Resourceful Config | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Rhino | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Searchables | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Sinytra Connector | none | start | scan | Loads Fabric mods at the start. |
| Sparkweave Engine | none | tick | scan | Works in its screens only, apart from cheap checks. |
| Steppy | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| Stony Cliffs Are Cool | none | never | scan | No code in it: data or pictures only. |
| Tendon | none | frame | code | One small step each frame; its lines are drawn only for its test view. |
| Terralith | none | start | files | World generation data; its one timed function runs at the start. |
| Terralith: No Structures | none | never | scan | No code in it: data or pictures only. |
| Terrastorage | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| TrashSlot | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Underground Rivers | none | never | scan | No code in it: data or pictures only. |
| WITS | none | never | scan | No entry point on a tick, a frame or a chunk found. |
| World Preview NeoForged | none | now and then | code | Works only in the world creation screen, where leaving the preview waits for its workers and deletes its temporary folder. |
| WunderLib | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Yeetus Experimentus | none | screen | scan | Works in its screens only, apart from cheap checks. |
| YetAnotherConfigLib | none | screen | scan | Works in its screens only, apart from cheap checks. |
| Journeymap-NeoForge | not read |  |  | Not read: its licence forbids it. Known from our recordings: it writes map pictures on the drawing thread when a map square is dropped, so flying far can hold single frames. |
| StreamsReflowing | not read |  |  | Not read: its licence and a notice in the jar forbid it. |
