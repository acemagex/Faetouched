# Heddle 0.11.0: the signatures sketch (additive)

On paper first: what backlog item B-152 builds Heddle 0.11.0 from. It holds what Cantrip asks of Heddle ([Cantrip's contract](../../../knowledge/apis/suite-cantrip.md), section 6, H-C1 to H-C6 (a); read with 3.3, 3.5 and 3.9) and the faults and asks logged against 0.10.0 ([Heddle's contract](../../../knowledge/apis/suite-heddle.md), "As built in 0.10.0", its last paragraph; [Stint's concept](../../../knowledge/mods/stint.md), "Open questions"). Not here: a body meshed from cells, a guide drawn inside a solid, the cell-grid pick shape (they wait for the author's look at the second drawing trial, [trial-2.md](../../../prototypes/stint/trial-2.md)); placing or replacing blocks as a player (H-C7, later); anything built into Stint or Cantrip (their calls are written out here, their changes are later jobs).

**Second version** (2026-12-12), the one the build follows. The first (`69c329a4`) was reviewed (FAIL, nine findings) and checked by an analyst against Cantrip's section 6, Stint 0.2.0 as built and Heddle 0.10.0 as built (`reference/research/2026-12-12-heddle-011-sketch-check.md`, fourteen findings); this version answers both, each where it belongs. Three choices are the author's (section 12, A1 to A3).

**Additive only.** Nothing in 0.10.0's public `api` is removed, renamed or given a new required argument; every sent and stored form of 0.10.0 still reads, byte for byte; what a 0.10.0 call did, it still does (a colour on 0.10.0's `play(EffectCall)` is drawn as before, section 4.4), except where 0.10.0 was at fault and B-152 asks for the fix: the zone watch's causes (section 6) and the calibration's last tap (section 7). One record gains a component: `ZoneDisturbance` gains `key`, with 0.10.0's six-argument constructor kept, so every call compiled against 0.10.0 still links and runs (a record pattern compiles to accessor calls); only a record pattern written in source with six components would need the seventh, and no suite mod has one (section 6.3). New members join types this file names as open (`Anchor`, `DisturbanceCause`, `ClaimSource`). Section 11 lists every change; section 9 says what a peer running 0.10.0 sees.

**Authorities, in order:** the author's words (the stint-first rule of 2026-12-12, quoted in section 2; "Optional hook." of 2026-12-10 for Curios; "Yes we can test Photon'd tint and beam aiming." of 2026-12-12); Cantrip's contract, sections 3 and 6; Stint's contract and Stint 0.2.0 as built (`suite/stint/`); Heddle 0.10.0 as built (this folder and `src/`); the build's rules in `suite/README.md`. The second trial's code (`suite/spike/src/main/java/net/faetouched/spike/client/PhotonPiece2.java`) is read as a source of calls that compile against Photon 2.2.12, never as proof that they draw: nothing of it has been seen in a game.

**Claims about the game** cite the sources jar of NeoForge 21.1.265's patched game (the main folder's `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`); claims about Curios 9.6.1 and Photon 2.2.12 cite the installed jars, read by a researcher (2026-12-12). Nothing here was run in a game, and nothing of 0.10.0 has been seen in one either.

**The rules kept from 0.7.0, 0.9.0 and 0.10.0:** an interface a mod implements gains only `default` methods; one only Heddle implements may gain abstract ones, and each new type says which it is; every method of an interface a mod implements takes one record (or nothing, or one primitive or string); a sealed type or enum marked **frozen** changes its cases only with a major version, and one not marked frozen needs a default branch in a switch.

## 1. The shape in one paragraph

Heddle 0.11.0 adds five things a second mod needs and fixes three faults. **Input claims** (H-C6 a): a mod registers the places that take a player's input (a set of blocks, a box, an entity) and the kinds of block or entity that offer it, each in a priority band; any mod asks, on either side, whether the place under a player's crosshair (or any block or entity it names) is claimed above its own band, and steps aside if so. Stints claim in band 20, spells ask from band 10, so a stint comes first; and the arbiter gains a third claim name, `heddle:use`, so a stint's session begun mid-channel ends a spell's channel (H-C6 b). **A free point** (H-C1) joins `Anchor` as a fourth case: a position and an optional normal in a dimension. **An effect run** (H-C2, H-C3) wraps 0.10.0's `EffectCall` with an optional second anchor and a duration, and returns a handle that stops it; it follows its anchors while it plays. **The colour** (H-C4) is 0.10.0's `argb`, now passed on: vanilla particles carry it today; Photon's tint and a code-built Photon beam are built behind two client switches, off by default, unseen, until the author has looked at the second trial. **What a living entity wears** (H-C5): its armour, and its Curios slots through a hook loaded only with Curios, with an event when either changes. **The zone watch** compares fluids by kind (still and flowing water are one), lets a plant's own growth under a mob go unnamed, and takes a cause a mod notes at a position under a key of its own. **The calibration** swallows the attack key's triggers in the moment after a round's last tap, so the tap neither mines nor hits.

## 2. Input claims (H-C6 a)

The author (2026-12-12): "I think stint's should take priority over spell, for player inputs. Miscasting a spell when aiming at a garden or vein is much more problematic than the unlikely scenario where you need to cast a spell at the same spot as a garden or stint spot."

What already holds in 0.10.0 (scenes.md): Heddle's picker consumes a fresh press on a hovered pick volume that takes that button, before the game's own attack or use runs. What is missing is a question any mod can ask about a block or entity that offers no such volume: an unstarted vein, a running stint's blocks, a held zone's box. The claim answers it, for every suite mod that takes a player's input, not for Cantrip alone.

