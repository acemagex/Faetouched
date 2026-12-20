# Lode 0.1.0: the signatures sketch

B-166. The design this follows is `prototypes/stint/vein-feature.md` (B-156), on the survey `prototypes/stint/vein-generation.md`
and the author's answers of 2026-12-12 (`reference/research/2026-12-12-author-answers.md`): a vein never shows in a cave wall
or under water; the pack's own Java; today's typical size with a floor of 8, never over 64; the intended rarity; a mod of its
own needing only Heddle; the name Lode. This page is a design record: `tools/suite-schemas.js` skips `api-sketch*.md`.

Lode is general. It names no block, biome, ore or mod of any pack: every vein's blocks, hosts, rarity, size and height come
from data files the pack supplies (suite rule 3). Its one job in 0.1.0 is to place veins.

## 1. What Lode holds

| Piece | Where | Side |
|---|---|---|
| The `lode:vein` data kind: one file per ore | a datapack registry, `data/<namespace>/lode/vein/<path>.json` | server |
| The generator: on a new chunk's completion, each ore's veins planned in memory, then written | `ChunkEvent.Load`, server main thread | server |
| The chunk record: veins placed (ore, centre, size), and a mark on a chunk whose placement failed | a NeoForge data attachment on the chunk, saved with it | server |
| The public api: read a chunk's record; the generator's timing | `dev.acemagex.lode.api` | server |
| `/lode stats`, `/lode here` | operators (permission 2) | server |
| The cover exclusion tag `#lode:not_cover` (empty; a pack may fill it) | `data/lode/tags/block/not_cover.json` | server |

No client code, no mixin, no item or block of its own, no network channel: clients need not have Lode (`displayTest` set to
ignore the server-only mod, as below).

## 2. The data kind: `lode:vein`

