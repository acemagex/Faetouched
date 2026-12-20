# Heddle 0.9.0: the signatures sketch (phase 2b, segment 1)

On paper first: what backlog item B-136 builds Heddle 0.9.0 from, the server half of what Stint needs from Heddle ([Stint's contract](../../../knowledge/apis/suite-stint.md), "What Heddle gains", the table for 0.9.0: H1, H2, H3, H4, H8, H9). Heddle 0.10.0, the client half (H5 props and picking, H6 face drawing, H7 the effect slot), is not here.

**Since the build** (2026-12-11): the author ruled out the server-side mixin for a fluid spreading (a held zone that is disturbed fails its stint instead, `5f10ac09` on `main`), so section 7's `canSpreadTo` row and the common mixin config are not built, and the build's rule 4 stands; how Stint notices a change to a held zone is in section 7. The test describer's command is `/heddledescribe`, a client command of its own beside `/heddlecue`, not a subcommand of the server's `/heddle`.

**Second version** (2026-12-10), the one the build follows. The first (`80f38f68`) was reviewed (FAIL, eleven findings) and checked by an analyst against Stint's contract, Heddle 0.8.0 and the game (`reference/research/2026-12-10-heddle-09-sketch-check.md`, twenty-two findings, none the author's to decide); this version applies all of them. H8 (section 9) was built as `6958f95d` before this version, from the first, which section 9 already matched.

**Authorities, in order:** the author's answers at the head of Stint's contract and at the head of its section "The author's choices" (C1 to C7, 2026-12-10), which win where the body differs; Stint's contract; Heddle's contract and Heddle 0.8.0 as built (this folder's pages and `src/`); the build's rules in `suite/README.md`. Where this page proposes, it says so; every point the contracts leave open is numbered in section 12.

**Every claim about the game** cites a class read on 2026-12-10 from the sources jar of NeoForge 21.1.265's patched game (the main folder's `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`, Mojang names).

**The rules kept from 0.7.0:** an interface a mod implements gains only `default` methods, one only Heddle implements may gain abstract ones, and each new type says which it is; every method of an interface a mod implements takes one record (or nothing, or one primitive or string, as `TargetView.number(String)` does: a lookup by name, not a callback that may grow); the cases of a sealed type marked **frozen** change only with a major version, so a caller may switch over them without a default; a sealed type not marked frozen needs a default branch.

## 1. The shape in one paragraph

Heddle 0.9.0 gives every suite mod **kinds of target** (`TargetKind`, registered like rule types): a kind reads its settings from a mod's data file into a `TargetSpec`, which turns what a player touched (a block face, an entity, a staked box) into a `Target` with a fixed `TargetIdentity`, says whether it is still there without loading a chunk, lists its live numbers and its anchors, and harvests it or hands it off. Three kinds ship: `heddle:block_blob` (a flood fill through blocks of a tag, `BlobFill`, never loading a chunk), `heddle:zone` (a staked box) and `heddle:entity` (one entity, by UUID). **Anchors** (`Anchor`: a point on a block face, a point in a zone, a point in an entity's own frame) have one stored and one sent form, with a type tag and a format number, so a record written now holds entities. An **activity can follow an entity or cover an area** (`ActivityAnchor.following`, `ActivityAnchor.around`). A rule's context gains **a target** (`RuleContext.target()`, a `TargetView`), read by the quantity **`heddle:target_number`**. Heddle's **touch guards** are now asked from the game's own events too (origin `GAME`): a player's break, the blocks an explosion would take, a block placed and a fluid spreading, with a new touch kind `PLACE`. A **break through `PlayerActions` may take a block of destroy speed -1** that the asking mod says it protects, **and may break with no tool.** A **describer per data component type** lets one mod show another mod's values in that mod's own words and colours, naming neither. And **a mod's note on the unused right-click is one `long`**, so no note can be big: `UnusedUseNotes`, its limit and its warnings go, the payload and the network version change, and Knack ships a release built against it. H9 (timed input's "beyond the next beat" on real time) is built only if the lag row shows the fault.

## 2. What the game does, read from its classes

### G1. A player's break (`ServerPlayerGameMode.destroyBlock`, `CommonHooks.fireBlockBreak`)

- `destroyBlock(pos)` posts `BlockEvent.BreakEvent` first (`CommonHooks.fireBlockBreak`, which pre-cancels it when the main-hand stack is not empty and `Item.canAttackBlock` says no, when `Player.blockActionRestricted`, and for a `GameMasterBlock` the player may not use) and returns false if it is cancelled, after sending the client the block back. `blockActionRestricted` refuses an empty main hand in adventure mode (`Player.java` 212-222), so a no-tool break always fails there.
- **Nothing on its path refuses a destroy speed of -1** (the only read is `Item.mineBlock`'s `getDestroySpeed() != 0`, to decide a held tool's wear). After the event: a `GameMasterBlock` check, `blockActionRestricted`, `Block.playerWillDestroy`, then in creative `removeBlock` and true; otherwise the main-hand stack and a copy of it, `BlockState.canHarvestBlock(level, pos, player)` (NeoForge; by default `EventHooks.doPlayerHarvestCheck`: `!requiresCorrectToolForDrops() || player.hasCorrectToolForDrops(state)`, then `PlayerEvent.HarvestCheck`), `ItemStack.mineBlock` (nothing on an empty stack), `removeBlock` (`BlockState.onDestroyedByPlayer`, then `Block.destroy`), and `Block.playerDestroy` with the copied stack when the block could be harvested and was removed. The loot table's tool is that copied stack.
- The destroy speed is read only on the way to `destroyBlock` (`handleBlockBreakAction`, `incrementDestroyProgress`), which Heddle's break does not take. So **a block of destroy speed -1 passes through `destroyBlock` whole, by this reading**; H3's first test confirms it in the game (section 6).
- With the main hand empty for the call, `mineBlock` takes no wear and `canAttackBlock` is not asked; and **only a block that does not set `requiresCorrectToolForDrops` drops anything**, rolled with an empty tool (no enchantment applies): for one that sets it, `canHarvestBlock` is false with an empty hand (`Player.hasCorrectToolForDrops`), so `destroyBlock` removes it and skips `Block.playerDestroy`, and no loot rolls at all.

### G2. Explosions (`ExplosionEvent.Detonate`)

- Posted after the explosion has worked out the blocks and entities it affects; `getAffectedBlocks()` is the live list the explosion goes on to destroy, so removing a position spares it. `Explosion.getIndirectSourceEntity()` names who caused it (a player who lit TNT), when anyone did.

### G3. Placing a block (`BlockEvent.EntityPlaceEvent`, `EntityMultiPlaceEvent`, `FluidPlaceBlockEvent`)

