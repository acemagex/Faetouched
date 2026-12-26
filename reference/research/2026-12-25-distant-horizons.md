# Distant Horizons 3.5.0 with the whole pack (2026-12-25)

Whether Distant Horizons (DH) can give the pack a far view without costing smoothness. **Unfinished:** what stands here comes from reading and from one hidden client of four minutes on the mod set of 25 December before the evening's pack update (NeoForge 21.1.265, Iris 1.8.14-beta.1, Sodium 0.8.15, C2ME 0.4.0-alpha.0.124, Unium 2.1, Immersive Portals 6.0.7, Complementary Reimagined r5.6.1). Nothing was timed. Written by claude-code/claude-opus-5-6.

## In short

1. **The pack starts, joins and closes with it**, but the shaders switch themselves off. The cause is a hook of Chunks Fade In, not DH or Iris ([below](#shaders)).
2. **For a first try: far generation off**, distance 128, its updater off ([settings](#settings-for-a-first-try)).
3. **Taking it out again leaves only its own files behind**, as far as read ([below](#what-it-leaves-in-a-world)).
4. **No far land is drawn through a portal.** DH leaves it out on purpose.
5. **Unium loses most of its shortcuts beside it.**

## Shaders

Seen: Iris tried five times to build the shaders, for the overworld and the Nether, and each time wrote `Failed to create shader rendering pipeline, disabling shaders!` with `dh_terrain: ... ParsingException: Unexpected end of file!`. The game went on without shaders.

The trace leads through `DHTerrainTransformer.handler$can000$chunksfadein$modifyTransform`. Read in the class `DHTerrainTransformerMixin` of `chunksfadein-neoforge-3.0.30-1.21.jar`: it adds pieces of code to the far-land shader without asking whether the mod is on, while the code that writes those pieces (`FadeShader`) does ask. The pack has `mod-enabled = false` in `chunksfadein.properties`, so a piece comes out empty, and Iris' reader fails on an empty piece.

- **Likely mend:** take the jar out. The mod is off in the pack anyway. **Not proven:** the client without it was withdrawn before it started.
- **Other ways, untried:** turn the mod on, or a fix of ours that skips the hook while it is off.
- Iris issue 3346 (shaders fail beside DH 3.3.0) is another fault, reported as mended in DH 3.3.1. Issue 3352 (the first shader build of a session doesn't know that DH is there, until R is pressed) was reported for Minecraft 1.21.11 and is still to be looked for here.

## Settings for a first try

| Setting | Value | Why |
|---|---|---|
| `generatorPlan` | `"DISABLED"` (default `"SURFACE_THEN_CHUNKS"`) | Far land appears only where somebody has been. Generation is what competes with C2ME and Unium |
| `lodChunkRenderDistanceRadius` | `128` (default 256) | A guess, not measured |
| `enableAutoUpdater` | `false` (default true) | Mod versions are the pack's business |
| `chunkGeneratorMode` | leave `"FEATURES"`, never `"INTERNAL_SERVER"` | That mode has the server make and save real chunks |
| `numberOfThreads` | no use | See below |

- **An older settings file is thrown away.** 3.5.0 writes `_version = 6` and deletes a file with a lower number ("currently there is no config updater... so resetting config", `ConfigFileHandler`). The pack's file of October has 5, so the first start runs with the defaults: far generation and updater on. Seen in the client.
- **The thread setting is overruled.** With Chunky and C2ME both installed, DH sets its threads to at least half the processors and to C2ME's number, always running (`AbstractModInitializer`). Seen: "Found [7] C2ME threads", "Set DH thread count to: [8]". Without Chunky the player's own number would count.
- DH warns in chat and log about G1 and recommends ZGC. Our measurements reject ZGC ([Java's memory clearing](2026-12-25-java-memory-measured.md)). `showGarbageCollectorWarning = false` hides it.
- It also warns about Alex's Caves ("You may have to change Alex's config for DH to render") and Chunky. Neither was looked into.

## What it leaves in a world

- One `DistantHorizons.sqlite` for each dimension, in that dimension's `data` folder (`ServerLevelWrapper.getMcSaveFolder`). After four minutes with generation on: 11.9 MB for the overworld, 11.3 MB for the Nether, 61 KB each for the End and the Twilight Forest. Its settings file stays too.
- It registers no blocks, items, saved data, attachments or game rules. `FEATURES` builds its land in chunks of its own (`DhLitWorldGenRegion`), which are not saved.
- **Not checked:** a world opened after the mod was removed, and whether another mod's world generation writes to the real world while DH runs it on its own threads. With generation off that path doesn't run.

## Portals, as read

- Merge request 85 ("Add immersive portals support") was closed, not merged. DH has a small answer of its own: `MixinImmersivePortalsRenderStates` keeps the player's real world and camera, and `AbstractImmersivePortalsAccessor` stops far land from being drawn while a portal's view is drawn.
- So land of the wrong dimension is not expected, and far land through a portal is not possible. Seen in the log: "Immersive Portals detected: some DH features will be disabled or may only partially function." How it looks is untested.
- The run also had Immersive Portals' own errors in the Nether ("Chunk loading failure", "Reset the client stable timer"). Whether they come without DH too is unknown: there is no run to compare with.

## World generation

- **Unium:** "Distant Horizons is installed: C2ME keeps the chunk scheduling, Unium only adds its fixes" (seen). Its climate memory, waiting-free flight and loading ahead are off then, whatever DH's own settings are. A fix of ours could bring some back. Not measured.
- **C2ME:** DH's quick surface generator can't use C2ME's compiled land formulas (`ClassCastException: DhCachedFunction cannot be cast to IFastCacheLike`). It catches this and says "falling back to slower uncached version". Seen once at the start of the overworld.
- **Twilight Forest:** `UndergroundPlantFeature` failed once on a DH thread (a neighbouring chunk was missing). DH logged it and went on.
- **Structurify:** C2ME issue 609 is about `/locate` beside DH: its overlap check makes the threads wait for each other. Slow, not stuck; closed as not C2ME's.
- DH stops generating while the camera moves fast, while the chunk builder's queue is over 1,000, and while the server is behind.
- **Trees, as read:** DH asks for a block's shift only at one fixed place, so our leaning trees should stand upright far off. Dynamic Trees' own features should run in `FEATURES`. Neither was seen yet.

## Still to do

On the updated pack, as one start with it and one without: shaders without Chunks Fade In; far land before, through and after a portal; trees far and near; the same flight timed; memory of Java and of the graphics card; a world opened after the mod is removed. Scenes: `prototypes/performance/scenes/far-prepare.txt`, `far-look.txt`, `far-fly.txt`.

## Sources

- DH 3.5.0's source (GitLab `distant-horizons-team`, tag 3.5.0, and its core), its changelog on Modrinth, merge request 85 and issue 1155. The discussion under the merge request couldn't be read.
- Iris issues 3346, 3352, 3480; ImmersivePortalsMod issue 1046; C2ME issue 609.
- Hidden client `far-prepare`, 2026-12-25 18:35 to 18:39, with DH's default settings. Jar SHA-1 `796018fcae060183766e11ae803f8064c722b9e3`, the same as Modrinth's.