### 2.1 The forms (`dev.acemagex.heddle.api`, common)

```java
/** Who answers for a claim and how strongly. Heddle implements; reached through HeddleApi.inputClaims(). Since 0.11.0. */
public interface InputClaims {
    /** The band a spell asks from (activities.md: 10 to 19, beside a knack's mode). */
    int SPELL_BAND = 10;
    /** The band a stint claims in (activities.md: 20 to 29). */
    int STINT_BAND = 20;

    /** Claims a place for a player's input. Server thread. Sent to every player in the level's dimension, now and as they arrive. */
    InputClaim claim(InputClaimRequest request);

    /**
     * Claims, by kind, every block whose block is in {@code kinds.blocks()} and every entity whose type is in
     * {@code kinds.entities()}, in every dimension. One set per owner: a later call replaces the owner's earlier one, an
     * empty one clears it. Server thread; sent to every player, now and as they join.
     */
    void claimKinds(KindClaim kinds);

    /**
     * The strongest claim, taking {@code button}, on the block or entity under this player's crosshair, within the player's
     * reach: the game's own pick (blocks by their outline shape to the block range, entities within the entity range and
     * nearer than the block). On a client, for the local player, it is the frame's crosshair, and a pick volume of a
     * scene hovered now and taking {@code button} counts as a claim (source SCENE). Server or client thread, by side.
     */
    Optional<ClaimedInput> under(Player player, PickButton button);

    /**
     * The strongest claim, taking {@code button}, on what an aim ray of the asker's own hit (Cantrip's direct keys), but only
     * when the hit is within the player's reach ({@code canInteractWithBlock(pos, 0)} or {@code canInteractWithEntity(e, 0)}):
     * a hit beyond reach, or a miss, answers nothing, so a bolt aimed at a far vein is never refused.
     */
    Optional<ClaimedInput> atHit(Player asker, HitResult hit, PickButton button);

    /** The strongest claim, taking {@code button}, on that block, at any distance (for a mod that measures reach itself). */
    Optional<ClaimedInput> at(Level level, BlockPos pos, PickButton button);

    /** The strongest claim, taking {@code button}, on that entity, at any distance. */
    Optional<ClaimedInput> at(Entity entity, PickButton button);
}

/** A place claimed for a player's input. Not frozen. Sent with a type byte; never stored (claims are not saved). Since 0.11.0. */
public sealed interface ClaimPlace {
    /** At most 4,096 positions (a blob target's own limit). */
    record Blocks(Set<BlockPos> positions) implements ClaimPlace { }
    /**
     * A box of at most {@code ZoneWatches.MAX_VOLUME} positions (64 x 16 x 64), any side up to the level's height: the
     * limit of a watch, so every box Stint watches (a zone up to 64 tall and up to 8 layers of air above it) can be claimed.
     */
    record Box(BoundingBox box) implements ClaimPlace { }
    /** An entity, by its UUID; a claim on an entity in another dimension, or not loaded, answers nothing. */
    record OfEntity(UUID uuid) implements ClaimPlace { }
}

/** What a mod claims. {@code owner} names the mod's claim for logs and answers (any ID in the mod's own namespace). */
public record InputClaimRequest(ResourceLocation owner, ServerLevel level, ClaimPlace place, int band, Set<PickButton> buttons) { }

/** By kind. Empty sets clear the owner's claim. */
public record KindClaim(ResourceLocation owner, int band, Set<PickButton> buttons, Set<Block> blocks, Set<EntityType<?>> entities) { }

/** Heddle implements. Live until stopped, until its level unloads, or until the server stops (claims are not saved). */
public interface InputClaim {
    InputClaimRequest request();
    boolean live();
    /** Moves the claim to another place in the same level (a vein shrinking as it is mined), sent as one change. */
    void move(ClaimPlace place);
    void stop();
}

/** An answer. {@code source}: a claimed place, a claimed kind, or a scene's pick volume hovered on this client. */
public record ClaimedInput(ResourceLocation owner, int band, ClaimSource source) {
    /** True when this claim stands above the asker's band (a stint's 20 over a spell's 10); an equal band does not. */
    public boolean outranks(final int askerBand) { return band > askerBand; }
}

/** Not frozen. */
public enum ClaimSource { PLACE, KIND, SCENE }

/** In TargetSpec (a mod may implement it, so these are default methods): what a kind claim by this spec covers. */
default Set<Block> claimBlocks() { return Set.of(); }
default Set<EntityType<?>> claimEntities() { return Set.of(); }

/** In Claims (the arbiter's claim names): H-C6 (b). */
ResourceLocation USE = heddle:use;
```

- **`claimBlocks` and `claimEntities`** answer, for Heddle's `block_blob` kind, every block its `blocks` key matches (an ID, a `#tag` or a list, read through the predicate the kind already holds, against `BuiltInRegistries.BLOCK` when called, so tags must be bound), and for its `entity` kind every entity type its key matches; `zone` answers nothing (a zone is claimed once staked). A kind another mod adds answers what it likes. Heddle logs once when a kind claim resolves to more than 64 blocks or names an entity type whose category is not `MISC` (a living creature: every cow, in every dimension).
- **`Claims.USE`** (`heddle:use`): a stint's session claims it (Stint's job) and a spell's channel claims it (Cantrip's M3), so the arbiter, which ends a lower activity only when the two share a claim (activities.md), ends the channel when a stint's session begins, never the other way. activities.md gains the spells' row in band 10 to 19.

