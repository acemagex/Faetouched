# Can the graphics card make our land? (2026-12-24)

The author's question: "Whether graphics-card terrain gen can work with our worldgen". Behind it is their first priority: "Framerate highs are fine but lows are miserable."

**Short answer: no, not to cure the hitches.** One mod, Generator Accelerator 2, could move part of the work. As the pack stands it would move nothing, because of Unium. With Unium out it could move the noise step only, and would silently drop the ground that Structure Generation Improver shapes.

**How this was answered:** by reading the projects' source code at fixed commits, and this pack's own files and measurements. Nothing was run in the game for this page. "By the code" marks what was read and not seen happen.

**Since then:** this "no" is about the graphics card. Generator Accelerator 2 also speeds up the processor's half, and whether that helps here is [#713](https://github.com/acemagex/Faetouched/issues/713).

# How much generation matters for the hitches

- **New land is where it hurts.** In two fair flights, new land gave 220 and 296 frames over 50 ms a minute; land already made gave 6 and 55 ([log, 2026-12-23](../../knowledge/log.md)).
- **The long frames are spent in drawing, not in generating.** About 95% of their time is inside Flywheel, Create's drawing library. That it is the cause is not proven (same entry).
- **Priority alone nearly ended them in one test.** On a PC under full load, frames over 50 ms fell from 245 to 0.6 a minute when Flywheel's helper threads ran at priority 7 and not 3 (same log). That was an artificial load, not a flight into new land.
- **So generation matters mainly as load.** It keeps the processor busy, and Flywheel's helpers then wait for a turn. Direct waits are small: in the [profile of 2026-11-19](2026-11-19-chunkgen-profile.md) the server thread waited on chunks for 1.9 s in the first two-minute flight and 0.9 s in the second.
- **One stall of ours is already mended.** The gas script's fan scan waited for unfinished chunks ([pull request 161](https://github.com/acemagex/Faetouched/pull/161), merged).

**The card could lift only a small part of that load.** In the profile's first flight the chunk workers kept up to 6.6 of the processor's 16 threads busy, and the noise step was 24% of that: about 1.6 threads. Streams Reflowing's readers took up to 6.5 threads in the same flight, and no card mod touches them.

**When the workers fall behind, even that is not freed,** because they go straight on to the next chunk. In that profile they did fall behind:

| Full chunks a second, profile of 2026-11-19 | First flight (view distance 14) | Second flight (18) |
|---|---|---|
| Needed when sprint-flying | about 39 | about 50 |
| Made, at least | 31 | 24 |
| With the C2ME add-on's measured gain (+10%) | 34 | 26 |
| If the noise step cost nothing | 41 | 32 |
| If noise, biomes and surface all cost nothing | 58 | 47 |

The first two rows are measured or worked out in the profile; the rest follow from its shares (noise 24% in both flights; the three steps 47% and 49%). The last two are ceilings that no mod reaches.