- `EntityPlaceEvent` (cancellable) is posted for a block an entity places (a player, an enderman, a snow golem; `getEntity()` may be null), `EntityMultiPlaceEvent` for several at once (a bed, a door), each position in `getReplacedBlockSnapshots()`. Cancelling it puts the old block back. **For a non-player `getPlacedBlock()` is the block before placement** (`BlockEvent.java` 104-110 reads the snapshot's stored state; the enderman posts before it places, `EnderMan.java` 484-485), so only a player's placement says what is placed. A dispenser placing a block (`ShulkerBoxDispenseBehavior` calls `BlockItem.place` directly) and any mod calling `BlockItem.place` post nothing.
- `FluidPlaceBlockEvent` is posted when a fluid makes a block (lava and water making stone, cobblestone, obsidian; fire from lava). **It is cancellable in type, but the cancel is ignored:** `EventHooks.fireFluidPlaceBlockEvent` (447-451) returns `getNewState()` whatever `isCanceled()` says, and every caller places that state (`FluidInteractionRegistry` 132, `LavaFluid` 90, 105, 209). So a refusal sets the new state back to the original. Lava beside water then stays lava (the fizz still plays, and it is not rescheduled to tick until a neighbour changes); fire from lava leaves the air as air.

### G4. A fluid spreading (`FlowingFluid.spread`, `spreadTo`, `canSpreadTo`)

- **There is no NeoForge event for a fluid flowing into a new block**: the only fluid events are `CreateFluidSourceEvent` (in `event/level/block/`) and `BlockEvent.FluidPlaceBlockEvent` (in `BlockEvent.java`). Every downward and sideways spread asks `protected boolean FlowingFluid.canSpreadTo(BlockGetter, BlockPos from, BlockState fromState, Direction, BlockPos to, BlockState toState, FluidState toFluid, Fluid)` first; false stops that spread; nothing in vanilla or NeoForge overrides it (`LavaFluid` and `BaseFlowingFluid` override `spreadTo` only). So H2 needs a mixin on it, the first common mixin in Heddle: Heddle's one mixin config (`heddle.mixins.json`) has the package `dev.acemagex.heddle.client.mixin` and `required: false`, and a config has one package, so the common mixin gets a config of its own (section 7). It runs often: what it asks must be cheap. The pack's StreamsReflowing 2.17.5 ships a `FlowingFluidMixin` (seen by name only; its classes ask not to be analysed), so the fluid row runs with the pack's mods.
- A bucket emptied into a block (`BucketItem.emptyContents`) is neither a placement event nor a spread; see section 12, point 6.

### G5. Entities and dimensions (`ServerLevel.getEntity(UUID)`, `Entity.RemovalReason`)

- `ServerLevel.getEntity(UUID)` looks only at entities loaded in that level and never loads a chunk. An entity that changes dimension is made again in the new level with the same UUID (`Entity.changeDimension`), and the old one is removed with `RemovalReason.CHANGED_DIMENSION`. `RemovalReason.shouldDestroy()` is true only for `KILLED` and `DISCARDED`, false for `UNLOADED_TO_CHUNK`, `UNLOADED_WITH_PLAYER` and `CHANGED_DIMENSION` (B-133's reads, `reference/research/2026-12-10-stint-record-and-clock-reads.md`).

## 3. Kinds of target and anchors (H1)

### Types (`dev.acemagex.heddle.api`)

```java
/** Implemented by mods: may only gain default methods. Registered in RegisterHeddleEvent.targetKind. */
@FunctionalInterface
public interface TargetKind {
    /** Reads one target file's settings (the kind's own keys only). Any thread, as a rule type's parse. */
    DataResult<TargetSpec> parse(TargetSettings settings);
}

/** What a kind is handed to parse: its own ID, the settings object, and a rule reader for any rules inside. The object holds
 *  only the kind's own keys (Targets.read leaves out "kind" and the caller's keys), so a kind refuses a key it does not know. */
public record TargetSettings(ResourceLocation kind, JsonObject json, RuleReader reader) { }

/**
 * A kind with its settings: what a target file becomes. Implemented by mods (the kind's author): may only gain default
 * methods. Every method is called on the server thread and must never load a chunk.
 */
public interface TargetSpec {
    ResourceLocation kind();
    /** What a touch makes of this spec. */
    TargetFound find(FindContext ctx);
    /** Whether the target is still there. UNKNOWN while what it needs to look at is not loaded. */
    StillThere stillThere(TargetQuery query);
    /** Numbers the kind works out live (a blob's "size", a zone's "area"). Default: none. */
    default Map<String, Double> numbers(TargetQuery query) { return Map.of(); }
    /** Points props and drawings may use, worked out now (a blob's exposed faces). Default: none. */
    default List<Anchor> anchors(TargetQuery query) { return List.of(); }
    /** Takes the target: breaks, gives or hands off. Default: nothing happens. */
    default Harvest harvest(HarvestContext ctx) { return Harvest.NOTHING; }
}

public record FindContext(ServerLevel level, Optional<ServerPlayer> player, Touched touched) { }
public record TargetQuery(MinecraftServer server, Target target) { }        // level(): the identity's, if it has one
/** Every kind's harvest refuses (all of it counted in refused) when the player's level is not the target's: H3 breaks in
 *  the player's level, so a harvest from another dimension would break the same coordinates there. An entity kind checks
 *  its entity's level the same way. */
public record HarvestContext(ServerPlayer player, Target target, ResourceLocation cause) { }

/** What was touched. Not frozen: a switch over it needs a default. */
public sealed interface Touched {
    record Block(BlockPos pos, Direction face, Vec3 hit) implements Touched { }
    record OfEntity(Entity entity) implements Touched { }
    record Box(BoundingBox box) implements Touched { }      // a zone staked by the caller
}

/** Frozen. */
public sealed interface TargetFound {
    record Found(Target target) implements TargetFound { }
    record Refused(Component reason) implements TargetFound { }   // this spec's, but not now ("too large", "move closer")
    record NotThis() implements TargetFound { }                   // not this spec's at all (another block)
}

/** Frozen. */
public enum StillThere { THERE, GONE, UNKNOWN }

/** What a target is, as found: its identity, for a blob its members (lowest first, the first the identity's position),
 *  and the kind's own data (a tree's root and species, a fall's direction; empty by default, at most 1,024 bytes as NBT).
 *  Immutable. */
public record Target(TargetIdentity identity, List<BlockPos> members, CompoundTag data) {
    public Target(TargetIdentity identity, List<BlockPos> members);   // no data
    public static final int MAX_MEMBERS = 4096;
    public static final Codec<Target> CODEC;                                      // the record file; "data" optional
    public static final StreamCodec<RegistryFriendlyByteBuf, Target> STREAM_CODEC; // summaries; members bounded on decode
}

/** Fixed when a target is first found. dimension is empty for an entity's identity (section "Identity"). */
public record TargetIdentity(ResourceLocation kind, Optional<ResourceKey<Level>> dimension, TargetId id) {
    public static final Codec<TargetIdentity> CODEC;
    public static final StreamCodec<ByteBuf, TargetIdentity> STREAM_CODEC;
    /** A string key, stable across saves: for an activity's key and for logs. */
    public String asKey();
}

/** Frozen. */
public sealed interface TargetId {
    record AtBlock(BlockPos pos) implements TargetId { }           // a blob: its lowest member
    record Zone(BlockPos corner, Vec3i size) implements TargetId { }   // a zone: its minimum corner and size, as staked (the contract's form)
    record OfEntity(UUID uuid) implements TargetId { }             // an entity
}

/** Not frozen (a line or edge anchor is likely in 0.10.0): a switch over it needs a default branch (skip it, log once).
 *  Every anchor is read against its target (a zone point needs the zone's corner). */
public sealed interface Anchor {
    int FORMAT = 1;
    record Face(BlockPos pos, Direction face, float u, float v) implements Anchor { }        // u, v in [0, 1]: "Anchors, stored and sent"
    record ZonePoint(Vec3 offset, Direction normal) implements Anchor { }                    // offset from the zone's minimum corner
    record EntityPoint(UUID uuid, int part, Vec3 local, Vec3 normal) implements Anchor { }  // part -1: the entity itself
    Codec<Anchor> CODEC;                                   // { "type": "face"|"zone"|"entity", "format": 1, ... }
    StreamCodec<ByteBuf, Anchor> STREAM_CODEC;             // a type byte, a format byte, the fields
}

/** Harvest's answer. drops: given to the player, the rest falling at their feet, by the caller. */
public record Harvest(List<ItemStack> drops, int experience, List<Target> handedOff, int refused) {
    public static final Harvest NOTHING;
}

/** A target as a rule sees it. Implemented by mods (Stint, over its record) and by Heddle (TargetView.of). */
public interface TargetView {
    TargetIdentity identity();
    OptionalDouble number(String name);
    default Set<String> numberNames() { return Set.of(); }
    static TargetView of(TargetIdentity identity, Map<String, Double> numbers);
}

/** Implemented by Heddle only. HeddleApi.targets(). */
public interface Targets {
    Set<ResourceLocation> kinds();
    Optional<TargetKind> kind(ResourceLocation id);
    /** Reads a target file's object: its "kind", then that kind's parse with every key but "kind" and callerKeys (the
     *  calling mod's own keys, such as Stint's format, numbers, sequence). Works whether the caller nests the kind's
     *  settings or keeps them flat. */
    DataResult<TargetSpec> read(JsonObject json, Set<String> callerKeys, RuleReader reader);
    /** The entity of an entity identity, wherever it is loaded now, across the server's levels; never loads a chunk. */
    Optional<Entity> entity(MinecraftServer server, UUID uuid);
    /** Where an anchor is in the world now, against its target; empty when that is not loaded. */
    Optional<Vec3> position(MinecraftServer server, TargetIdentity target, Anchor anchor);
}

/** Implemented by an entity class (optional): its own frame for entity anchors, exact where vanilla's synced rotations are
 *  not. Either side; one record argument. */
public interface AnchorFrame {
    Frame anchorFrame(FrameQuery q);                 // FrameQuery(float partialTick)
    record Frame(Vec3 origin, Quaternionf rotation) { }
}

/** The flood fill (piece 1). Pure: it reads through the probe, so plain tests need no game. */
public final class BlobFill {
    public enum Reach { FACES, EDGES, CORNERS }          // 6, 18 or 26 neighbours
    /** Answers a position's state, or null when its chunk is not loaded (it must not load one). Implemented by callers (a
     *  kind, a test); one position, a primitive-like lookup, so it takes no record. */
    @FunctionalInterface public interface Probe { @Nullable BlockState at(BlockPos pos); }
    /** Frozen. */
    public sealed interface Result {
        record Complete(List<BlockPos> members) implements Result { }    // lowest first: (y, then x, then z)
        record TooLarge(int limit) implements Result { }
        record Unloaded(BlockPos at) implements Result { }
        record NotAMember() implements Result { }
    }
    public static Result fill(BlockPos start, Probe probe, Predicate<BlockState> member, int maxSize, Reach reach);
    /** A probe over a level that never loads a chunk (Level.isLoaded first, as Subject's live block). */
    public static Probe probe(Level level);
    /** The lowest of some positions, by y, then x, then z: a blob's identity. */
    public static BlockPos lowest(Collection<BlockPos> positions);
}
```

`HeddleApi` gains `targets()`; `HeddleApi.Services` and `RegisterHeddleEvent.Registrar` (Heddle-only) gain `targets()` and `targetKind(id, kind)`; `RegisterHeddleEvent` gains `targetKind(ResourceLocation, TargetKind)`, the ID in the registering mod's namespace, a second one under one ID throwing.

### The three kinds Heddle ships

| Kind | Settings | `find` | Identity | Still there | Numbers | Anchors | Harvest |
|---|---|---|---|---|---|---|---|
| `heddle:block_blob` | `blocks`: a block ID, `#tag` or list of them (blocks harvested with no tool must not set `requiresCorrectToolForDrops`, G1); `max_size` (1 to 4,096, default 64); `reach`: `faces` (default), `edges`, `corners`; `unbreakable`: whether the harvest may take members of destroy speed -1 (default false, so a file naming bedrock does not make bedrock harvestable unless it says so) | a `Touched.Block` on a member: `BlobFill` from it; `Complete` gives `Found`, `TooLarge` and `Unloaded` give `Refused` ("too large"; "move closer: part of it is not loaded"), a non-member `NotThis` | `AtBlock(lowest member)` in the level's dimension | every member is still one of `blocks`: `GONE` at the first that is not, `UNKNOWN` if any member's chunk is not loaded | `size` | a `Face` at the centre (0.5, 0.5) of every member face whose neighbour is not a member and not a full solid face (`isFaceSturdy`), worked out now | refused whole when the player is in another dimension; else breaks every member through H3, as the player, at any distance, with no tool, members of destroy speed -1 allowed only with `unbreakable`, drops collected; members that refuse are counted in `refused` |
| `heddle:zone` | `max_size`: `[x, y, z]` (each 1 to 64, default `[16, 8, 16]`); `ground`: an optional condition | a `Touched.Box` within `max_size` whose `ground` holds at every position of its bottom layer (the condition asked with that position and block in the context); else `Refused` with the condition's reason; any other touch `NotThis` | `Zone(min corner, size)` in the level's dimension | `ground` still holds at the bottom layer; `UNKNOWN` if any of it is not loaded | `area` (x times z), `volume` | none in 0.9.0 (the zone's surface points are H6's, where they are drawn) | nothing: the contract's "give items" is the stint's yield (Stint's outcomes), and "return the zone" is the guard lifting with the record, both Stint's; the kind breaks and hands off nothing |
| `heddle:entity` | `entities`: an entity type ID, `#tag` or list | a `Touched.OfEntity` of one of `entities`, not a player | `OfEntity(uuid)`, no dimension | `THERE` if `Targets.entity` finds it; else `UNKNOWN` (unloaded, or between dimensions); `GONE` only from the caller's own removal notice (below) | none | none (a mod's kind adds them) | nothing |

- **Members are lowest first**, so `members.get(0)` is the identity's position and two fills from any two members of one blob are equal lists (the JUnit test, across a chunk border).
- **An entity's "gone for good" is the caller's to see:** an entity removed with `shouldDestroy()` (killed, discarded) leaves no trace a later `stillThere` can tell from an unloaded one. Stint listens to `EntityLeaveLevelEvent` and ends the record when `getRemovalReason().shouldDestroy()`; `heddle:entity`'s `stillThere` never answers `GONE` itself. Section 12, point 3.
- **Checks the types make:** `TargetIdentity` refuses a dimension on an entity id and its absence on any other (the codec refuses, the constructor throws); `Target` with an `AtBlock` identity needs members, lowest first, the first equal to the id's position; at most `MAX_MEMBERS`; `BlobFill`'s `Complete` holds at most `maxSize` members and `TooLarge` comes on finding member `maxSize + 1`; `TargetQuery.level()` is empty (and `stillThere` answers `UNKNOWN`) when the identity's level is not loaded; `asKey()` is at most 256 characters (an activity key carried by `TimedPayloads.Start.MAX_KEY`; real keys run 60 to 100), tested at the longest.
- **Drawn numbers** (Richness, `random` once) are not the kind's: the target file's `numbers` are Stint's, evaluated by Stint with Heddle's quantities, with the context's `target` set so a drawn number may read `size`.

### Identity

- `TargetIdentity` is `{ "kind", "dimension"?, "id" }` as Stint's contract fixes it, with two refinements proposed here: **`id` carries its own type tag** (`{ "type": "block", "pos": <long> }`, `{ "type": "zone", "corner": [x, y, z], "size": [x, y, z] }` (the contract's corner and size), `{ "type": "entity", "uuid": <int array> }`), since a mod's kind may use any of the three and a reader must not need the kind to read it; and **an entity's identity has no `dimension`**, since a UUID is unique across dimensions and an entity target that changes dimension must keep one identity (the contract's own reason for one file, not one per dimension). Section 12, point 1.
- `asKey()`: `<kind>|<dimension or ->|b:<x>,<y>,<z>` / `z:<corner>+<size>` / `e:<uuid>`, used as an activity's key.

### Anchors, stored and sent

- Stored (`Anchor.CODEC`, in Stint's record file): `{ "type": "face", "format": 1, "pos": <long>, "face": "north", "u": 0.5, "v": 0.5 }`, `{ "type": "zone", "format": 1, "offset": [x, y, z], "normal": "up" }`, `{ "type": "entity", "format": 1, "uuid": <int array>, "part": -1, "local": [x, y, z], "normal": [x, y, z] }`. A missing `format` reads as 1; a higher one is refused with its number (a record written by a newer Heddle is not misread).
- Sent (`Anchor.STREAM_CODEC`): a type byte, a format byte, then the fields (a face: 8 + 1 + 4 + 4 bytes after the two).
- **A face's u and v** (fixed now, since stored): as a texture on that face appears from outside, upright, u left to right and v top to bottom, with (0, 0) the top left: north `(1 - u, 1 - v, 0)`, south `(u, 1 - v, 1)`, west `(0, 1 - v, u)`, east `(1, 1 - v, 1 - u)`, up `(u, 1, v)`, down `(u, 0, 1 - v)`, in block-local coordinates. A plain test holds each face's corners.
- **The entity frame** (fixed now, since H5 draws in it): the entity's own frame. An entity class that implements `AnchorFrame` gives its origin and rotation (a quaternion) itself, so a log syncs its exact orientation; otherwise origin at the entity's position (or its part's, for `part` 0 or more, `Entity.getParts()`), turned by yaw about y (a `LivingEntity`'s body yaw `yBodyRot`, which is what is drawn; any other entity's `getYRot()`), then pitch (`getXRot()`, which vanilla clamps to plus or minus 90) about the turned x; yaw 0 faces +z and grows clockwise seen from above, as vanilla's. `local` in blocks, `normal` a unit vector. Vanilla sends rotations in 1/256 of a turn (`ServerEntity`), about 0.25 block off at the end of a 10-block log, which is why `AnchorFrame` exists. A sub-part (the critiques' fourth anchor) is a `part` index with a point in it. A plain test pins the signs.

### The rule's target, and `target_number`

- `RuleContext` gains `Optional<TargetView> target()`; the builder gains `target(@Nullable TargetView)`; a focus and `toBuilder()` keep it. Optional, as every field but the level.
- **`heddle:target_number`**: `{ "type": "target_number", "name": "size", "default": 0 }`. Its value is `ctx.target().number(name)`, else `default` (0 when left out): with no target, and with a target lacking the name. Answers on a client (it reads only the context). `name` is 1 to 64 characters of `a-z`, `0-9`, `_`. Schema: in `rule.schema.json`; typings: none (no script surface changes).

### An activity that follows an entity or covers an area

- `ActivityAnchor` gains two components, `Optional<UUID> entity` and `Optional<BoundingBox> area`, with the old two-argument constructor kept (no entity, no area), and two factories: `ActivityAnchor.following(Entity entity)` (its level's dimension, its block position now, its UUID) and `ActivityAnchor.around(ResourceKey<Level> dimension, BoundingBox area)` (the area's centre as the position). Both in one change, since each is a change to the same record and saved form.
- **The arbiter's distance:** to an anchor with an entity, looked up in the player's own level by UUID (`ServerLevel.getEntity`); not there (another dimension, unloaded, gone) is NaN, as another dimension is today, so a kind with `maxDistance` ends the activity (`EndReason.TOO_FAR`, the frozen case 0.7.0 already has). To an anchor with an area, the distance to the box (0 inside), so a long vein or a wide plot keeps its session wherever the player works it. Otherwise as in 0.8.0 (to the block's centre).
- Saved and sent: the player's activities file gains an optional `"entity"` (UUID) and an optional `"area"` (`{ "min": [x, y, z], "max": [x, y, z] }`) on an anchor, and `schemas/activities.schema.json`'s anchor (`additionalProperties: false`) gains both; format stays 1 (an older file has neither). An 0.8.0 Heddle reading a 0.9.0 file drops them, which only matters if the author downgrades.

## 4. Stint's calls, written against it

Stint itself is segment 3; these calls show the signatures carry it.

```java
// Registration (Stint's constructor)
modBus.addListener(RegisterHeddleEvent.class, e -> {
    e.touchGuard(id("targets"), guard::mayTouch);                        // H2: GAME and SUITE
    e.activityKind(id("session"), ActivityRules.builder().priority(20)
            .claims(Set.of(HEDDLE_ATTACK, HEDDLE_BEAT)).survivalOnly().idleTicks(200).maxDistance(8).build(), sessions);
});

// A target file is read on reload: Stint reads its own keys (format, numbers, sequence), Heddle the kind.
DataResult<TargetSpec> spec = HeddleApi.targets().read(json, Set.of("format", "numbers", "sequence"), HeddleApi.rules(registries));

// The mark: a right-click on a block (UnusedUseEvent at EventPriority.HIGH, before Knack's NORMAL). Stint tries its
// target files' specs in a fixed order until one answers other than NotThis (a spec's blocks are inside it).
// The record stores which target file it came from, so the spec is found again after a reload or restart.
Optional<Record> known = records.byMember(level.dimension(), hit.getBlockPos());      // the record's members decide
if (known.isEmpty()) {
    TargetFound f = spec.find(new FindContext(level, Optional.of(player), new Touched.Block(pos, face, hit.getLocation())));
    switch (f) {
        case TargetFound.Found found -> {
            Target t = found.target();
            Map<String, Double> live = spec.numbers(new TargetQuery(server, t));       // size
            RuleContext ctx = RuleContext.of(level).actor(player).position(pos)
                    .target(TargetView.of(t.identity(), live)).build();
            double richness = numbers.get("richness").value(ctx);                       // drawn once, kept
            records.add(t, live, Map.of("richness", richness));
        }
        case TargetFound.Refused r -> player.displayClientMessage(r.reason(), true);
        case TargetFound.NotThis n -> { return; }                                       // not handled: a knack may take it
    }
    e.setHandled();
}

// A quantity in a step (the spike count): target_number reads the record's view.
int spikes = (int) step.count().value(RuleContext.of(level).target(record.view()).build());

// The session: following an entity target, around a blob's or a zone's box.
ActivityAnchor at = switch (record.identity().id()) {
    case TargetId.OfEntity e -> ActivityAnchor.following(HeddleApi.targets().entity(server, e.uuid()).orElseThrow());
    case TargetId.Zone z -> ActivityAnchor.around(dim, BoundingBox.fromCorners(z.corner(), z.corner().offset(z.size()).offset(-1, -1, -1)));
    case TargetId.AtBlock b -> ActivityAnchor.around(dim, BoundingBox.encapsulatingPositions(record.target().members()).orElseThrow());
};
HeddleApi.activities().begin(player, BeginRequest.of(id("session"), record.identity().asKey()).anchor(at));

// Still there: when a member's chunk loads and when the target is touched.
if (spec.stillThere(new TargetQuery(server, record.target())) == StillThere.GONE) records.end(record, StintEnd.TARGET_GONE);   // Stint's own end reasons

// Exposed faces, live, for spikes (segment 4).
List<Anchor> faces = spec.anchors(new TargetQuery(server, record.target()));

// The guard: no player, deployer, explosion or placement touches a vein block or a held zone; Stint's own harvest may.
Verdict mayTouch(TouchQuery q) {
    Optional<Record> r = records.byMember(q.level().dimension(), q.pos());
    if (r.isPresent() && q.origin() == TouchOrigin.SUITE && q.asker().equals(id("harvest"))) return Verdict.yes();
    if (r.isPresent() && (q.kind() == TouchKind.BREAK || q.kind() == TouchKind.PLACE)) return Verdict.no(Component.translatable("stint.guard.vein"));
    if (q.kind() == TouchKind.PLACE && heldZones.contains(q.level().dimension(), q.pos())) return Verdict.no(Component.translatable("stint.guard.plot"));
    return Verdict.yes();
}

// The harvest (heddle:block_blob breaks through H3 with cause stint:harvest).
Harvest h = spec.harvest(new HarvestContext(player, record.target(), id("harvest")));
for (ItemStack s : h.drops()) if (!player.getInventory().add(s)) player.drop(s, false);
```

The vein's Jade line (H4): Heddle never applies an outcome on a client (`BoundRules`, since 0.2.0), so **the server builds the preview**: when the record is made or its numbers change, Stint runs the yield's outcomes (`qualia:set_quale_from_number` with `target_number`) on a copy of the yield's item and sends that stack in the target's summary (inside its 8 KiB cap); the client asks `HeddleApi.describers().describe(stack, ...)` for its lines, and Qualia's describer answers in Qualia's colours. Stint names no Qualia class; Qualia registers its describer in a later release (section 12, point 7).

## 5. The Dynamic Trees compatibility mod's two kinds, written against it

Not built in 2b; written here because they test H1's shape ("Woodcutting, on paper").

```java
// A standing tree: a kind of its own on Dynamic Trees' tree walker (not BlobFill: branches are not one tag).
final class TreeKind implements TargetKind {
    public DataResult<TargetSpec> parse(TargetSettings s) { return DataResult.success(new TreeSpec(s.kind(), readSpecies(s.json()))); }
}
final class TreeSpec implements TargetSpec {
    public TargetFound find(FindContext c) {
        if (!(c.touched() instanceof Touched.Block b) || !isBranch(c.level(), b.pos())) return new TargetFound.NotThis();
        BlockPos root = rootOf(c.level(), b.pos());                      // DT's own walk; refuses if a part is unloaded
        List<BlockPos> branches = walk(c.level(), root);                // lowest first: BlobFill.lowest gives the identity
        return new TargetFound.Found(new Target(new TargetIdentity(kind(), Optional.of(c.level().dimension()),
                new TargetId.AtBlock(BlobFill.lowest(branches))), branches));
    }
    public StillThere stillThere(TargetQuery q) { /* every member still a branch of the same tree, UNKNOWN if unloaded */ }
    public List<Anchor> anchors(TargetQuery q) { /* a Face on each branch tip and leaf cluster in reach */ }
    public Harvest harvest(HarvestContext c) {
        // (refused first when the player is not in the tree's dimension, as every kind's harvest)
        // felling hands off a log entity instead of dropping items; the tree's root and species could ride in Target.data
        FelledLog log = fell(c.player(), c.target());                    // DT's destroyBranchFromNode, then the suite's log entity
        return new Harvest(List.of(), 0, List.of(new Target(new TargetIdentity(LOG_KIND, Optional.empty(),
                new TargetId.OfEntity(log.getUUID())), List.of())), 0);
    }
}

// A felled log: an entity kind of its own, so its numbers and anchors are the log's.
final class LogSpec implements TargetSpec {
    public TargetFound find(FindContext c) {
        return c.touched() instanceof Touched.OfEntity e && e.entity() instanceof FelledLog
                ? new TargetFound.Found(new Target(new TargetIdentity(kind(), Optional.empty(), new TargetId.OfEntity(e.entity().getUUID())), List.of()))
                : new TargetFound.NotThis();
    }
    public StillThere stillThere(TargetQuery q) {
        return HeddleApi.targets().entity(q.server(), uuid(q)).isPresent() ? StillThere.THERE : StillThere.UNKNOWN;
    }
    public Map<String, Double> numbers(TargetQuery q) { return Map.of("wood", log(q).woodVolume()); }
    public List<Anchor> anchors(TargetQuery q) {   // the surviving branches, in the log's own frame: they move with it
        return log(q).branches().stream().map(b -> (Anchor) new Anchor.EntityPoint(uuid(q), -1, b.local(), b.normal())).toList();
    }
    public Harvest harvest(HarvestContext c) {      // bucking: the log becomes shorter logs, each a new target
        return new Harvest(List.of(), 0, buck(c).stream().map(LogSpec::targetOf).toList(), 0);
    }
}
```

What the felled log's session needs (`ActivityAnchor.following(log)`) and its record's survival across chunk unloads and dimension changes (an entity identity with no dimension, `Targets.entity` across levels) are both above; what it draws is H5's and H6's.

## 6. A break that may take an unbreakable block, and breaking with no tool (H3)

```java
public final class BreakRequest {
    // kept: of, anyTool, anyDistance, maxHardness, collectDrops and their readers
    /** Break with the main hand empty for the call: the loot rolls with no tool (a block that sets
     *  requiresCorrectToolForDrops then drops nothing, G1), the tool takes no wear, and Heddle's own right-tool check
     *  (anyTool) is skipped. The stack is put back after the break, whatever happens. */
    public BreakRequest noTool();
    /** Do not refuse a block of destroy speed -1 that this test accepts: the blocks the asking mod protects (for the
     *  block blob, its own blocks, and only when its file says unbreakable: true). */
    public BreakRequest allowUnbreakable(Predicate<BlockState> protectedByAsker);
    public boolean toolUsed();                              // default true
    public Optional<Predicate<BlockState>> unbreakableAllowed();
}
```

- **How `noTool` runs:** `breakBlock` takes the main-hand stack out of the inventory slot (`Inventory.items.set(selected, EMPTY)`, with no event), runs `destroyBlock` (G1), and puts the stack back in a `finally`: into the slot if it is still empty, and otherwise (a listener inside the call put something there, an auto-pickup on `BreakEvent` or `BlockDropsEvent`) the stack goes to the inventory, or falls at the player's feet, so nothing is overwritten. If the player died inside the call (a block whose break kills) and keepInventory is off, the stack falls where the player is, since a dead player's inventory is not carried to the respawned one (`ServerPlayer.restoreFrom`). Nothing outside the call sees the empty hand: the inventory's changes are sent and equipment changes noticed only on the player's next tick, when the stack is back.
- **How `allowUnbreakable` runs:** the refusal of destroy speed -1 is skipped for a block the predicate accepts; every other check stays, and the `BreakEvent` still fires. A maximum hardness, if set, is not applied to such a block.
- **The first tests** (test world rows; no test block, so no registry entry that exists only under a switch): `minecraft:bedrock` broken through `breakBlock` with `noTool().allowUnbreakable(is bedrock).anyDistance().collectDrops()` comes back `Broken` and the position is air (destroy speed -1 passes through `destroyBlock` whole); and an ordinary block with no tool requirement broken with `noTool().collectDrops()` gives its loot with an empty tool, the held stack back in its slot, unchanged, with no wear (the drop path, which reads no hardness). If `destroyBlock` does not run whole on bedrock, H3 becomes Heddle's own break path (event, `playerWillDestroy`, `onDestroyedByPlayer`, `Block.dropResources` with an empty tool), and this page is revised. The vein block gets its own row in segment 5.
- A creative player's break removes the block with no drops (G1), so a harvest for a creative player gives nothing; Stint's segment says what it wants there.

## 7. Guards from the game's events (H2)

- `TouchKind` gains **`PLACE`** (a block placed, a fluid made or spread into a position).
- `TouchQuery` gains a seventh component, **`Optional<BlockState> placing`** (for `PLACE`, what would be there: the block a player places, the block a fluid makes, a fluid's own legacy block state even where the target would be waterlogged instead; empty for a non-player's placement, whose event names the block before it, G3), with the old six-argument constructor kept (no placing). A placement by a non-player entity reaches a guard as `TouchActor.None` (frozen), so a guard cannot tell an enderman from anything else.
- New `GameCauses` (constants, in the `api`): the asker for each `GAME` question, so a guard can tell them apart: `heddle:game/break`, `heddle:game/explosion`, `heddle:game/place`, `heddle:game/fluid`.

| Event (server levels only) | Question per position | On a refusal |
|---|---|---|
| `BlockEvent.BreakEvent`, at high priority, unless it is Heddle's own `breakBlock` at that position (already asked as `SUITE`) | actor the player (a stand-in included), `BREAK`, `game/break` | cancelled; the reason in the player's action bar (not for a `FakePlayer`) |
| `ExplosionEvent.Detonate` | actor the indirect source when it is a `ServerPlayer`, else none; `BREAK`, `game/explosion` | the position is taken off the affected list |
| `BlockEvent.EntityPlaceEvent` and `EntityMultiPlaceEvent` | actor the entity when a player, else none; `PLACE` with the placed state; `game/place`; every position of a multi-place | cancelled whole; the reason in the player's action bar |
| `BlockEvent.FluidPlaceBlockEvent` | actor none; `PLACE` with the new state; `game/fluid` | the new state set back to the original (a cancel is ignored, G3) |
| `FlowingFluid.canSpreadTo`, a mixin at its return, asked only when vanilla's answer is true and the getter is a `ServerLevel` | actor none; `PLACE` with the fluid's block state; `game/fluid` | false (no spread there) |

- **The common mixin's config:** `heddle.common.mixins.json`, package `dev.acemagex.heddle.mixin`, its class under `"mixins"` (both sides), declared in `neoforge.mods.toml`'s `[[mixins]]` beside the client config. A silent miss would leave held zones open to water, so Heddle logs at server start whether the injection applied (a flag the mixin's first call sets is not enough: the log line reads the mixin's own applied state through a static set at class load of the target), and a test row asserts it: water flowing toward a guarded zone stops at its edge, run with the pack's mods.
- **`mayTouch` for a suite `PLACE` question** (a mod asking before it places): the loaded position, then for a player `ServerLevel.mayInteract` and `blockActionRestricted`, as for `BREAK`; for no player the world border.

- **Not built (the author, 2026-12-11):** the `canSpreadTo` row and the common mixin config above. A held zone is not defended against a fluid spreading, a piston or a mod's `setBlock`; a change to it fails its stint. How Stint notices a change without a mixin: a fluid flowing into a block, like most block changes, calls `Level.setBlock` with the neighbour-update flag, and `Level.markAndNotifyBlock` then posts NeoForge's `BlockEvent.NeighborNotifyEvent` at that position (`blockUpdated`, `updateNeighborsAt`; read in the sources jar); Stint keeps its held zones' positions by chunk and ends a stint whose zone position changed. A change made without the neighbour flag is caught by the zone kind's `stillThere` when the target is next touched or its chunk loads.
- **The game's own checks** (`mayTouch`'s loaded position, spawn protection, the world border) are not asked for `GAME` questions: the game made them already.
- **Cost:** a guard is asked once per position: once per block an explosion would take, once per placement and per block a fluid makes. (The first version asked on every fluid spread too, through the mixin the author ruled out on 2026-12-11; with it gone, no question is asked per spread.)
- `TouchGuard`'s doc changes: guards are asked from the game's events too, with origin `GAME`. A guard that only meant suite actions checks `query.origin()`.
- **What H2 does not stop:** anything that removes or replaces a block without these events or `destroyBlock` (`Level.setBlock` from a mod, Create's drill and saw through `BlockHelper` with no player); a dispenser or a mod placing through `BlockItem.place`; a bucket emptied (section 12, point 6); and pistons, which fire NeoForge's cancellable `PistonEvent.Pre` that H2 does not listen to (the contract names breaks, explosions, placement and fluid only). For a vein those are closed by destroy speed -1 and the tags (Stint's contract, "What can remove a vein block"); for a zone, by the guard's scope being placement and fluid only.

### A held zone's watch (the author's rule, 2026-12-11)

A held zone is not defended; it is watched, and a disturbed zone fails its stint. Heddle notices and tells; the holder decides. Veins keep their guards (above). The garden's design (real blocks of the garden's own, a plot that stays after the stint, pests as entities) needs nothing else from Heddle.

- **Types** (`api`): `ZoneWatches` (`HeddleApi.zoneWatches()`, `watch(WatchRequest)`, at most `MAX_VOLUME` = 64 x 16 x 64 positions), `WatchRequest(owner, level, watched box, listener)`, `ZoneWatch` (`watched()`, `live()`, `setExpected(pos, state)`, `place(pos, state)`, `check()`, `stop()`), `ZoneWatchListener` (one method, `disturbed`), `ZoneDisturbance(watch, pos, expected, found, cause, Optional<Entity> by)`, `DisturbanceCause` (`PLAYER`, `EXPLOSION`, `FLUID`, `PISTON`, `MOB`, `UNKNOWN`; not frozen).
- **What is expected:** the watched box as it is when the watch starts (a position in an unloaded chunk as it is when the chunk loads, with no notice), changed only by the holder through `setExpected` or `place`. The position a holder changes through them is never a disturbance; `place` sets the block with the game's usual updates, so a watched neighbour that changes shape because of it (a wall connecting, grass turning snowy under placed snow) is reported, as `UNKNOWN`: a holder whose blocks react to their neighbours sets those too. The holder chooses the watched part: the board's layer, or the layer and the air above it.
- **How a change is seen:** at once, from `BlockEvent.NeighborNotifyEvent` (most block changes: a fluid flowing in, a block placed or broken, grass spreading); at the end of the tick, at every watched position one of the events below named (changes made without neighbour updates: a sheep grazing sets flag 2 only, a piston's moving blocks); by a slow check of the watched positions in loaded chunks, one budget of 1,024 positions a server tick shared by all watches in turn (for anything else, such as a mod's own `setBlock` with flag 2); and by `ZoneWatch.check()` when the holder acts. No check loads a chunk.
- **The cause:** remembered at the position from the event that came first, for the tick of the event and the next: `BreakEvent` and `EntityPlaceEvent` (a player: `PLAYER`; another entity: `MOB`), `ExplosionEvent.Detonate` (`EXPLOSION`, `by` whoever caused it, such as the player who lit the TNT, and empty for TNT nobody lit), `PistonEvent.Pre` (`PISTON`, every block the move touches, kept four ticks so the moved blocks' landing is covered; the structure is resolved only for a piston within reach of a watch), `FluidPlaceBlockEvent` (`FLUID`), `EntityMobGriefingEvent` (`MOB`, at the mob's position and the block below; those two are compared first, so an earlier change is not put on the mob). With no remembered cause, a fluid found where another fluid or none was expected is `FLUID`; anything else is `UNKNOWN`, a fluid's level changing or draining away included.
- **The limits of `MOB`:** the game asks about griefing every tick or two for many mobs, whatever they then do (for example a mob that can pick up items, such as a villager, fox or piglin; a snow golem; an enderman, whose take and leave goals ask before their random roll), so a change at such a mob's feet or the block below while it stands there is put on it. An enderman taking a block reaches beyond its feet, so the take is `UNKNOWN`; its placing is `MOB` (`EntityPlaceEvent`).
- **The check's turns:** the watch whose turn it is keeps it until it has been through its whole box once; so every watch is checked through once a round, and a round lasts the watches' total size divided by 1,024, in ticks (three 64 x 16 x 64 watches: about 10 seconds).
- **Cost when nothing is watched:** every listener returns at once.
- **One change, one notice:** after a notice the found state is what is expected there. A listener that throws is logged once and keeps its watch.
- **Entities are no intrusion:** nothing about an entity walking through, standing in or attacking the zone is watched. Pests are the garden's own entities.
- **Not saved:** a watch lives until `stop()` or the server stops; the holder watches again after a restart (it knows its zone from its own record) and compares what it expects itself on resume.
- **Refusing placement in a zone** is no longer Heddle's: a holder that wants it registers a `TouchGuard` for `PLACE` (off unless a holder does).
- **`TouchKind`** is open to new members (`PLACE` joined in 0.9.0); a guard switching over it needs a default branch. The same holds for `DisturbanceCause`.
- **Test rows** (H22): a pig walking through (no notice), the holder's own `place` (no notice), a block placed (`PLAYER`), a block broken (`PLAYER`), water poured beside (`FLUID`), TNT (`EXPLOSION`), grass spreading by random tick (`UNKNOWN`), a sheep grazing (`MOB`), each change giving one notice. A headless server runs no mob AI here, so the sheep's grazing is forced through `TestGrazing` (refused unless the test switch is on), which takes the same steps as vanilla's `EatBlockGoal` (the griefing check, flag 2).

## 8. A describer per data component type (H4)

```java
/** Implemented by mods: may only gain default methods. Registered in RegisterHeddleEvent.describer. Either side. */
@FunctionalInterface
public interface Describer<T> {
    List<Component> describe(Describing<T> d);
}
/** What a describer is handed: the value, its holder's whole component map, the stack when the holder is an item (a
 *  describer such as Qualia's builds its lines from the whole stack), the tooltip context and flag, and the viewer. */
public record Describing<T>(DataComponentType<T> type, T value, DataComponentMap components, Optional<ItemStack> stack,
        Item.TooltipContext context, TooltipFlag flag, Optional<Player> viewer) { }

/** Implemented by Heddle only. HeddleApi.describers(). Either side. */
public interface Describers {
    boolean has(DataComponentType<?> type);
    /** Every described type on the stack, in registration order. */
    List<Component> describe(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, @Nullable Player viewer);
    /** Every described type in a holder's components (a fluid stack's, a summary's), in registration order. */
    List<Component> describe(DataComponentMap components, Item.TooltipContext context, TooltipFlag flag, @Nullable Player viewer);
}
```

- `RegisterHeddleEvent.describer(DataComponentType<T>, Describer<T>)`: one describer per type, from any mod (a second throws); conventionally the mod that owns the type.
- A describer that throws gives no lines, logged once per type. Lines are passed as given; a describer is expected to colour its own.
- Heddle registers none itself, except under the test switch a describer for `minecraft:max_damage` writing one plain line, for the plain test and a `/heddle describe` debug subcommand (section 12, point 7).

## 9. The right-click note as one `long` (H8)

| | 0.8.0 | 0.9.0 |
|---|---|---|
| `UnusedUseClientHandler.note` | `Optional<CompoundTag> note(UnusedUseClick)` | **`OptionalLong note(UnusedUseClick)`** |
| `UnusedUseEvent.note(id)` | `Optional<CompoundTag>` (a copy) | **`OptionalLong`** |
| `UnusedUseEvent`'s constructor | `Map<ResourceLocation, CompoundTag>` | `Map<ResourceLocation, Long>` (Heddle makes it) |
| `UnusedUseNotes` (`MAX_SIZE`, `fits`) | in the `api` | **removed** |
| The payload's notes | a count, then ID and NBT each, read with a 1,024 NbtAccounter quota | a count (at most 16, else the read refuses), then ID and an 8-byte long each |
| The client | leaves out a note over 256 by `sizeInBytes()`, loud outside production | sends what each handler returns; still leaves out notes past 16 and a handler that throws, logged once |
| The language key `heddle.unused_use.note_too_big` | used | removed with its file entry |
| `Heddle.NETWORK_VERSION` | `"2"` | **`"3"`** |

- **Who else follows** (searched in the whole repository): the test world's H15 and K3 to K6 build the note as a long (K3 to K6 with `Activation.noteFor`, checking it comes back unchanged through the script, since a script number is a double); Heddle's `NoteCollectorTest` and `UnusedUseTest` are rewritten and `UnusedUseNotesTest` goes; the note mutants in `tools/knack-mutants.js` become the long's.
- **Knack** (the one mod calling it): `Activation.noteFor(slot, knack)` returns a `long` (the slot's and the knack's string hashes in the two halves, so two knacks clash only if both halves do), `agrees(long, slot, knack)`, the client handler returns `OptionalLong`, the server reads `e.note(NOTE)` as `OptionalLong`. `ActivationNoteTest` follows, and the mutants that held the note to Heddle's limit (`tools/knack-mutants.js`) are rewritten or dropped: there is no limit to hold it to.
- **Knack's version: 0.3.0, requiring Heddle `[0.9,)`.** Its own `api` does not change, which by the releases so far (0.2.1 to 0.2.3) would be a patch; but a patch has been a drop-in replacement, and this one does not run on the Heddle 0.8.0 that Knack 0.2.3 runs on, so installing it alone breaks a pack. A minor version says so. Knack 0.2.3 with Heddle 0.9.0 loads (it declares Heddle `[0.7.1,)`, and Heddle may not name a suite mod to refuse it), then fails at its first unused right-click (an `AbstractMethodError` when Heddle's client calls the old handler, a `NoSuchMethodError` in Knack's server listener), so the two ship together.

## 10. Timed input on real time (H9), only if the lag row shows it

- **The lag row:** the server at `/tick rate 18`, then `19`; Heddle's test beat (`heddle:test_beat`, the test switch's command) run perfectly for 18 and for 60 beats by a stand-in whose presses are made with Heddle's own client code path for a hit (`TimedPayloads`' hit message built as the client builds it, from the client's beat clock on real time) and handed to the server's payload handler at the real times a client would send them; the row counts hits accepted and the refusals by reason.
- **Built** if a perfect run loses hits to "beyond the next beat": the ledger then counts "the next beat" on real time from the run's start (the client's own measure, as `BeatClock`), bounded by the bucket as today. **Left out** otherwise, with the row's figures as the reason.

## 11. What breaks from 0.8.0, and why

| Change | Who it reaches | Why now |
|---|---|---|
| `UnusedUseClientHandler.note` and `UnusedUseEvent.note` return `OptionalLong`; `UnusedUseNotes` removed | binary and source: Knack (the one mod); the test world's H15 and K3 to K6, which build the payload with tag notes and call `UnusedUseNotes.fits`; Heddle's own `UnusedUseNotesTest`, `NoteCollectorTest` and `UnusedUseTest`; the three `mod: 'heddle'` note mutants and Knack's two note mutants in `tools/knack-mutants.js`; and any pack script listening to `UnusedUseEvent` (`scripts.md` names it), which would read `note(id)` as an `OptionalLong` | the author's C7 (a); the suite is unpublished and Knack is the one mod calling it, so the break is cheapest now. All of these are changed in the same segment |
| The payload and `NETWORK_VERSION` "3" | a 0.8 client and a 0.9 server refuse each other at login | the payload changed |
| `TouchKind.PLACE` | a guard that switches over `TouchKind` with no default fails on `PLACE` | H2; `TouchKind` was never marked frozen |
| `TouchGuard` now asked with origin `GAME` | behaviour: a guard that refuses everything it is asked now refuses players too | H2; `TouchOrigin.GAME` was named in 0.7.0 for this |
| `ActivityAnchor` gains two components and `TouchQuery` one | source only, for a record pattern naming every component; constructors and accessors kept | entity and area anchors; what a placement places |
| `schemas/activities.schema.json` | a 0.9.0 activities file with an entity or area anchor fails the 0.8.0 schema | the anchor gains `entity` and `area` |
| New `api` types and methods (sections 3, 6, 8) | none: additive; Heddle-only interfaces gain abstract methods | |

`HeddleApi.Services`, `RegisterHeddleEvent.Registrar` (Heddle-only) gain `targets()`, `describers()`, `targetKind`, `describer`. Qualia names nothing that changes (searched), so it needs no release.

**Docs and records:** `actions.md` (H2, H3, H8, and the order on the unused right-click that Stint's contract fixes: a stint's mark listens at `EventPriority.HIGH`, a knack at `NORMAL`, written beside the priority bands here and in the suite README's "Rules every suite mod follows in play"), `scripts.md` (`UnusedUseEvent.note` as a long), `schemas/activities.schema.json` (the anchor's `entity` and `area`), `typings/heddle.d.ts` (`HeddleTouchKindName` gains `'place' | 'PLACE'`), the test world's H15 and K3 to K6, `tools/knack-mutants.js`, the suite README's line on what Heddle holds; `activities.md` (the following anchor), `rules.md` (`target`, `target_number`), a new `targets.md` (H1), a new `describers.md` (H4), `testing.md`; the README's change list; `rule.schema.json` (`target_number`). Knack's README change list and `docs/`. **For the plan session at install:** the `mods:` lines of `knowledge/mods/heddle.md`, `mods/knack.md` and `mods/qualia.md` (heddle 0.9.0, knack 0.3.0), and `node tools/where-said.js UnusedUseNotes` (hits in `apis/suite-heddle.md`, `apis/suite-stint.md`, `mods/heddle.md`, `mods/knack.md`).

**For Stint's contract, before segment 3** (the plan session's pages, not this branch's): the record names its target file (`"target": <target file ID>`), since an identity holds the kind, not the file, and the spec must be found again after a restart; the target file either nests the kind's settings or keeps them flat (`Targets.read` takes the caller's keys either way); the identity's two refinements (section 3) in "What is fixed now" and "The record"; the vein's Jade line built on the server (section 4); "H4's lines in Jade" moves to the segment where Qualia registers a describer; and a question for the author then: whether Stint's guard lets a creative player or an operator break a vein block by hand (H2 refuses it unless the guard says otherwise).

## 12. Open points

None of these is the author's to decide (the analyst's check); each is settled as follows.

1. **The identity's two refinements** (section 3, "Identity"): a type tag inside `id`, and no `dimension` for an entity. Accepted: they contradict nothing stored (nothing is yet); Stint's contract needs the same edit (section 11).
2. **`BlobFill`'s reach**: the contract says neither; `faces` by default, `edges` and `corners` by setting. Whether a vein generated by worldgen joins diagonally is segment 5's to see.
3. **An entity's removal for good** is seen by the caller from `EntityLeaveLevelEvent` (the removal reason is set before it posts), not by `stillThere`. A set kept by Heddle would not survive a restart either, so it adds nothing.
4. **The test block for H3**: settled (the analyst): no block. Bedrock and an ordinary block prove H3 (section 6); a block that exists only under a switch would hold an unknown block in a world saved without it and split client and server registries.
5. **The fluid guard's cost**: moot since the build: no fluid spread is asked (the author's rule, 2026-12-11).
6. **Buckets**: a bucket emptied into a guarded zone is not covered (G4; `BucketItem` posts no event). Settled by the author's rule of 2026-12-11: a held zone that is disturbed fails its stint, which covers a bucket too; no mixin, in this or any other config.
7. **H4's real client path**: no suite mod registers a describer in 0.9.0 (Qualia's would be a Qualia release, outside this segment), and Heddle has no Jade plugin. So "H4's lines in Jade" cannot be seen until Qualia registers one and Stint (or a test plugin) asks for lines. In 0.9.0 the path a real client runs is `/heddle describe` (a client debug subcommand printing the held stack's described lines) with the test switch's describer; Stint's contract's segment-1 row "H4's lines in Jade" moves to the segment where Qualia registers a describer (section 11).
8. **The zone kind's `ground`**: asked at every bottom-layer position on `find` and `stillThere` (at most 64 by 64 = 4,096 conditions). Enough for a plot; a garden design that needs more says so.