Rules: `band` is 0 to 29 (activities.md's bands; a mod outside them says why on its own page, as there); `buttons` is not empty. Where several claims take the button at one place, the answer is the one with the highest band; a tie goes to the claim made first. A scene's hovered volume answers with band `Integer.MAX_VALUE`: the picker consumes that press whatever asks. On the server, `under` never sees scenes (the server does not know what a client hovers); a mod that offers a pick volume where it also needs the server's answer claims the place too, as Stint does (2.4).

**Which side answers** (build rule 4): the common code chooses by `player.level().isClientSide()`, never by the dist, so in single-player the server thread never reads the client's crosshair. On a client, `under` calls a static hook in a common internal class (`ClaimClientBridge`, set by `HeddleClient` at start-up, as `SceneClientBridge` is), which answers only for `Minecraft.getInstance().player` (another player answers nothing on a client) from the game's own `hitResult` (set in the client tick just before the key bindings run, so it is what the use acts on) and the picker's hovered volume (`Picker` answers for use and for attack). The client's and the server's claim tables are two objects, kept apart in one game.

### 2.2 How claims reach the clients

- **Placed claims** go in one new message, `heddle:input_claims` (to the client): the dimension, whether it replaces the whole set (on login, respawn into another dimension, or a dimension change) or carries changes (claims added or moved, ids removed). A claim is sent as an id (a long counted up by the server), its owner, band, buttons and place (a block set as packed longs). The server sends each change at the end of the tick in which it happened, so many claims made in one tick go together.
- **Kind claims** go in `heddle:input_kinds` (to the client), the whole table on login and on any change: per owner, its band, buttons, and the block and entity type IDs (registry IDs on the wire).
- **The cost:** a claim on a 4,096-block vein is about 32 KB once; Stint claims only running and resumable records (2.4), so the sum stays near what Stint already sends in its own summaries. A level holding more than 2,000 claims logs a warning once.
- **A client keeps** the claims of its own dimension only; it clears them on leaving the dimension and on disconnecting. Changes are applied by claim id and carry their dimension, so a change sent twice does no harm. The whole set is sent again on login, on a change of dimension and on a respawn into another (the End's credits included, as 0.10.0's pick strokes are ended there).
- **On the server** claims of a level are dropped when it unloads, and both tables are cleared on `ServerStoppedEvent`, so a second single-player world starts empty. Claims are not saved: a mod claims again when its server starts (2.4). A payload over 1 MiB is split by NeoForge.

### 2.3 Who registers and who asks

| Mod | Takes input how | Registers | Asks |
|---|---|---|---|
| Stint | a touch (the unused right-click) marks or resumes a stint; a running stint's steps take attack and use (the beat, set props, drive) | kinds: every block a target file's kind can be started from, band 20, use, and no entity types (the author's A1 (c), 2026-12-12); places: each record's target (its blocks, its zone box and the air above, its entity), band 20, attack and use, while the record lives; and its session claims `heddle:use` in the arbiter | nothing (its own steps come first by their band) |
| Cantrip (later) | the staff's item use casts; four direct keys cast | nothing in the claim table; a channel's activity (M3) sits in band 10 to 19 of the arbiter and claims `heddle:use` (H-C6 b) | `under(player, USE)` before the staff's item use casts (claimed above 10: answer "pass"); `atHit(player, hit, USE)` with the aim ray's first hit for a direct key, which answers only within reach (claimed above 10: cast nothing, one action-bar line) |
| Knack | the unused right-click starts a mode; the strike acts on the beat | nothing | optional: `under(player, ATTACK)` before a strike lands on a block a stint claims (its band is 10). Knack already steps aside at the unused click by its listener order (suite rule in play 2); a change to Knack is not in this job |
| Hand and Hearth, Haft and Helm, Effluvia (later) | their own | what they offer | before acting on a press that is not their own |

A mod that asks never names the mod that claimed: it reads `ClaimedInput.owner()` only for logs.

### 2.4 Stint's calls, written out (a later job)

```java
// kinds (blocks only: the author's A1 (c), 2026-12-12), on the server thread, with tags bound: on ServerStartedEvent, where Stint already
// builds its Engine (Stint.java), and after each /reload (OnDatapackSyncEvent with no player, as Heddle does). At world
// load TagsUpdatedEvent comes before the server exists and off its thread, so it is not the moment.
final Set<Block> blocks = new HashSet<>();
for (final TargetFile f : targetFiles) {           // Stint's loaded target files (Defs.TargetFile holds a TargetSpec)
    blocks.addAll(f.spec().claimBlocks());         // a blob's blocks; a zone answers nothing (claimed once staked, below)
    // A1 (c), the author's (2026-12-12): no entity types by kind; a creature is claimed as a place while a stint runs on it.
    // (claimEntities() stays in Heddle for a mod that wants entity kinds; (a) would add f.spec().claimEntities() here.)
}
HeddleApi.inputClaims().claimKinds(new KindClaim(ResourceLocation.fromNamespaceAndPath("stint", "targets"), InputClaims.STINT_BAND, Set.of(PickButton.USE), blocks, Set.of()));

// places: one claim per live record, kept beside the record's zone watch. Made when a record begins or is resumed, and
// for every live record when the Engine starts (claims are not saved; the Engine's constructor re-watches zones the same way)
final ClaimPlace place = switch (record.target().id()) {
    case TargetId.AtBlock b -> new ClaimPlace.Blocks(view.members());                    // the blob's members now
    case TargetId.Zone z -> new ClaimPlace.Box(Zones.watched(z, above));                 // the zone and its air above, as its watch has it
    case TargetId.OfEntity e -> new ClaimPlace.OfEntity(e.uuid());
    default -> null;                                                                     // a kind Stint does not claim
};
final InputClaim claim = HeddleApi.inputClaims().claim(new InputClaimRequest(ResourceLocation.fromNamespaceAndPath("stint", "stint"), level, place, InputClaims.STINT_BAND, Set.of(PickButton.ATTACK, PickButton.USE)));
// as a vein loses members: claim.move(new ClaimPlace.Blocks(view.members()));
// when the record ends (finished, failed, abandoned, its target gone): claim.stop();
```

The owners sit in Stint's own namespace, as its zone watch's owner `stint:held_zone` does (`Zones.OWNER`); `view.members()` and `targetFiles` stand for what Stint's engine holds. Stint's version range on Heddle becomes `[0.11,)` in that job.

### 2.5 Cantrip's calls, written out (a later job)

```java
// the staff's item use (server and client both run it; each asks its own side)
@Override
public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
    final Optional<ClaimedInput> claimed = HeddleApi.inputClaims().under(player, PickButton.USE);
    if (claimed.isPresent() && claimed.get().outranks(InputClaims.SPELL_BAND)) return InteractionResultHolder.pass(player.getItemInHand(hand));
    // ... cast the selected slot (3.3)
}

// a direct key, on the server, after the cast message arrives (3.3 and 3.4)
final HitResult aim = CantripAim.firstHit(player, spell.range());                 // Cantrip's own ray (collision shapes)
final Optional<ClaimedInput> claimed = HeddleApi.inputClaims().atHit(player, aim, PickButton.USE);   // answers only within reach
if (claimed.isPresent() && claimed.get().outranks(InputClaims.SPELL_BAND)) {
    player.displayClientMessage(Component.translatable("cantrip.cast.aimed_at_stint"), true);   // the words: the writing pass
    return;
}
```

The staff's item use, answered "pass" at a claimed place, lets the click go on through the game's order: Heddle's unused right-click reports it, and Stint's mark starts or resumes the stint (Stint listens at `HIGH`), so the first touch on an unstarted vein with the staff in hand starts a stint rather than casting.

### 2.6 What it cannot do

- A kind claim is by block or entity type, not by the target's other conditions (a vein's minimum size): it claims every block of the kind within the player's reach, and every entity of a claimed type, in every dimension. Under the author's A1 (c) (section 12) Stint claims blocks by kind and no entity types, so a staff still casts at a cow (Stint's test data names cows) unless a stint runs on that cow, which then holds it as a place.
- A claim is by place, not by line of sight: a direct key aimed past the crosshair at a claimed block within reach is refused even if the press was meant for something beyond. Cantrip's rule (3.3: "the player steps aside").
- `under` on a client answers only for the local player.
- Server and client may differ by up to a tick in the player's position: the use message carries the client's look, which the server applies before the item's use, so the look itself agrees. Cantrip's `cantrip:cast` message should carry the look the same way.

## 3. A free point (H-C1)

```java
/** In Anchor (not frozen): a position in a dimension, with an optional normal (a unit vector; up when absent). */
record Point(ResourceKey<Level> dimension, Vec3 pos, Optional<Vec3> normal) implements Anchor { }
```

- **Stored** `{ "type": "point", "format": 1, "dimension": "minecraft:overworld", "pos": [x, y, z], "normal"?: [x, y, z] }`; **sent** with type byte 3. 0.10.0's stored form already checks the tag before it dispatches and refuses an unknown one by name; `"point"` joins that list (for reading and writing) and gets its own dispatch case.
- **Not in a pick volume:** a pick volume's anchor stays a face, zone point or entity point; a `PickVolume` at a point is refused at construction, so `PickReport`'s sent layout and its per-anchor flags stay as they are.
- **Read** without a target: `Targets.position` and `AnchorFrames.of` place it at `pos`, its frame's normal the given one (or up), its u and v axes by 0.10.0's `normalTurn` rule. Read in another dimension than the level or target asked (an effect played in another level, a target of another dimension), it answers nothing, logged once for each pair of dimensions.
- **For an effect:** `EffectCall.at(ResourceLocation effect, Anchor.Point point)` builds a call whose target is `TargetIdentity.point(point)`: kind `heddle:point` (never a registered target kind; `Targets.kind` answers nothing for it), the point's dimension, and the block holding the point. Sent to the players the chunk holding the point is sent to. Beside it, `EffectCall.at(ResourceLocation effect, Anchor.EntityPoint point)` for an effect on any entity with no target of its own (a status on a mob): target kind `heddle:entity`, the entity's UUID (an entity's identity carries no dimension).
- **In a scene:** a prop or drawing may sit at a point; it is drawn where the point is.

## 4. Effects for a while, and between two points (H-C2, H-C3, H-C4)

### 4.1 The form

```java
/**
 * An effect call played for a while ({@code ticks} 1 to 12,000) or once ({@code ticks} 0), at one anchor, or between
 * {@code call.at()} and {@code to}. Stored { "call": {...}, "to"?: <anchor>, "ticks"?: 0 }. Since 0.11.0.
 */
public record EffectRun(EffectCall call, Optional<Anchor> to, int ticks) {
    public static final int MAX_TICKS = 12_000;      // ten minutes; a longer look restarts its run
    public static EffectRun once(EffectCall call);
    public static EffectRun between(EffectCall call, Anchor to);
    public static EffectRun timed(EffectCall call, int ticks);
    public EffectRun withTo(Anchor to);
    public EffectRun withTicks(int ticks);
}
```

0.10.0's `EffectCall` is unchanged. Its `argb` (0 keeps the effect's own colours) is the colour of H-C4: no new field is needed.

### 4.2 The server's api (`Effects`, which Heddle implements, gains)

```java
void play(ServerLevel level, EffectRun run);                                  // ticks 0 only; a two-point effect once
void play(ServerLevel level, EffectRun run, ServerPlayer except);
EffectHandle start(ServerLevel level, EffectRun run);                         // ticks 1 or more
EffectHandle start(ServerLevel level, EffectRun run, ServerPlayer except);

/** Heddle implements. Ends by itself after its ticks, or when stopped; stops on the server when the level unloads. */
public interface EffectHandle { EffectRun run(); boolean live(); int ticksLeft(); void stop(); }
```

- **Who sees it:** the players tracking `call.at()`'s place (as in 0.10.0), and, while the run lasts, any player who starts tracking it later: the server keeps its live runs per level and sends each, with the ticks left, to a player when the chunk holding its anchor is sent to them (`ChunkWatchEvent.Sent`) or when they start tracking its entity (`PlayerEvent.StartTracking`). A run between two anchors is sent to the trackers of its first. A run started with `except` never goes to that player, late or not, for its whole length.
- **Following:** a run at an entity point follows the entity every frame; it ends on a client when the entity is gone there, and on the server when the entity is removed. A run between an entity and anything is redrawn between both ends every frame. A player never tracks their own entity, so a run on a player ends when that player respawns or changes dimension.
- **Messages:** `heddle:effect_run` (an id, the run, the ticks left) and `heddle:effect_stop` (an id), both to the client. A client keys runs by id, so a run sent again replaces itself, never doubles. Every `EffectRun` travels in `heddle:effect_run`, a one-shot one included (ticks 0, no id kept), so a client always knows a run from a 0.10.0 call. 0.10.0's `heddle:effect` is unchanged and carries only `play(EffectCall)`'s calls, drawn as in 0.10.0.

### 4.3 On one client (`ClientEffects`, which Heddle implements, gains)

```java
void play(EffectRun run);                   // ticks 0
ClientEffectHandle start(EffectRun run);    // ticks 1 or more; this client only
/** Heddle implements. */
public interface ClientEffectHandle { boolean live(); void stop(); }
```

A mod that starts a run on its own client at once and then on the server for the others (`start(level, run, except)`) stops both handles itself.

### 4.4 What draws (behind the forms)

The effect file (`assets/<ns>/heddle_effects/<path>.json`) gains two optional keys: `"line": { "step": 0.5, "count": 1 }` (how a two-point effect is drawn with vanilla particles: one point every `step` blocks, 0.1 to 4, at most 128 points a play, each burst spawning `count` particles, 1 to 16, at each) and `"repeat": 5` (a timed run replays its vanilla bursts every `repeat` ticks, 1 to 100); and one Photon key, `"beam_width": 0.1` (0.02 to 2). An older Heddle refuses a file holding the new keys; files ship with the mod that plays them.

0.10.0's `play(EffectCall)` draws exactly as in 0.10.0, colour or not (Photon, uncoloured, when the file names one). The table is for an `EffectRun`, which is new, so no 0.10.0 caller sees a change.

| Run | Photon absent, or its switch off (the default) | Photon present and its switch on (unseen) |
|---|---|---|
| once, one anchor, `argb` 0 | as 0.10.0: Photon if the file names one, else vanilla | the same |
| once, one anchor, `argb` set | **vanilla particles**, the colour on bursts marked `"tint": true` | `photon_tint`: Photon, each emitter's start colour set right after `start()` (the trial's `start` way) |
| between two anchors | **vanilla particles along the line** | `photon_beam`: a beam built in code from the file's width and the colour, aimed by its transform every frame (the trial's way) |
| timed | vanilla bursts replayed every `repeat` ticks, at the anchor as it moves, colour or not | `photon_tint` (a run kept for a while needs Photon's unseen handle calls too): Photon started once and restarted if it ends before the run; destroyed at the run's end |

- **Two client switches**, in `heddle-client.toml` under `[effects]`: `photon_tint = false` and `photon_beam = false`. They stay false until the author has looked at the second trial; a patch then sets them, or removes the code if the trial says it does not draw.
- **The Photon side** sits in `compat/photon/client/` behind the existing hook. It is written from calls the trial's code makes against Photon 2.2.12 (`ParticleEmitter.runtime().startColor.set(NumberFunction.color(argb))`; `BeamConfig`, `BeamEmitter`, `FXRuntime.emit`, `updatePos`, `updateRotation`, `updateScale`), all compiled against the installed jar and none seen drawing. Each such class carries the word **unseen** in its Javadoc, and the author's checklist names them.
- **Cantrip's line spell** plays `EffectRun.between(EffectCall.at(id, Anchor.Point eye), new Anchor.Point(dim, end, empty))`; its zone `EffectHandle h = effects.start(level, EffectRun.timed(EffectCall.at(id, point), duration))` and `h.stop()` when the zone ends early; a status on a mob `EffectRun.timed(EffectCall.at(id, new Anchor.EntityPoint(mob.getUUID(), -1, centre, up)).withColour(argb), ticks)` (`withColour(int)` and `withScale(float)` are new methods on `EffectCall`, each returning a copy).
- **The schema** `schemas/effect.schema.json` gains `line`, `repeat` and `beam_width`, with a fixture for each.

## 5. What a living entity wears (H-C5)

```java
/** Heddle implements; HeddleApi.worn(). Either side: a client answers from what it was sent. Since 0.11.0. */
public interface Worn {
    /** Its armour slots (head, chest, legs, feet, body), then its Curios slots if Curios is present; non-empty stacks only. */
    List<WornStack> of(LivingEntity entity);
    /** True when Curios is installed and its hook loaded. */
    boolean curios();
}
public record WornSlot(String group, String id, int index) {
    public static final String ARMOR = "armor";      // id: the EquipmentSlot's name; index 0
    public static final String CURIOS = "curios";    // id: the Curios slot type ("ring"); index within it
}
public record WornStack(WornSlot slot, ItemStack stack) { }

/** Posted on NeoForge.EVENT_BUS, server side only, not cancellable, when a worn stack changes. */
public final class WornChangeEvent extends LivingEvent {
    public WornSlot getSlot(); public ItemStack getFrom(); public ItemStack getTo();
}
```

- **Armour** from the game: `LivingEquipmentChangeEvent` (server only, from `LivingEntity.detectEquipmentUpdates` in its tick; also when an entity joins or is cloned) for slots of type `HUMANOID_ARMOR` or `ANIMAL_ARMOR`; the hands are not worn.
- **Curios** through a hook: `dev.acemagex.heddle.compat.curios.CuriosWorn`, named in a new resource `META-INF/heddle/common-hooks.properties` (`curios=...`) and loaded on both sides only when `ModList` lists `curios`. It reads `CuriosApi.getCuriosInventory(entity)` → `ICuriosItemHandler.getCurios()` (slot type → `ICurioStacksHandler.getStacks()`), skipping cosmetic stacks, and turns Curios' `CurioChangeEvent` (a `LivingEvent` on `NeoForge.EVENT_BUS`, posted from the server's entity tick) into a `WornChangeEvent`. Curios syncs a player's curios to the players tracking them, so a client's answer covers other players too (read, not run).
- **Rule 4, widened** (`tools/suite.js`): a mod's `META-INF/<mod id>/common-hooks.properties` names, per optional mod, a class under `compat/<key>/` and in no `client` package; `check` refuses a key that is not an optional mod, a class outside `compat/<key>/` or inside a `client` package, and a class not in the jar, with a mutant for each. Heddle's entry gains `curios` among its optional mods (`top/theillusivec4/curios/`) and its `compileAgainst`.
- **Cantrip's calls:** `HeddleApi.worn().of(player)` when it builds a loadout; a listener on `WornChangeEvent` that drops the player's cached loadout.