A datapack registry (`DataPackRegistryEvent.NewRegistry`, key `lode:vein`, not synced to clients), read with the world's
other worldgen data when the server starts. Like a feature file, it is not reread by `/reload`. Folder: the game's rule for
a registry named `lode:vein` is `data/<namespace>/lode/vein/`. Each file is one ore. Its ID (the file's) names the ore in
records and logs.

<!-- example, schema-marked on the real docs page -->
```
{
  "chance": 6,
  "count": 1,
  "size": { "min": 8, "typical": 28, "max": 48 },
  "height": { "min": 8, "max": 80, "shape": "uniform" },
  "biomes": "#minecraft:is_overworld",
  "hosts": [
    { "host": "#minecraft:stone_ore_replaceables", "vein": "mypack:tin_vein" }
  ],
  "spacing": 2,
  "cover": 1,
  "shape": "round",
  "tries": 20
}
```

| Key | Meaning | Rules (refused at load with the file named otherwise) |
|---|---|---|
| `chance` | one chunk in this many gets this ore's roll | integer 1 to 1000; required |
| `count` | veins sought in a chunk that wins the roll | integer 1 to 8; default 1 |
| `size` | blocks in one vein: least, most and the usual; drawn from a triangle with its peak at `typical` | integers; 8 ≤ `min` ≤ `typical` ≤ `max` ≤ 64; required |
| `height` | the y range a vein's first block is drawn from; `uniform`, or `triangle` (richest at the middle) | integers, `min` ≤ `max`; `shape` default `uniform`; required |
| `biomes` | where the first block may sit: a biome ID, a `#tag`, or a list of IDs | a biome holder set (the game's codec); required |
| `hosts` | host lines in order, each a block or `#tag` the vein may replace, and the vein block to put there | 1 to 16 lines; each `host` a block holder set, each `vein` a block ID; required |
| `spacing` | least distance from this vein to any block of any other Lode vein, counted as the larger of the three axis gaps (2 = never touching, not even at a corner) | integer 2 to 8; default 2 |
| `cover` | cover thickness, in blocks, round every face of the vein (section 4); 0 lets a vein show | integer 0 to 4; default 1 |
| `shape` | `round` or `stringy` | default `round` |
| `tries` | spots tried in a chunk, for each vein sought, before it gives up | integer 1 to 64; default 20 |

The `size.max` ceiling of 64 is Stint's ceiling for a blob, the reason the author set it; Lode keeps it as its own rule
without naming Stint, as "the largest vein Lode makes". The floor of 8 likewise.

**The host line decides the vein block** ("Host rock picks the ore"): the first line whose `host` holds the first block
chosen wins, and the vein grows only through blocks of **that** line's `host`, so each vein is one block type. A per-material
ore is one more line, ahead of the general one.

**`cover: 0` is allowed** and exists for one purpose the author may want later (a vein that shows in a cave wall), and for
the generation test's control (section 9): a pack that keeps the author's rule writes 1 or more. The pack's files write 1.

**What a load refuses:** a key outside the table; a number out of its range; `min > typical` and the like; an empty
`hosts`; a `vein` block that is not a full opaque block that stays put (refused as the file is read, naming it: section 7;
the first text put this check at the first new chunk, wrongly believing block states unknown at decode); a vein block that
appears as the `vein` of a host line in two files is allowed (two ores may share a block).

## 3. Where the generator hooks in, and on which thread

**The hook:** `ChunkEvent.Load` (NeoForge game bus), posted from `ChunkStatusTasks.full` (NeoForge 21.1.265 patch) after
`runPostLoad`, `setLoaded(true)` and the block entities' registration, with `isNewChunk()` true when the chunk was a
`ProtoChunk` just made into a `LevelChunk` (never for a chunk read from disk as already full).

- **Why nothing in world generation can touch a vein placed here** (read from `ChunkPyramid.GENERATION_PYRAMID`): the only
  step that writes into a neighbouring chunk is `FEATURES`, with `blockStateWriteRadius(1)`. `LIGHT` requires every neighbour at
  `INITIALIZE_LIGHT`, which comes after `FEATURES`, and `FULL` inherits that requirement, so when a chunk is made full all eight
  neighbours have finished their features. Every writer into a chunk is one of those eight or the chunk itself.
- **Thread:** vanilla runs `full`'s body on the main thread's mailbox (`mainThreadMailBox().tell(...)`). Lode checks it
  (`level.getServer().isSameThread()`); off the main thread it does nothing but mark the chunk (section 6) and log one
  warning per server, so it never writes from a worker thread.
- **Under C2ME** (the pack's 0.4.0-alpha.0.124, every setting at its default; the analyst's trace of the installed jar,
  B-166): `ChunkStatusTasks.full` never runs. C2ME's own `ServerAccessible` status builds the chunk (off the main thread),
  publishes it on the main thread, and, with `delayFullChunkEvents` on, posts NeoForge's `ChunkEvent.Load` itself from
  `postUpgradeToThis` through `LifecycleEventInvoker.invokeChunkLoaded` on the main thread, with `isNewChunk` true for a
  fresh chunk. The holder stays busy until that step ends, so the chunk-sending status after it cannot start first.
  C2ME catches and logs any throw from the event ("Failed to invoke chunk load event"); a throw in an earlier listener
  skips the listeners after it.
- **Before any player sees the chunk:** vanilla sends a chunk only from `ChunkMap.prepareTickingChunk`, once the 3 by 3
  around it is full, later than `full`; C2ME only from its sending status, after the event (above). So no client has the
  chunk when Lode writes, and Lode sends nothing.
- **Only server levels:** `event.getLevel() instanceof ServerLevel` and `event.getChunk() instanceof LevelChunk`.
- **Reading and writing only this chunk:** every read and write goes through the `LevelChunk` itself
  (`chunk.getBlockState`, `chunk.setBlockState(pos, state, false)`), never `Level.setBlock` or `getChunk`, which could
  re-enter the chunk system. (NeoForge sets `currentlyLoading` during its own posting; C2ME does not, but a lookup of the
  chunk there returns at once since its full future is complete. Lode makes none.)
- **Priority:** Lode listens at `EventPriority.LOWEST`, so it sees whatever earlier listeners wrote into the new chunk.

**What a write does** (`LevelChunk.setBlockState`, read): updates the section, the four heightmaps (no change: rock for
rock), sky-light sources and a light check only if the light properties differ (a vein block is full and opaque; a host
need not be, so a light check may run, which is the normal path of any block change in a loaded chunk and safe), calls
the old state's `onRemove` and the new state's `onPlace` (nothing for plain blocks), and marks the chunk unsaved. No
neighbour updates, no block entity, no POI change.

**No `blockChanged`:** the first text called `ServerChunkCache.blockChanged` after each write in case a client already had
the chunk. Under C2ME's no-tick view distance that queues section updates to players whose clients do not have the chunk
yet and drop them; and no client can have it (above). So Lode does not call it.

## 4. What counts as cover, and the search for a place

**Cover** (`Cover.isCover(state)`): the block is cover when all of these hold:

1. `state.isSolidRender(chunk, pos)`: a full cube you cannot see through (rules out air, glass, leaves, slabs, ice,
   powder snow).
2. `state.getFluidState().isEmpty()`: not water, lava or waterlogged.
3. not `Fallable` (sand, gravel, concrete powder, ancient sand, and suspicious sand and gravel, which are not
   `FallingBlock`s).
4. not a block that melts into water (`IceBlock` and its subclasses; packed and blue ice pass, as they do not melt).
5. not any Lode vein block (the set of every `vein` block of every file).
6. not in `#lode:not_cover` (empty in Lode; a pack may add blocks it wants treated as openings).
7. not an `InfestedBlock` (a hurt silverfish breaks the infested blocks round it).
8. not `ignitedByLava()` and not flammable (NeoForge's `isFlammable`): lava's random ticks light fires beside such blocks.
9. not in `#minecraft:enderman_holdable` (endermen carry those off).
10. `blocksMotion()`: so no fluid can flow into it, whatever a mod's block claims to look like.
11. not a position generation marked for post-processing (`chunk.getPostProcessing()`: fluids to tick and shapes to
    update when the chunk starts ticking, after Lode); such a position is no host either, nor is a block with a block
    entity.

Items 7 to 11 came from the analyst's check (B-166). **A vein is sealed when it is placed;** what happens after is play.
A mob may open one afterwards: in this pack, Enderman Overhaul's cave endermen pick up stone, deepslate, granite,
andesite, diorite, tuff and blackstone (`#endermanoverhaul:cave_enderman_holdable`), so one can take the block between a
cave and a vein. The author, 2026-12-13: "An enderman opening a vein is fine." Players, explosions and other mods'
blocks likewise.

**Enclosed, with thickness `t`:** for every block of the vein and each of its six faces, the `t` blocks outward along that
face's direction are each a member of the vein or cover. With `t = 1` that is "every face touches the same vein or cover".
Diagonals are not checked: a block cannot be seen or reached through an edge (the design).

**The margin** keeps a vein and everything it reads inside the chunk: a vein block's local x and z lie in `[m, 15 - m]`, where
`m = max(1, cover, ceil((widest - 1) / 2))`, `widest` being the largest `spacing` of any ore the server holds, at most 4
with the table's limits. The cover reads (out to `cover`) stay in the chunk; the spacing reads (out to `widest - 1`) are
clipped to the chunk, and what lies past its side is far enough by the margin: two veins in neighbouring chunks, of
whatever ores, are at least `2m + 1 ≥ widest` apart. **Between two veins the larger of their spacings holds** (a block
already in the chunk keeps the largest spacing of any ore that places it): the first text had each ore check only its
own, so a spacing-2 vein could sit 2 from a spacing-8 one, within a chunk or across its side with margins 1 and 4 (the
first review and the analyst, B-166). Vertically, a vein's y lies in
`[minBuildHeight + cover, maxBuildHeight - 1 - cover]`, and further inside `height` only for its first block (growth may
leave the height range by a few blocks, as vanilla ore does).

**The search for one vein** (`VeinPlanner.plan(view, ore, random)`, pure: it reads through a `ChunkView` and returns a list of
positions or nothing):

1. Draw the size `N` (the triangle in `size`).
2. Up to `tries` times: draw `x`, `z` in the margin square and `y` from `height`. The block there must be on a host line
   (the first line that holds it wins, and fixes the vein block), be in `biomes` (the chunk's noise biome at that spot), and be
   **eligible** (below). Otherwise the try fails at once.
3. Grow face to face from it: the frontier is the eligible blocks of the same host line that touch a member by a face. Each
   step takes one frontier block: `round` takes the one with the least `distanceSquared(start) + jitter`, jitter uniform in
   `[0, 4)`; `stringy` takes a random one of the frontier blocks touching the last block taken, else any frontier block. If
   the frontier is empty before `N` members, the try fails, and nothing of it is kept.
4. At `N` members, check the whole vein again (enclosed with thickness `cover`, spacing to every other vein, the margin): a
   belt-and-braces pass over the finished set. A vein that fails it is dropped as a failed try, and the planner counts it
   (`recheckFailures`), since it should never happen.

**Eligible block:** inside the margin and the y bounds; on the chosen host line; itself cover-like enough to be replaced (it
need not be cover: an ancient-sand host is allowed, but see the next point); every block out to `cover` along each face
direction is cover **or already a member**; and no block of another vein (another of this chunk's planned veins, or any Lode
vein block already in the chunk) nearer than the larger of the two veins' spacings, the largest of the three axis gaps,
looked for in a cube out to `widest - 1` (side `2 * widest - 1`), clipped to the chunk.

Since a member's neighbours are cover or members, a host that is not cover (ancient sand) can host a vein only where it is
itself wrapped in cover; a vein never grows next to loose host it does not take. That is stricter than the design's
wording and keeps the rule simple; said here so a reviewer can weigh it.

**All or nothing:** the planner returns the whole vein or nothing; the generator writes only whole veins.

**Determinism:** the random source is `new XoroshiroRandomSource(Seeds.of(worldSeed, dimension, chunkX, chunkZ, oreId))`,
one per ore per chunk: each input folded in through SplitMix64's finaliser, the dimension's and the ore's IDs by a 64-bit
FNV-1a hash. An ore's roll so depends on neither the other ores nor the dimension's neighbours. (The first text's
`RandomSource.create` with `String.hashCode` kept only 48 bits of the seed and 32 of the ID; the analyst's simulation over
6 seeds and 160 by 160 chunks found its rolls independent all the same, and the code never used it.) The rarity roll is
`random.nextInt(chance) == 0`.
The same world gives the same rolls; the places can differ where the terrain differs (the design's note on generation
order).

## 5. The order within a chunk

Ores are taken in the order of their IDs (sorted), each with its own random source. Each ore that wins its roll seeks
`count` veins; each vein sought is one search (up to `tries`). Planned veins join a **plan overlay** on the `ChunkView`
(their positions read as their vein blocks), so a later vein, of the same ore or another, keeps its spacing from them. Then
every planned vein is written in one pass. A chunk whose planning throws writes nothing.

## 6. The chunk record, the mark, and what is saved

**The attachment** `lode:veins` (`AttachmentType<ChunkVeins>`, serialized with a codec, saved with the chunk's own data;
`ChunkAccess.setData` marks the chunk unsaved). It exists only on chunks where Lode placed a vein or must try again:

```
ChunkVeins { int format = 1; boolean pending; int attempts; List<VeinRecord> veins }
VeinRecord { ResourceLocation ore; BlockPos centre; int size }     // centre: the member nearest the members' mean
```

Saved per vein: an ID string and four integers, a few dozen bytes a chunk with a vein. A chunk with no vein carries nothing.
It cannot know what players have mined since (the design). NeoForge's chunk serializer writes attachments on every save
path, C2ME's included (the analyst read C2ME's serializer mixin and found no replacement serializer in the pack's jars);
if Lode's codec threw, only Lode's record would be lost, logged as "Failed to serialize data attachment lode:veins".

**On a new chunk:** plan every ore in memory, writing nothing; then write vein by vein, each vein's record kept once its
blocks are written, and attach the records if any vein was placed. Every throw is caught (`Exception | LinkageError`),
never let out of the handler (in vanilla it would break the chunk's future; under C2ME it would be logged and lost).
- **Planning throws:** nothing was written; log one error naming the chunk and the ore being planned, and attach
  `{pending: true, attempts + 1}`. On the third failed try Lode gives up on the chunk (one more error, the mark dropped,
  counted as given up), so a failure that always recurs is not retried and logged on every load for ever.
- **Writing throws** (not expected: plain block writes): the veins written stay recorded, the one being written may be
  partial (logged, counted as a write failure), and the chunk is not tried again, so no second set of veins lands beside
  the first.

**On a chunk read from disk** (`isNewChunk()` false): if it carries `pending: true`, plan and write again with the same
seeds (a re-run sees the same terrain, plus anything written since), then clear the mark. A chunk with no attachment is one
generated before Lode or with no vein: it is left as it is ("Chunks already generated keep their veins").

**A server that stops first** (the analyst's trace): in vanilla the event runs inside `full`, before the chunk can be
saved as full; under C2ME, autosave is vanilla's `ChunkMap.save` on the main thread and the unload save waits for the busy
holder, so neither can come between the chunk's publication and the event. A chunk is so saved full with its veins (or its
mark), or as a proto chunk, made full again, as new, on its next load. Two ways a chunk ends with no Lode veins and no
mark, both C2ME's: an earlier listener of the event throws (C2ME skips the rest), or the chunk's own post-load throws
before the event (C2ME marks it broken). Each leaves a line in the log.

**Off the main thread** (section 3): attach `{pending: true}` and nothing else, counted as marked; the next load finishes it.

## 7. Errors in data

Codec errors at registry load are the game's own (the world does not load, the file named), as for any worldgen file. The
vein block is checked there too (a full opaque block, no fluid, not falling, melting, infested or burnt by lava, blocking
motion): blocks and their states exist before datapack registries are read (the analyst's correction of the first text).
A `/reload` does not reread the files, but it rebinds the tags they name, so hosts and biomes given by tag follow it.

## 8. The public api, `dev.acemagex.lode.api`

```
public final class LodeApi {
    /** The veins Lode placed in this chunk when it was made, in order; empty for a chunk with none or made before Lode. */
    public static List<VeinRecord> veinsIn(LevelChunk chunk);
    /** True while a chunk carries the mark of a placement still to finish. */
    public static boolean pending(LevelChunk chunk);
    /** The generator's counters since the server started (section 10), reset before each server's levels load. */
    public static GeneratorStats stats();
}
public record VeinRecord(ResourceLocation ore, BlockPos centre, int size) {}
public record GeneratorStats(long chunks, long chunksWithVeins, long veins, long failedSearches, long recheckFailures,
                             long pendingMarked, long pendingFinished, long gaveUp, long writeFailures, long totalNanos,
                             long maxNanos) {
    public double meanMicrosPerChunk();
}
```

Implemented by an internal holder the api defines and the mod fills at startup (rule 1). **Where prospecting attaches:**
`LodeApi.veinsIn` per chunk (a prospecting mod or the pack's scripts read the chunks round a player). **Where per-material
ores attach:** a host line in the ore's file, ahead of the general line, with its own vein block (the pack's block and
texture). Neither is designed or built here.

## 9. Commands

- `/lode stats`: the counters and the mean and largest time per new chunk.
- `/lode here`: the record of the chunk the source stands in.

## 10. The cost, and where it is felt

Timed per new chunk with `System.nanoTime()` round the whole handler (plan and write): kept as a total, a count and a
maximum, read by `/lode stats` and the api. The cost lands on the server's main thread, inside the step that makes a chunk
full, so it adds to the tick in which a chunk finishes generating; on a server where players explore fast that is where it
would show as lag. Measured by the generation test (section 11) on the pack's server; the design's escape hatch is fewer
`tries`. Most chunks win no roll and cost a few random draws: the view's caches (two bytes a block of the chunk) are made
only when some ore wins. The spacing search reads a cube of side `2 * widest - 1` round each candidate, from the cache
after the first read: 27 entries at the pack's spacing of 2, 3,375 at the most allowed (8), which is where a pack that
raises `spacing` would pay. **Measured** (three seeds, test tier, 2,304 chunks each, 20 tries): a mean near 90 µs a new
chunk, 7.4 to 31.5 ms at worst (README, "The cost and the rarity, as measured").

## 11. Tests and what each asserts

**Plain JUnit tests** (no game bootstrap: the planner works on a `ChunkView` interface whose test version is an in-memory grid
of "kinds": host of line i, cover, open (air), loose (falling), vein of some ore). Each new rule has a control that must fail.

As built (after the first review, which found the first tests' controls hidden behind the planner's final check): each
rule is judged on the growth alone (`VeinPlanner.growAt`, no final check), every `plan` call must report no recheck
failure, and each control runs the same path with the rule switched off or loosened. The list is `docs/testing.md`.

| Test | Asserts | Control that must fail |
|---|---|---|
| sizes | every planned vein has `min ≤ size ≤ max`, one piece; over 2,000 plans of a lopsided triangle (8, 12, 48) the mean within 5% of 22.7, which a uniform draw (28) or the peak (12) misses | the most raised to 64 gives veins past 48 |
| enclosed | the growth in 400 cave-riddled grids, cover 1 and 2: no open face | the growth at cover 0 shows faces |
| all or nothing | the growth in a 7-block pocket, asked for 8, gives nothing | the same growth in an 8-block pocket gives 8 |
| spacing | within a chunk (spacing 2, 3, 5) and across its side (2, 3, 4, 8); the margin | veins grown at 2 are not all 5 apart; a start on the side refused; a pair across the side caught |
| two ores | spacing 8 and 2: 8 between them in a chunk and across its side, 2 between the 2s | without the widest spacing, 8 is broken in both |
| host line, loose host | one line a vein; sand never left beside one | a vein built across two lines is counted |
| determinism | the same seed gives the same vein | another seed another |
| data, record | fifteen refusals and the example; the record's round trip | the example reads; a changed record differs |

**The generation test on a pack server** (a test-world module in the pack, `server_scripts/test_world/tests/`, driven by
`tools/headless-test.js --test-world`): generate several thousand chunks (a square, by `level.getChunk`), on several seeds,
then scan every block of the two vein blocks, group them face to face, leaving out veins touching the square's outer ring,
and require:

1. no vein under 8 and none over 64 (by the data's `size`, the range is 8 to 48);
2. none with an open face (any face neighbour not in the vein and not cover by Lode's rule, re-implemented in the script;
   and, apart from Lode's rule, by a plain one: air, fluid, or not a full solid cube); then again after a block of the
   chunks has ticked for 2,400 ticks at random tick speed 300 (no mobs: no player is near);
3. none touching another (any two veins' blocks within one block, corners included, across both ores);
4. the number found equal to the number recorded by `LodeApi.veinsIn` over the same chunks, and each found vein matching a
   record's size and containing its centre;
5. the veins per chunk near the intended number (75% to 115% of `count / chance` summed over the ores: a bound set before
   the first run). **Measured: 52%** on seed 1166 (0.153 a chunk against 0.292, 20 tries), then 100% and 96% on seeds
   2024 and 31337. On the first figure the author kept the settings (2026-12-13, his choice C of four: more tries, a
   higher chance, keep them, or smaller veins); the row now guards only against the generator breaking (40%), and the
   README gives all three seeds with the settings that would move the number;
6. the time per chunk, from `LodeApi.stats`, reported (mean and largest), with no recheck or write failure;
7. the mark: with `-Dlode.test.failOnce=300,300` that chunk's planning throws once; it must be marked, unload, and come
   back finished.

**Controls that must fail:** the same scan over today's vanilla features (the pack as on `main`: rows 1 to 3 fail, as the
survey found), and Lode with an overlay of the pack's vein files at `cover: 0` (row 2 fails). The tiers: the test tier (no
C2ME) and the full tier (with C2ME, Structurify and the rest), as far as the full tier loads on a headless server.

## 12. Build, versions, and what Lode asks of Heddle

Mod ID `lode`, package `dev.acemagex.lode`, version 0.1.0, requires Heddle `[0.10,)` (as Cantrip: the pack ran 0.10.0, the
workspace holds 0.11.0, and the first text's `[0.11,)` stopped the pack's server loading) by the suite's rule; it names nothing of Heddle's yet and asks nothing new of it. `neoforge.mods.toml` declares NeoForge, Minecraft and
Heddle. The jar carries its schema under `META-INF/lode/schemas/` (rule 7). `displayTest = "IGNORE_SERVER_VERSION"` so a
client without Lode joins a server with it. (Changed in 0.2.0, B-173: the dowsing rod is an item with a payload, so
Lode is needed on both sides and `displayTest` is left at its default; README, "The dowsing rod".)

## 13. Open points for the analyst, answered (2026-12-13)

The analyst read the installed C2ME by decompiling its nested modules (the `reference/source/c2me` clone holds only
patches) and NeoForge 21.1.265's sources.

1. **Yes:** under C2ME the event is posted by C2ME itself on the main thread, before the chunk-sending status can start
   (section 3).
2. **No save can come between** the chunk's publication and the event, on either path; C2ME catches and logs a throw from
   the event (section 6, with the two ways a chunk ends with no veins and no mark).
3. **Safe:** `isSolidRender` uses the cached answer for every block without a dynamic shape; a mod block whose dynamic
   shape casts the getter to a level would throw, which Lode catches, marks, and gives up on after three tries.
4. **The first formula's rolls were independent** in a simulation, but it kept 48 bits of the seed and 32 of the ID; the
   code's `Seeds.of` replaces it, with the dimension added (section 4).
5. **Contradictions found and fixed:** C2ME's path and `currentlyLoading` (section 3); `blockChanged` (dropped); the cover
   rule (items 7 to 11); mixed spacings; block states known at decode (section 7); host opacity; the reset (Lode resets on
   `ServerAboutToStartEvent`, since `ServerStartingEvent` comes after the spawn area is generated).

**What a chunk can still meet after Lode** (the analyst and a researcher's sweep of the pack's 304 jars): the vanilla
post-processing of marked positions (excluded from cover and hosts), scheduled fluid ticks (fluid cannot replace a block
that blocks motion), random ticks (lava lighting flammable blocks: excluded), mobs (endermen: holdable blocks excluded;
Enderman Overhaul's cave endermen hold stone and deepslate: left as play, the author's choice of 2026-12-13), silverfish
(infested blocks excluded), players. Not read: Streams Reflowing's chunk-load listener (its classes are marked not for
analysis; it carves near the surface, by its own description) and Twilight Forest's transformer of `ChunkStatusTasks`.