**Today's speed in flight is not measured.** Since that profile the cave zones made biomes dearer, the fix to Lithostitched's parameter order won that back and more, and Unium joined. A test server with nobody playing now makes 61 chunks a second ([Unium's measurements](unium/speed-additions.md)). If the workers keep up in flight today, the most a card frees is the 1.6 threads above.

**The card is also the one that draws.**

- C2ME's add-on has a setting that lowers its priority, to "reduce the fps drop caused by the OpenCL acceleration" ([Config](https://github.com/RelativityMC/C2ME-fabric/blob/0126574cdbedfc9abefe5904b23ce8e54797eaa9/c2me-opts-accel-opencl/src/main/java/com/ishland/c2me/opts/accel/opencl/common/Config.java#L38-L46)). Its page says that the driver support this needs is "Only known to be present on Intel GPUs" ([Modrinth](https://modrinth.com/mod/c2me-ocl)). The author has an RTX 3060.
- Generator Accelerator 2 asks for no lower priority ([queue](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/cl/lwjgl/LwjglCl.java#L86-L94)) and may hold a quarter of the card's memory ([GpuConfig](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuConfig.java#L28)). Its guard against late answers protects chunks from a busy card, not frames from its own work ([GpuWorldgen](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/runtime/GpuWorldgen.java#L1146-L1153)).

# The projects

| Project | What it moves to the card | For us | State | Licence |
|---|---|---|---|---|
| [C2ME OpenCL add-on](https://modrinth.com/mod/c2me-ocl) `0.4.0-alpha.0.124` | Noise; biomes too, but [not beside TerraBlender or Biomes O' Plenty](https://github.com/RelativityMC/C2ME-fabric/blob/0126574cdbedfc9abefe5904b23ce8e54797eaa9/c2me-opts-accel-opencl/src/main/java/com/ishland/c2me/opts/accel/opencl/common/Config.java#L82-L91) | 1.21.1 NeoForge; [tried and switched off](../../knowledge/archive/mods-legacy/c2me-ocl.md) on 2026-12-18 | Alpha, "Experimental" | [All rights reserved](https://github.com/RelativityMC/C2ME-fabric/blob/0126574cdbedfc9abefe5904b23ce8e54797eaa9/c2me-opts-accel-opencl/src/main/java/com/ishland/c2me/opts/accel/opencl/common/Config.java#L1-L6) |
| [Generator Accelerator 2](https://github.com/DenisMasterHerobrine/GeneratorAccelerator) (source 2.1.1) | [Noise and biomes](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuConfig.java#L24-L32), then the [surface](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuSteps.java#L229-L247) of chunks it filled | 1.21.1 NeoForge | ["ALPHA stage"](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/README.md) | [PolyForm Shield 1.0.0](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/LICENSE.txt), as Unium |
| [Worldgen Accelerator](https://github.com/arona74/wgaccel) 0.74.7 | Biomes, noise, surface | 1.21.1 NeoForge, built for FreeTerraForged worlds; noise and biomes are [off by default in others](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/common/src/main/java/com/wgaccel/Config.java#L798-L810) on 1.21.1 | Very active; [written with AI](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/README.md#L9) | [MIT](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/LICENSE) |
| [CATTO](https://modrinth.com/mod/catto) 0.1.4 | Its own terrain; it needs C2ME's add-on | Replaces our land: ["incompatible with other terrain mods"](2026-11-04-worldgen-tuning.md) | Beta | MPL-2.0 |
| [NeoTerrain Diffusion](https://github.com/collin-budrick/neoterrain-diffusion/blob/d08c048511b6d8301d9e17497bc4851186b1907f/README.md) | A trained model's heights | Replaces our land: its own [density function](https://github.com/collin-budrick/neoterrain-diffusion/blob/d08c048511b6d8301d9e17497bc4851186b1907f/src/main/java/com/github/xandergos/terraindiffusionmc/world/TerrainDiffusionDensityFunction.java#L10) and [biome source](https://github.com/collin-budrick/neoterrain-diffusion/blob/d08c048511b6d8301d9e17497bc4851186b1907f/src/main/java/com/github/xandergos/terraindiffusionmc/world/TerrainDiffusionBiomeSource.java#L25) | Server only, last change June 2026 | [MIT](https://github.com/collin-budrick/neoterrain-diffusion/blob/d08c048511b6d8301d9e17497bc4851186b1907f/LICENSE.txt) |
| [GPU Land](https://modrinth.com/mod/gpuland) | A single shader's own land | Fabric 26.x only; it does not reproduce the game's land | Alpha | MPL-2.0 |
| [Lumen Terrain](https://github.com/Astryon-official/Lumen-Terrain/blob/8db1832257b82e1b134371b17c11724ba49a8bc8/README.md#L31) | Nothing: it "does not accelerate vanilla terrain generation" | Fabric 26.4 only | Diagnostics | [MIT](https://github.com/Astryon-official/Lumen-Terrain/blob/8db1832257b82e1b134371b17c11724ba49a8bc8/LICENSE) |

The C2ME links go to the shared code that build `0.124` was made from, on its 26.1.2 branch. The 1.21.1 version adds patches on top; the lines cited here are the same in it.

**No project moves carvers, features, structures or trees to the card.** Carvers and features alone are 43% and 42% of our worker time ([profile](2026-11-19-chunkgen-profile.md)).

**Worldgen Accelerator argues against itself here.** It lists Terralith, Biomes O' Plenty, TerraBlender, Regions Unexplored and C2ME at our versions ([README](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/README.md#L113-L124)). But for ordinary 1.21.1 worlds it records 2:15 without the mod and 2:29 with the card's fill, because C2ME's processor code was faster ([Config](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/common/src/main/java/com/wgaccel/Config.java#L798-L804)). Its benchmark table compares two of its own versions, in FreeTerraForged worlds ([README](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/README.md#L86-L103)).

# Does each step of our world survive it?

| Our step | C2ME add-on (seen in our tests) | Generator Accelerator 2 (by the code) | Worldgen Accelerator (by the code) |
|---|---|---|---|
| Density functions and noise settings: Terralith's, and our own 8 [Lithostitched changes](../../minecraft/kubejs/data/faetouched/lithostitched/worldgen_modifier) | Yes, with [our translators](../../fixes/docs/worldgen-and-c2me.md) | Probably: it carries its own [cellular](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/compat/lithostitched/LithostitchedCellular.java#L50) and other Lithostitched nodes; an [unknown node](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/codegen/ClEmitter.java#L1749) leaves that dimension to the processor | Probably: an [unknown node](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/common/src/main/java/com/wgaccel/gpu/DensityCodegen.java#L1707) turns the fill off |
| Cave water and lava: Better Caves' regions | **Wrong:** 1,064 of 2,834 chunks differ | Yes, as [a table for each chunk](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuSteps.java#L401-L414) | **Not known to it;** its own check would find the difference and [stop the fill](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/common/src/main/java/com/wgaccel/gen/GpuNoiseFill.java#L2586-L2589) |
| Cave water: YUNG's Frosted Caves | Not checked | Those chunks go [to the processor](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuSteps.java#L223-L228), if it knows our version's code; if not, [the whole dimension](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/runtime/GpuWorldgen.java#L460-L463) does | Not mentioned |
| Biomes: TerraBlender, 274 pack injectors, Alex's Caves | On the processor | The lookups stay on the processor, because [Alex's Caves changes them](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/compat/alexscaves/AlexsCavesMixins.java#L42) in a way the [biome half](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/runtime/GpuWorldgen.java#L969-L972) does not accept. The card could hand them [climate values](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuSteps.java#L320-L332), but **Unium stops that too** | Off by default, [slower](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/common/src/main/java/com/wgaccel/Config.java#L805-L810) |
| Surface | On the processor | Probably on the processor: Citadel changes the [surface rules](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/compat/citadel/CitadelMixins.java#L13-L24) in the method that the card half wants [unchanged](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuSurfaceJob.java#L130-L139) | Rules of Oh The Biomes We've Gone [listed for 2.6.3](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/README.md#L121); we have 2.6.4 |
| Ground shaped to structures (Structure Generation Improver) | **Hangs the world** | **Silently missing** | Missing, until its own check of [1 chunk in 64](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/common/src/main/java/com/wgaccel/Config.java#L947-L950) meets one and stops the fill |
| Carvers, features, Dynamic Trees | On the processor | On the processor | On the processor |
| Streams Reflowing | Its own threads, untouched | Same; the mod is not mentioned | Same; 2.15.2 [listed as compatible](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/README.md#L129), we have 2.17.5 |
| Gas vents | Untouched | Untouched | Untouched |
| C2ME's threads | Its own add-on | Keeps them, but [switches off](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/compat/Takeover.java#L73-L102) C2ME's compiled noise, aquifer and saving code, and [warns](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/compat/c2me/C2MEMixins.java#L59-L60) that "something weird may happen" | [Recommended](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/README.md#L113) beside it |
| Unium | No clash recorded | **Stops the card completely** | Not mentioned |
| The End | Not checked | [On the processor](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/codegen/ClEmitter.java#L1747) | Not checked |

The add-on's column is from [its own page](../../knowledge/archive/mods-legacy/c2me-ocl.md) and [Faetouched Fixes](../../knowledge/archive/fixes-v1/faetouched_fixes.md) (B-231, [issue 47](https://github.com/acemagex/Faetouched/issues/47)). What Alex's Caves changes is from [our survey of it](2026-11-20-alexscaves.md). What Citadel changes is from Generator Accelerator 2's own notes on it.

**The gas engine makes nothing in new land.** The Gas Vent is a machine that a player places, and rime "never forms natural clouds" ([gases](../../knowledge/gameplay/gases/index.md)). **Dynamic Trees** grows its trees in the feature step ([tuning ladder](../../knowledge/world/worldgen/tuning-ladder.md)), after everything a card does.

## Why Unium stops Generator Accelerator 2

1. Unium puts a shortcut at the start of the sum that fits land to structures (`Beardifier.compute`), also when it runs beside C2ME ([Unium](../../knowledge/technical/mods/performance/unium.md), [its map](unium/2.0-map-A-worldgen.md)).
2. Generator Accelerator 2 sorts every other mod's change to that sum by whether it runs [before](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/compat/BeardifierChain.java#L145-L158) or [after](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/compat/BeardifierChain.java#L163-L170) its own. It knows [four mods' changes](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/beardifier/BeardExtras.java#L45-L58) and Twilight Forest's. Unium's is not among them.
3. A change before its own ends at [this test](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/beardifier/BeardExtras.java#L321-L323), one after at [this one](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/beardifier/BeardExtras.java#L337-L341). Both send the chunk to the processor.
4. That question is asked for [every chunk](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuSteps.java#L213-L214), with structures or without. So the processor fills them all.
5. Its [self-test](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/runtime/SelfTest.java#L128-L135) uses four chunks without structures and never asks the question, so its status may still look ready.

Unium's climate shortcut stops the climate values the same way ([its map](unium/2.0-map-A-worldgen.md), [inspected method](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/mixin/dfc/DfcMixinPlugin.java#L428-L430), [refusal](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/runtime/GpuWorldgen.java#L964-L968)). Taking Unium out would cost its flight and lookup shortcuts; its separate gain is unmeasured ([Unium](../../knowledge/technical/mods/performance/unium.md)).

## Why the shaped ground goes missing

Structure Generation Improver puts its shaper in while the game builds the chunk's noise object, in `createNoiseChunk` ([its page](../../knowledge/technical/mods/worldgen/structure_generation_improver.md)). Generator Accelerator 2's card fill does not take the structures from that object. It reads them [straight from the game](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuSteps.java#L419-L424). So a chunk filled on the card has no foundation or slope under a mod's structure, and one filled on the processor has.

**Nothing would report it.** `createNoiseChunk` is not among the methods the mod inspects for other mods' changes. Its test mode builds the comparison chunk [the same way](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuVerify.java#L224-L227), without the shaper, so the two would agree.

Worldgen Accelerator treats any land fit that is not the game's own as [none](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/common/src/main/java/com/wgaccel/gen/GpuNoiseFill.java#L2221-L2224). C2ME's add-on assumes that it is the game's own, and crashes.

# A server without a graphics card

| | Does it start? | Same world as a PC with a card? |
|---|---|---|
| C2ME add-on | [No](https://github.com/RelativityMC/C2ME-fabric/blob/0126574cdbedfc9abefe5904b23ce8e54797eaa9/c2me-opts-accel-opencl/src/main/java/com/ishland/c2me/opts/accel/opencl/mixin/MixinMinecraftServer.java#L59-L61), unless `allowIncompatibilityFallback` is on. [The add-on's page](../../knowledge/archive/mods-legacy/c2me-ocl.md) says the pack sets it; the committed `c2me.toml` has no such line | **No:** our caves differ |
| Generator Accelerator 2 | [Yes](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/Gpu.java#L123-L127), on the processor | [Yes by design](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/gpu/GpuConfig.java#L24-L26), **but not with Structure Generation Improver** |
| Worldgen Accelerator | [Yes](https://github.com/arona74/wgaccel/blob/540c44f3b3987f8492fe452ffcc79340a14326aa/README.md#L189), on the processor | Yes by design, **but not with Structure Generation Improver** |

- **In multiplayer only the server makes land,** so a player's card never helps there.
- **A seam can appear** where one world was made partly with a card and partly without.
- **Our world is not exactly repeatable even without a card.** Of 256 chunks, two launches on the processor alone had only 49 to 69 the same. In one run that compared the processor's cave filling with itself, 43 of 2,834 chunks differed, cause unknown ([Faetouched Fixes](../../knowledge/archive/fixes-v1/faetouched_fixes.md)). Any trial needs that as its control.

# The cheaper neighbours

| Choice | What we know | For the hitches |
|---|---|---|
| **Flywheel's priority switch** (chosen by the author, to be built into Faetouched Fixes) | 245 to 0.6 long frames a minute on a fully loaded PC | **Best first step.** Aims at the threads the long frames wait for |
| **Land made beforehand** (Chunky, installed) | Land already made: 6 and 55 long frames a minute, not 220 and 296 | **Surest, where the world is known in advance.** A square of 10,000 blocks a side is 390,625 chunks: about 1.8 hours at the 61 chunks a second of our test server. Moves all of the cost, trees and rivers included |
| **Streams Reflowing's cheaper settings** | Its readers used 555 s of thread time in one two-minute flight, against 767 s for all chunk workers; 136 s in the other | Promising, unmeasured in flight. `adaptiveGridRead` and `terrainAccuracyLevel` still stand at `true` and `MEDIUM`. Streams would follow the land less closely |
| **Faster noise on the processor** | C2ME's compiler and Fast Noise are in. Our own Lithostitched fix gave 42% more chunks per processor second without Unium and 72% with it; the card gave 10% | Little left that is known. Generator Accelerator 2 with its card half off is a further candidate, unmeasured, and it would replace Fast Noise and parts of C2ME |
| **More worker threads** | C2ME uses 7 on the author's processor | More land a second, but less room for drawing: likely worse lows. Unium leading in C2ME's place was slower here (18 to 25 chunks a second against 30 to 57) |
| **The card** | +10% per processor second, wrong caves, a hang | Smallest gain, largest risk |

Sources: [log](../../knowledge/log.md), [profile](2026-11-19-chunkgen-profile.md), [Faetouched Fixes](../../knowledge/archive/fixes-v1/faetouched_fixes.md), [Unium](../../knowledge/technical/mods/performance/unium.md) and [its measurements](unium/speed-additions.md), [Streams Reflowing's settings](../../minecraft/config/streamsreflowing.properties), [Fast Noise's removal by Generator Accelerator 2](https://github.com/DenisMasterHerobrine/GeneratorAccelerator/blob/030ab9a50cee7a2e34271d5aea60d0990f9bac20/common/src/main/java/dev/denismasterherobrine/generatoraccelerator2/compat/Takeover.java#L135-L144).

# Not read, not checked

- **SuperChunk** (NeoForge 1.21.1, OpenCL, merges C2ME and others): this session was refused access to its repository, so nothing here speaks for it.
- **GPU Land's and Fast Noise's source:** Codeberg turned this machine away (too many requests). GPU Land's row rests on its Modrinth page.
- **GPU servers** ([Modrinth](https://modrinth.com/mod/gpu-servers)): Fabric 1.21.8 to 1.21.11, all rights reserved, no source.
- **Streams Reflowing's code:** its jar carries a notice that refuses analysis. Nothing here rests on it.
- **The installed jars:** not in the cloud. What Unium, Alex's Caves, Citadel and Structure Generation Improver hook is taken from our notes and from Generator Accelerator 2's. More of our mods may stop its card half than the ones named.
- **The published Generator Accelerator 2:** the newest file a CurseForge mirror showed is 2.0.21.259 beta (2026-11-11); the source read is 2.1.1.

# Verdict

**No.** Do not put terrain generation on the graphics card in this pack.

- **It would not cure the hitches.** They are spent in drawing. The noise step is at most about 1.6 of the processor's 16 threads, and the card that would take it is the one that draws.
- **The one version tried here** gained 10%, changed the caves and hung the world.
- **The one better candidate** would do nothing beside Unium, and without Unium would drop the ground under structures.

**Only the noise fill could ever be worth moving,** and mainly to make land beforehand faster.

## The smallest trial that would prove this wrong

Three steps, each only if the one before passes. All run on a throwaway test server or a copy of the instance, never the author's own.

1. **Does the card get any work, and is the land right?** Headless full-pack servers with Generator Accelerator 2 added, a fixed seed, and `-Dunium.leadOnServer=false`, so that Unium runs as it does in single player.
   - **With Unium:** make a small square and read `/ga2 gpu`. Expected: no chunk filled by the card. That alone ends the trial, unless the author would give up Unium.
   - **Without Unium:** pick a square with a mod's structure that Structure Generation Improver shapes. B-231's square never met one, which is how the add-on's hang was missed. Make it once with the card and twice with `enabled = false`. Count the solid blocks under and round the structure in all three. Expected: the card's world lacks the foundation.
   - **Do not use the mod's own test mode for this.** It cannot see the shaped ground. It is right for the caves: `-Dgeneratoraccelerator2.verify.gpu=1`, and look at what differs, not only at how many.
   - Pass: the card fills most chunks, the ground agrees as well as the two processor worlds agree, and no cave differs beyond the known 43 in 2,834.
2. **Is it faster than the same mod without its card?** `prototypes/unium-bench/run.js` with three new setups: the pack as it is, the mod with `enabled = false`, and the mod with the card. Six launches each, as in B-231. Pass: more chunks a second by the clock than both others, by more than launches of one setup differ.
3. **Do the lows improve?** Flights into new land with and without the card, taking turns, at least four of each, with Flywheel's priority switch on in all. Two flights of one setup already gave 220 and 296, so fewer prove little. Pass: clearly fewer frames over 50 ms a minute with the card.

**Do the Flywheel switch first.** If new land is smooth with it, no trial of the card is worth the PC's time.