## 6. The zone watch

### 6.1 Still and flowing water are one fluid

The fault (`ZoneWatchesImpl`, `compare`): with no cause noted, a position whose fluid's type differs by identity from the expected one is put down to `FLUID`, and still and flowing water are two `Fluid` objects, so a source forming in a held zone, or water flowing within it, is reported as a named fluid cause, which Stint counts as a failure. The fix compares with `Fluid.isSame` (still and flowing of one fluid are the same), as Stint's own check already does (`Zones.java`, line 89). Only a position that already held that fluid changes: a source forming, or water flowing within the water, is now unnamed (`UNKNOWN`), and Stint does not count it (same block, same fluid). Water flowing into an air position is still `FLUID`, which is right: a fluid came in.

### 6.2 A mob standing where something grows

The fault: a mob that picks up items (a villager, a zombie) or a snow golem posts the game's griefing check every tick or two whatever it then does, and Heddle notes `MOB` at its position and the one below for this tick and the next; a crop growing there in that window is reported as mob-caused. What can be narrowed, and how:

- **A plant's own growth.** NeoForge posts `CropGrowEvent.Pre` before a plant grows and `.Post` after, for the game's crops, stems, sweet berries, cocoa, nether wart, sugar cane, cactus, bamboo, chorus flowers and the growing plants (kelp, vines' heads) (the sources jar: the ten block classes calling `CommonHooks.fireCropGrowPost`). `Pre` is posted at one position, not always the one that changes: sugar cane and bamboo grow at the block above (bamboo also changes the two below), a cactus's and a chorus flower's `Pre` is at the block above while their own block changes, a stem's fruit lands on a side, and a growing plant's old head turns to body beside the new one (below it for kelp and twisting vines, which grow up; above it for weeping and cave vines, which grow down). So on `Pre` Heddle drops the griefing guesses over the box from `Pre`'s position minus (1, 2, 1) to plus (1, 1, 1), each position a watch holds, and refuses new guesses there until the tick ends; the growth then compares with no cause, as any unnamed change does. `Pre` always comes before the plant writes, so the guess is gone before the change is found: at once where the plant writes with neighbour updates (sugar cane, cactus, stems, growing plants and bamboo do), and otherwise at the next griefing check (which compares before it guesses) or by the shared check (crops, which write with no updates). Random ticks run before entities in a level's tick.
- **A mod's own cause outranks a mob's guess:** a `MOB` note from the griefing check never replaces a live note from any other source at that position (6.3). The griefing check still queues its position for the end-of-tick compare whether or not its guess is noted, as in 0.10.0.
- **The author's word (A3, answered 2026-12-12):** leave it as it is today. So the narrowing (the growth mark and the guess's rank) is built behind the server setting `mob_guess_yields` (`heddle-server.toml`, `[zone_watch]`), **off by default**: with it off the watch names causes exactly as 0.10.0 did, and a later answer of his is a setting, not a release.
- **Not Heddle's:** where growth replaces the block itself (a stem becoming an attached stem, a kelp head becoming body, a chorus flower becoming a chorus plant), Stint counts the change whatever its cause (another block where a block is expected); that is a rule for the garden's job in Stint.

What cannot be narrowed, and stays `MOB` when it happens under such a mob: a change with no event of its own, such as grass or mycelium spreading, leaves decaying, ice or snow forming by weather, fire, a modded plant that grows without calling NeoForge's crop hooks, or a gas that notes no cause. A mod that makes such changes can note its own cause (6.3).

### 6.3 A cause a mod notes

```java
/** In ZoneWatches (Heddle implements). Server thread. Since 0.11.0. */
void noteCause(ServerLevel level, BlockPos pos, ResourceLocation key, @Nullable Entity by, int ticks);   // ticks 1 to 20

/** In DisturbanceCause (not frozen): a cause a mod noted under its own key. */
OTHER

/** In ZoneDisturbance: the key when the cause is OTHER, else empty. */
public Optional<ResourceLocation> key()
```

- A mod notes **before** it changes the block, in the same tick (an effluvia cloud settling: `noteCause(level, pos, Effluvia.id("gas"), null, 2)`); the note lives through that tick and `ticks` more, and, like the game's events, a later note at a position replaces an earlier one (with `mob_guess_yields` on, a griefing `MOB` guess never replaces another; 6.2).
- `ZoneDisturbance` gains a seventh component, `Optional<ResourceLocation> key`, with a constructor of 0.10.0's six kept beside it (key empty), so `new ZoneDisturbance(...)` with six arguments still compiles and links, and the six accessors are unchanged. A record pattern compiles to accessor calls, so even one compiled against 0.10.0 still links; only a record pattern written in source with six components would need the seventh, and no suite mod has one (searched: Stint, Knack, Qualia). Its `equals`, `hashCode` and `toString` now include the key. The canonical constructor refuses a key with any cause but `OTHER`, and `OTHER` without a key. This is the one record of 0.10.0 that gains a component (the head of this page). The other way, a listener method taking a second record, would leave the record alone but give every listener two methods to choose from; a key on the notice itself is what a holder reads.
- **Stint** keeps its rule: a named cause always counts, `OTHER` included (`Zones.counts`); its failure message calls an `OTHER` cause "unknown" (`Zones.causeKey`'s default branch) until a later job reads the key; whether a gas fails a plot is then Stint's data or a later rule of the author's.

## 7. The calibration's last tap

The fault: the round ends in `InputEvent.MouseButton.Pre` (or `Key`) on its last tap and sets `round = null`; the game's `InteractionKeyMappingTriggered` for that same press comes later in the tick, finds no round, and is not cancelled, so the tap mines, hits, or reaches the picker. The fix keeps a mark of the round's last tap (the press's time) and cancels **every** attack trigger within 500 ms of it (no swing), and forgets the mark at the first trigger past that time or when a new round starts. Every, not only the next: in one tick the game posts the click's trigger from `startAttack` and, with the button still down (a tap usually is), a second from `continueAttack`, which uncancelled starts mining (and in creative breaks the block). Input is read at the end of a frame, after that frame's ticks, so the click's triggers come in the first client tick of a later frame: 0 to 50 ms and a frame after the tap; past 500 ms only in a stutter. A round that ends on its last beat rather than a tap marks its end the same way, so a player still tapping along is not left with a tap that mines. A pure class (`LastTap`, internal) holds the rule and is tested without the game. (A rule counted in ticks while the key stays down would be sturdier still against stutter; time is kept for this release, and the author's checklist tries a tap held about 300 ms, in survival and creative.)

## 8. The targets page

`targets.md` gains a note under the target file's keys: a mod's own keys sit beside the kind's in its target files, and Stint reserves `format`, `kind`, `sequence`, `floor`, `numbers`, `shown` and `watch` on its files (`Readers.TARGET_KEYS` in Stint holds the six besides `kind`, which is the kind's selector), so a kind never takes those names. The zone's size is stated as it is built: `max_size` per axis, 1 to 64 (default 16 x 8 x 16). The wording "at most 64 x 8 x 64" is not in `targets.md`: it is in Heddle's contract (`knowledge/apis/suite-heddle.md`, "As built in 0.9.0", the kinds of target), and is corrected there.

## 9. The network, and an older peer

- **Heddle's network version steps from "4" to "5"**: 0.11.0's `Anchor` can carry a point (type byte 3) inside any payload, Heddle's or a mod's own (a scene in Stint's summary), and a peer running 0.10.0 cannot read one. Every payload of 0.10.0 keeps its layout, so 0.11.0 reads everything 0.10.0 sends; the step only turns a 0.10.0 peer away at login, before anything is sent.
- **What a 0.10.0 client sees** joining a 0.11.0 server: NeoForge refuses the connection, naming Heddle's channels and the versions on both sides. A 0.11.0 client joining a 0.10.0 server sees the same. Single-player runs one Heddle on both sides.
- **New messages:** `heddle:input_claims`, `heddle:input_kinds`, `heddle:effect_run`, `heddle:effect_stop`, all to the client.

## 10. Tests, the test world and the author's page

**Plain tests (JUnit, no bootstrap):** claim answers (strongest band wins, a tie goes to the first, `outranks` strict, a stopped or moved claim answers from its new place, button filtering), the claim table's deltas (one tick's changes as one message, a replace on a dimension change), `ClaimPlace` limits (a 64 x 72 x 64 box refused, a 64 x 16 x 64 one and a 16 x 72 x 16 one taken) and its sent form round-tripping; `Anchor.Point`'s stored and sent forms (round trip; byte 3; `"point"` accepted by the tag check, an unknown tag still refused by name; 0.10.0's three forms unchanged, against bytes written by 0.10.0's codec), its frame, a pick volume at a point refused; `EffectRun`'s limits and forms, the line's points (step, cap of 128), the repeat schedule, late-tracker ticks left, the `except` player kept out; `LastTap` (every trigger inside 500 ms swallowed, the mark forgotten past it, no mark no swallow); `CauseBook` (a griefing guess does not replace a live other note, a seen cause replaces a guess; a growth mark over its box drops guesses for the cane case (new block above) and the cactus case (`Pre` above, the change below); a mod's key kept); the fluid rule through a pure function taking a "same fluid" answer. Registries are reached only in the game rows below.

**A control that must fail, for each new check:** a mutant per new `check` rule (four for common hooks), and in the plain tests a case that holds only with the fix in (the fluid rule's still-against-flowing case, the last tap's swallow, the growth mark); the build's mutant run names them.

**The bare server:** Heddle alone, with Qualia, with Knack, with Stint (as `server --bare` runs them), and Heddle with Curios (a new round: Curios' installed jar beside Heddle, to prove the hook loads on a dedicated server and nothing client-only is asked for).

**The test world** (`/heddlescene`'s rows and the zone rows): a claim on a box and on a block set, asked by `under` from a test player and by `at`; a kind claim on a test block; the claim's message reaching a test client is a client row (below); a held zone with water where a source forms (no named cause); a crop grown under a test villager, and sugar cane grown into the air where a test villager stands (with `mob_guess_yields` off, the default after A3, `MOB` for both, as in 0.10.0; the narrowing itself is checked by the plain tests); a mod's noted key (`OTHER`, the key read back), and `ZoneDisturbance`'s key rule and six-argument constructor (they need a `BlockState`, so a game row, not a plain test); `claimBlocks` of a blob spec and `claimEntities` of an entity spec; a stint's session and a test channel sharing `heddle:use` (the higher ends the lower).

**`/heddledraw` rows** (client): a point (`point`), a two-point effect (`line`), a timed effect at an entity (`timed`, following the player), each with and without a colour.

**The author's checklist** (testing.md, section 7) says plainly which parts only a real client shows: every drawing of 0.10.0 and 0.11.0 (nothing has been seen yet), the line of particles and its colour, the timed effect following an entity, a late tracker seeing a run already going, the crosshair claim answered on the client (with the scene's hovered volume), the calibration's last tap not mining, and the two Photon switches (tint, beam), each marked **unseen**.

## 11. What changes from 0.10.0

| Where | Change | Kind |
|---|---|---|
| `api` | `InputClaims`, `InputClaim`, `InputClaimRequest`, `KindClaim`, `ClaimPlace`, `ClaimedInput`, `ClaimSource`; `HeddleApi.inputClaims()` | new |
| `api` | `TargetSpec.claimBlocks()`, `claimEntities()` | default methods on an interface a mod may implement |
| `api` | `Claims.USE` | a new constant |
| `api` | `Anchor.Point`; `EffectCall.at(id, point)`, `EffectCall.at(id, entityPoint)`, `withColour`, `withScale`; `TargetIdentity.point(point)` | new case of an open type; new statics and methods |
| `api` | `EffectRun`, `EffectHandle`; `Effects` gains four methods | new; Heddle-implemented interface gains abstract methods |
| `api.client` | `ClientEffects` gains `play(EffectRun)`, `start(EffectRun)`; `ClientEffectHandle` | the same |
| `api` | `Worn`, `WornSlot`, `WornStack`, `WornChangeEvent`; `HeddleApi.worn()` | new |
| `api` | `ZoneWatches.noteCause`; `DisturbanceCause.OTHER`; `ZoneDisturbance.key()` with the six-argument constructor kept | Heddle-implemented gains; new case of an open enum; a record component with the old constructor |
| internal | the fluid rule, the growth mark, the griefing note's rank, the last tap | fixes |
| files | effect file keys `line`, `repeat`, `beam_width` (and the schema with fixtures); `heddle-client.toml` `[effects]`; `META-INF/heddle/common-hooks.properties` | new |
| behaviour | the zone watch: a source forming in water is unnamed (a fault fixed); the griefing guess's narrowing behind `mob_guess_yields`, off by default (A3) | a fix asked for by B-152; the rest unchanged by default |
| network | version "5"; four new messages | a step (section 9) |
| build | rule 4's common hooks; `curios` optional; a Heddle-with-Curios bare round | widened |
| pages | targets.md (Stint's reserved keys, the zone size), activities.md (the spells' band row, H-C6 b), effects in scenes.md, the claim's page (`docs/claims.md`), worn in a section of actions.md, testing.md's checklist, the contract's wording | docs |

## 12. Open points, and the author's choices

- **A1, the author's: are unstarted veins claimed?** (a) Yes: every block and entity type a target file can be started from is claimed for use by kind, so a staff's click on any tin ore within reach starts a stint and never casts (recommended for blocks: a click on an unstarted vein is the miscast the author named, and with the staff passing, Stint's mark starts the stint as for a bare hand). Its cost: it claims every such block within reach anywhere, and every entity of such a type, in every dimension; a target file naming a common block (stone, logs, a broad ore tag) or a common creature (the test data's cows) would keep spells off most of what a player stands near. Heddle logs once when that happens (2.1). (b) No: only places with a stint's record are claimed; a staff's click on an unstarted vein casts. (c) Blocks yes, entities no: kinds claim blocks only; a creature takes the stint's input only while it is a running stint's target. **Recommended: (c)**, which keeps the unstarted vein the author named and leaves every creature open to spells until a stint holds it; the build follows (c) until the author answers (Heddle builds both sets; the choice is which Stint passes).
- **A2, the author's: the Photon switches.** Off until the author has looked at the second trial (the plan's order); recommended to stay so, with the switches in the client config so the author can try them in a game without a new build.
- **A3, the author's: the MOB narrowing.** Answered 2026-12-12: leave it as it is. Built behind `mob_guess_yields`, off by default (6.2).
- **A1 and A2 answered 2026-12-12:** A1 (c), blocks by kind, entities only while a stint runs on them; A2, both switches off until the author has looked at trial 2.
- **Open 1:** a run's maximum of 12,000 ticks (ten minutes): enough for Cantrip's zones and statuses; a longer look restarts.
- **Open 2:** the claim's sync is dimension-wide; a server with very many stints in one dimension may want it by distance (the 2,000-claim warning says when).
