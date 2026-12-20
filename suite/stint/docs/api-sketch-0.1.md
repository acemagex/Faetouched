# Stint 0.1.0: the signatures sketch (phase 2b, segment 3: Stint's core, as a library)

What backlog item B-142 builds Stint 0.1.0 from: the public api a system mod builds on, the stored and sent forms, and the rules behind them, against [Stint's contract](../../../knowledge/apis/suite-stint.md) and Heddle 0.9.0 as built. It is the first page of a library other mods require, so it says, for every type, whether a system mod implements it, calls it, or must never name it.

**Second version** (2026-12-11). The first (`284a4c9d`) was reviewed (FAIL, nine findings) and checked by an analyst against the contract, Heddle 0.9.0 as built, the game's sources and Heddle 0.10.0's sketch on `task/B-141` ([the check](../../../reference/research/2026-12-11-stint-01-sketch-check.md), 26 findings, none the author's). The build had already begun, so this version describes what is built on `task/B-142`, with every finding applied; where it took one of the check's recommendations as the plan session's default, it says so, and the plan session was told (2026-12-11). What changed, in short:

- **Props are not Stint's types** (check 1): Heddle 0.10.0 defines `PropLine` and `PropPose` in Heddle's api, which Stint's record and summary will carry. Stint 0.1.0 has no prop types in its api; a record keeps props only as opaque lines with their owning step under a format number of their own, and sends none. Segment 4 adopts Heddle's lines.
- **A stint completes only with the whole target loaded and a harvesting player** (check 2, review 1); a harvest that leaves members keeps them a released record with the same numbers.
- **The author's C12 is applied by Stint** (check 3): at an expected-air position only a change with a named cause fails a held zone.
- **Client acts are refused unless a step type opts in** (check 4): `StepType.clientActs()`, false by default.
- **The three consequences of a failed step are defined in one table, and `OnFail` is open** (check 5, review 4); `fail(scoreSoFar)` carries the score.
- **A step type's settings sit under `"settings"`** (check 6), as Knack's behaviours' do; `length` is a Heddle quantity (check 7).
- **`LiveMechanic<M, C, A, L>`** carries its settings type, and `party(M)` reads its cap from them (check 7).
- **`floor` is required on every target file**, `"ore"` or `"none"` (check 19); a zone is never ore.
- **The summary's cap holds by its bounds**, proven by a plain test at every field's bound (check 8, review of `2f644fcc`); a step's shown data may be 4 KiB.
- **Watchers are counted per chunk** (check 9): `ChunkWatchEvent.UnWatch` fires before the player's view changes, so Stint counts each record's chunks sent to each player; a blob's `max_size` above 64 is refused at load (the plan session's note, 2026-12-11: the file sets each vein's size, 64 is Stint's ceiling), and the begin check of a blob over 64 members stays as a backstop.
- **The clock and entities** (checks 10, 11): entity records are checked when their entity joins a level; a null removal reason keeps the record; a step begins only with a player present.
- **Zones** (checks 12 to 14): refused at begin when larger than a watch, outside the build height, not wholly loaded, or overlapping another record; a zone in play is judged by its watch, not its kind's still-there check; a zone's watch stops when a chunk of it unloads and starts again, after a comparison, when all of it is back.
- **The record file** (check 15, review of `2f644fcc`): a newer-format file is frozen (never written over, and stints refused); a record that cannot be written keeps its last good form; a record whose sequence changed is kept and cannot be played until an operator resets it.
- **Registration** is posted per mod container and refuses an ID outside the registering mod's namespace (check 18, review 6).
- **The version rule** gains two kinds of break and the range question (check 22).
- **The test world** uses clay and a cow with no AI, and a restart stand-in (check 23).

**Authorities, in order:** the author's words in the contract ("The author's words", and the head of "The author's choices", where C20 to C22 win over the body); the contract's other statements; Heddle 0.9.0 as built; the build's rules in `suite/README.md`. A choice that is the author's goes to the plan session, never into this page as decided (section 16).

**Every claim about Heddle** names the type and method, read in `suite/heddle/src/main/java/dev/acemagex/heddle` on 2026-12-11. **Every claim about the game or NeoForge** is either one of B-133's reads ([the reads note](../../../reference/research/2026-12-10-stint-record-and-clock-reads.md), `[reads]`) or the analyst's read of the sources jar (`[check n]`, the check's finding).

## 1. The shape in one paragraph

Stint 0.1.0 (mod ID `stint`, package `dev.acemagex.stint`, the fourth subproject of the suite's build, requiring Heddle 0.9.0 and nothing else, KubeJS optional) is a **library**. It keeps, for each target a stint is played on, one **record** in one saved file for the world, found from any member block, any position of a zone, or the entity; it sends each record's **summary** to every player watching it; it reads **target files** and **sequence files** from data; it runs a sequence's **steps** in order, each a step type registered in Java by Stint or by a system mod, each open or time-gated and required or optional, each pending, passed, failed or skipped; it keeps deadlines in the world's game time; it holds a **session** (one player per act-driven target, a Heddle activity at priority 20); it **fails** a stint only where its data offers it or where a held zone is disturbed, never on ore and never by a player's choice; it draws and returns **inputs**; it gives the **yield** through the target kind's harvest and Heddle's outcomes, or hands off new targets. Its public surface is `dev.acemagex.stint.api` (and `...api.client`). Ore mining needs no mod of its own: Stint's step types and the pack's data. 0.1.0 builds the frame and one step type, `stint:mark`; `stint:live_session` as a stub; and, under `-Dstint.test=true`, a test step type and a test live mechanic. Nothing in it draws.

## 2. What this rests on

- **G1. Heddle's kinds of target:** `Targets.read(JsonObject, Set<String> callerKeys, RuleReader)`; `TargetSpec.find(FindContext)` → `Found | Refused | NotThis`; `stillThere(TargetQuery)` → `THERE | GONE | UNKNOWN`, never loading a chunk; `numbers`, `anchors`, `harvest(HarvestContext)` → `Harvest(drops, experience, handedOff, refused)`. `HarvestContext` refuses a null player, and every kind refuses when the player is in another level; the blob's harvest breaks only loaded members and counts the rest as `refused` [check 2]. `Target`, `TargetIdentity` (`asKey()`, 256 characters by the page, not enforced by the type [check 24]), `Anchor`.
- **G2. Rules:** `RuleContext.Builder.target(TargetView)`, `.actor`, `.item`, `.score`; `TargetView.of(identity, numbers)`; `Quantity.value`, `Outcome.apply(ctx, Outputs)`, `Condition.test` → `Verdict`; an unknown rule type is a stand-in that answers no, 0 or nothing (so a `qualia:` outcome with Qualia absent does nothing). `heddle:tool_can` reads the context's item stack.
- **G3. The arbiter:** `activityKind(id, ActivityRules, ActivityListener)`, fixed at `RegisterHeddleEvent`, before server configs load [check 20]; `begin` → `Started | AlreadyRunning | Refused`; `ActivityAnchor.following`, `.around`; band 20 to 29 for a stint's session.
- **G4. The unused right-click:** `UnusedUseEvent` at `EventPriority.HIGH`, ahead of Knack's `NORMAL`; `note(id)` → `OptionalLong`; the server path `heddle/input/UnusedUseService.receive`, which the test rows call.
- **G5. Touch guards:** asked from the game's events for `BREAK` and `PLACE` only (origin `GAME`) [check 21], and from suite actions (origin `SUITE`).
- **G6. The no-tool break:** `BreakRequest.noTool()`, `allowUnbreakable`; a block that sets `requiresCorrectToolForDrops` drops nothing then, and a creative player's break drops nothing [check 2, 23].
- **G7. The zone watch:** at most 65,536 positions, inside the build height, else it throws [check 12]; a watch started over unloaded positions takes them as found when they load [check 14]; a change with no named cause is `UNKNOWN`; entities are never a notice; watches are not saved.
- **G8. Sending** [reads; check 9]: `ChunkWatchEvent.Sent` after the chunk's packet; `ChunkWatchEvent.UnWatch` fires inside `ChunkTrackingView.difference`, before the player's view is replaced, so the view still holds the chunk being dropped; `PlayerEvent.StartTracking`/`StopTracking`; `PacketDistributor`.
- **G9. Saved data and the clock** [reads; check 15]: a `SavedData` in the overworld's storage, written whole when dirty; `DimensionDataStorage` catches a throwing deserializer and makes a fresh empty instance that overwrites the file at the next save. Game time is the overworld's, shared by every dimension. `ChunkEvent.Load` is posted inside the chunk's FULL status task, also on clients; entities load later [check 10]. `EntityLeaveLevelEvent` usually arrives with a null removal reason when a chunk unloads [check 11].
- **G10. Knack as the model:** a registration event posted per mod container, data read in `AddReloadListenerEvent`, a never-sent format payload, a client `@Mod` of its own, a KubeJS plugin under `compat/kubejs/`, a test switch.

## 3. The package boundary (what segment 9's check will enforce)

| Package | Who may name it | Holds |
|---|---|---|
| `dev.acemagex.stint.api` | Any mod whose `neoforge.mods.toml` declares `stint` a **required** dependency | Section 4 |
| `dev.acemagex.stint.api.client` | The same mods, from their client code only | Section 5 |
| everything else under `dev.acemagex.stint` | Nobody but Stint | The record file and indexes, sending and payloads, the engine, sessions, zone watches, commands, the KubeJS plugin, the built-in step types' classes |

- **Segment 9's rule** (contract, "The build's rule, changed"): in a jar whose `neoforge.mods.toml` requires `stint`, a reference under `dev/acemagex/stint/` is allowed only under `dev/acemagex/stint/api/`; still forbidden: Stint's internals anywhere, Stint naming any system mod, one system mod naming another, Heddle naming any suite mod, Heddle, Qualia or Knack requiring Stint. **It must also** [check 17]: refuse common code naming another mod's `api.client` (rule 4 checks only a mod's own client packages today, a gap that exists already for Heddle's `api.client`); allow `stint` in `requires` and in the toml for system mods only. `implementation project(':stint')` puts Stint's internal classes on a system mod's compile path (they are public), so the check, not the compiler, is the guard.
- **Rule 1 already holds Stint's side:** the check refuses an `api` class that names an internal one, generic signatures included [check 17]. The api's implementation is installed into `StintApi.install(Services)`.
- **Data is api too:** the two file formats (section 6), the step types' IDs and settings, and the reason lists (section 4.8).

## 4. The public types (`dev.acemagex.stint.api`)

**The rule on interfaces:** an interface a system mod implements (`StepType`, `LiveMechanic`, `StepClient`, `LiveClient`) gains only `default` methods; one only Stint implements (`StepContext`, `LiveContext`, `Stints`, `StintRecords`, `RecordView`, `StepView`, `StintApi.Services`, `RegisterStintEvent.Registrar`) may gain abstract methods in a minor release. **Every method of an interface a mod implements takes one context object.** **Records in the api are read by accessor, never by a record pattern** (a component may be added; Heddle 0.6.0's patterns broke so), and those a mod builds have static factories (`Party.upTo`).

**Frozen** (a constant added or removed only in a breaking release): `StepState`, `StintEndReason`, `StepReason`, `InputReturn`. **Open** (a switch needs a default branch): `OnFail` (the contract foresees a redo [check 5]), `ActSource`, `StintStart`'s cases.

### 4.1 Registering: `RegisterStintEvent`

```java
public final class RegisterStintEvent extends Event implements IModBusEvent {
    public <S, T, A> void stepType(ResourceLocation id, StepType<S, T, A> type);
    public <M, C, A, L> void liveMechanic(ResourceLocation id, LiveMechanic<M, C, A, L> mechanic);
}
```

- Posted once by Stint at common setup with `ModLoader.postEventWrapContainerInModOrder`, as Knack posts its own, so each mod's listener runs as that mod; an ID outside the registering mod's namespace throws, as does a second type under one ID, and a registration after the event [review 6, check 18]. A system mod listens on its own mod bus.
- **How a step type written in another mod is found without Stint naming it:** by its ID. A sequence names `"type": "mymod:fell"`; Stint looks the ID up in the registry the event filled. An unknown ID refuses the sequence at load with a reason naming it, so a pack whose mod is missing says so and the rest loads. Stint never sees the class.

### 4.2 Beginning, acting, reading: `StintApi`, `Stints`, `StintRecords`

```java
public final class StintApi {
    public static Stints stints();                               // the running server's
    public static StintRecords records(MinecraftServer server);  // read-only views
    public static synchronized void install(Services impl);      // Stint's own, once
}

public interface Stints {
    StintStart begin(ServerPlayer player, ResourceLocation targetFile, Touched touched);  // a system mod's way in (a staked plot)
    StintStart touch(ServerPlayer player, Touched touched);   // the mark: the record a member already belongs to, else every target file in ID order
    ActResult act(ServerPlayer player, TargetIdentity target, String step, Object act);  // a server-side act on an open step
}
public sealed interface StintStart { record Begun(RecordView record); record Resumed(RecordView record); record Refused(Component reason); record NotThis(); }
public sealed interface ActResult { record Taken(); record Refused(Component reason); }

public interface StintRecords {
    Optional<RecordView> get(TargetIdentity identity);
    Optional<RecordView> at(ResourceKey<Level> dimension, BlockPos pos);   // a blob's member or a position inside a zone
    Optional<RecordView> of(Entity entity);
    List<RecordView> inChunk(ResourceKey<Level> dimension, ChunkPos chunk);
    Optional<RecordView> byKey(String identityKey);   // how a step's own Heddle activity or timed input, keyed by asKey(), finds its record [check 16]
    int size();
}
```

- **`touch`** tries the record a block or entity already belongs to, then every target file in ID order whose spec does not answer `NotThis`; the first `Found` or `Refused` wins. **`act`** reaches the step type's `act` after checking that the player holds the target's session, the step is open and begun, and the act's class is the step type's act type. Every call, and every view, is on the server thread; views are snapshots.

### 4.3 What a system mod reads: `RecordView`, `StepView`

```java
public interface RecordView {
    TargetIdentity identity(); ResourceLocation targetFile(); Target target(); Map<String, Double> numbers();
    boolean released(); Optional<ResourceLocation> sequence(); List<StepView> steps(); OptionalInt current();
    List<ItemStack> inputs(); Set<UUID> holders(); long begun();
}
public interface StepView {
    String id(); ResourceLocation type(); boolean optional(); OptionalLong length();   // length: once a time-gated step has opened
    StepState state(); OptionalDouble score(); OptionalLong deadline(); Optional<StepReason> reason();
}
public enum StepState { PENDING, PASSED, FAILED, SKIPPED }   // frozen
```

The record's props are not in 0.1.0's view; segment 4 adds them (an interface only Stint implements), as Heddle 0.10.0's `PropLine`s with their owning step [check 1].

### 4.4 A step type: `StepType<S, T, A>`

```java
public interface StepType<S, T, A> {
    DataResult<S> settings(StepSettings in);      // the step's "settings" object (empty when absent); refuse keys you do not know
    StepFormat<T> state();                        // the step's state in the record: codec, format, first value, migrations
    StreamCodec<RegistryFriendlyByteBuf, A> acts();   // Acts.none() for none; at most 1 KiB an act
    Class<A> actType();
    default Set<OnFail> offers() { return EnumSet.of(OnFail.COUNT_AS_MISSED); }
    default boolean clientActs() { return false; }        // [check 4] a client's stint:act is refused before it is read
    default boolean drawsInputsItself() { return false; }
    void begin(StepContext<S, T> ctx);                    // the step is open and a player is there: called once
    default void act(StepAct<S, T, A> act) { act.ctx().refuse(Component.translatable("stint.act.none")); }
    default void deadline(StepContext<S, T> ctx) { ctx.fail(); }   // a deadline always resolves its step: unresolved, it fails
    default void left(StepContext<S, T> ctx) { }
    default Optional<CompoundTag> shown(StepContext<S, T> ctx) { return Optional.empty(); }   // in the summary, at most 4 KiB as NBT
}
public record StepSettings(JsonObject json, RuleReader rules, ResourceLocation sequence, String step) { }
public final class StepFormat<T> { static of(Codec<T>, Supplier<T>); format(int); migrate(int from, UnaryOperator<Dynamic<?>>); }
public record StepAct<S, T, A>(StepContext<S, T> ctx, A act, ActSource source) { }
public enum ActSource { CLIENT, SERVER, COMMAND }   // open
```

**Why `clientActs` is false by default:** a beat's hits come from Heddle's timed input, whose server bounds each hit; a step type that took acts from `stint:act` by default would let a modified client send hits past that bound. A step whose acts are a client's own choice (a carving chip, a traced sample) says so.

### 4.5 The context: `StepContext<S, T>`

```java
public interface StepContext<S, T> {
    ServerLevel level(); RecordView record(); String step(); S settings();
    T state(); void state(T next);                 // encoded and written at once (a value its codec refuses throws here)
    long now();                                     // the overworld's game time
    Optional<ServerPlayer> player();                // at a deadline: the online holder, if any; empty when nobody is there
    Optional<Activity> session();                   // the acting player's session, for a step's own timed input [check 16]
    Set<ServerPlayer> holders(); Optional<TargetSpec> spec(); List<Anchor> anchors();
    RuleContext.Builder rules();                    // level, actor and main-hand item, the target with drawn and live numbers [check 16]
    void pass(double score);  void fail(double scoreSoFar);  default void fail() { fail(0); }  void skip();
    void failStint(Component reason);               // only where the type offers fail_stint, never on ore
    void refuse(Component reason); void touch();
    int inputsWanted(); DrawResult draw(int count);
    void choreograph(ResourceLocation id, int ticks, CompoundTag params);   // params at most 1 KiB
    void setExpected(BlockPos pos, BlockState state); void place(BlockPos pos, BlockState state);
    void handOff(Target target, ResourceLocation targetFile);
}
```

Resolving takes effect after the call returns; the first resolution in a call wins. Segment 4 adds props (and reading another step's), and a draw by ingredient for the garden's four different seeds [check 16].

### 4.6 A failed step: `OnFail` (open)

| Data | The step ends | Its score | Then |
|---|---|---|---|
| `count_as_missed` (default) | `FAILED` | the share the type reported (`fail(scoreSoFar)`; misses 0) | the sequence goes on |
| `end_with_score` | `PASSED` | the share the type reported | the sequence goes on |
| `fail_stint` | (the stint ends `FAILED`, its inputs lost) | none | nothing |

A failed or passed step's score enters a yield's weighted mean alike; a step with no score counts 0 there. `fail_stint` is refused at load in a sequence an ore target file names. **`failStint(reason)`** (a step type's own loss, a live session's timer) is allowed only when the type offers `FAIL_STINT`, and never on ore; it does not need the step's `on_fail` to say `fail_stint` [review 5].

### 4.7 Inputs

```java
public enum InputReturn { NEVER, ON_COMPLETE }   // frozen
public sealed interface DrawResult { record Drawn(List<ItemStack> stacks); record Lacking(int have, int want); }
```

A step's `input` is drawn from the acting player's inventory, then offhand, all before `begin` (or as the type calls `draw`). **A required step with inputs refuses to begin, with a reason, while the player lacks them; it never fails for it.** Drawn stacks are written into the record at once with the step that drew them. Leaving never gives them back; **a failed stint loses them all**; completing gives back those marked `on_complete`, to the player the yield goes to; **a reset or a gone target drops them as items at the target** (lost, logged, when it is not loaded) [check 24].

### 4.8 The reasons

```java
public enum StintEndReason { COMPLETED, FAILED, TARGET_GONE, RESET_BY_COMMAND }   // frozen; no ABANDONED (C3)
public enum StepReason { PASSED, FAILED, SKIPPED, LEFT, DEADLINE_PASSED, COMPLETED_BY_COMMAND }   // frozen
```

`SKIPPED`: moved past when the next required step resolved, or skipped by its own type. A disturbed held zone ends its stint `FAILED`, the end's detail naming the cause. **`/stint prune`** removes a record outright and posts no end (it is not one of the end reasons) [check 24].

### 4.9 A live mechanic: `LiveMechanic<M, C, A, L>` (the interface now; the stub in 0.1.0)

```java
public interface LiveMechanic<M, C, A, L> {
    DataResult<M> settings(StepSettings in);           // the session step's settings.mechanic_settings
    StepFormat<C> checkpoint();
    StreamCodec<RegistryFriendlyByteBuf, A> acts(); Class<A> actType();
    StreamCodec<RegistryFriendlyByteBuf, L> changes();
    default Party party(M settings) { return Party.ONE; }     // the cap from data [check 7]
    default void tick(LiveContext<M, C, L> ctx) { }           // while held and loaded (C5); not called in 0.1.0
    default void act(LiveAct<M, C, A, L> act) { act.ctx().refuse(Component.translatable("stint.act.none")); }
    default void deadline(LiveContext<M, C, L> ctx) { ctx.failStint(Component.translatable("stint.live.timed_out")); }
}
public interface LiveContext<M, C, L> extends StepContext<M, C> { void send(L change); void checkpoint(); }
public record LiveAct<M, C, A, L>(LiveContext<M, C, L> ctx, A act, ActSource source) { }
public record Party(int max) { public static Party upTo(int n); }
```

**`stint:live_session`** is the step type that runs one: `{ "id": "session", "type": "stint:live_session", "length": <quantity>, "settings": { "mechanic": "<id>", "mechanic_settings": { ... } } }`. It is time-gated (its `length`, a Heddle quantity worked out when it opens: the garden's scales with difficulty), offers `count_as_missed` and `fail_stint`, and at its deadline asks the mechanic. **In 0.1.0 it is a stub:** it begins, stores the mechanic's first checkpoint in the record's `live`, and resolves at its deadline; it calls no `tick`, sends no live change and admits one holder. Segment 8 makes it real behind these signatures, adding hooks (begin, holders changed, chunks loaded and unloaded, the stint ended) as default methods.

### 4.10 Events (NeoForge's game bus)

```java
public abstract class StintEvent extends Event { RecordView record(); Optional<ServerPlayer> player(); }
public final class StintBegunEvent extends StintEvent { boolean fromRelease(); }
public final class StepResolvedEvent extends StintEvent { StepView step(); StepReason reason(); }
public final class StintEndedEvent extends StintEvent { StintEndReason reason(); Optional<Component> detail(); }
```

Posted after the record changes and before the change is sent. Notices, not cancellable; the record is a snapshot.

### 4.11 Hand-offs and yields

A **yield** is the sequence's `yield` list: Heddle outcomes run on the harvest's drops. A **hand-off**: `StepContext.handOff(Target, targetFile)` records a new target released, and every target in a harvest's `handedOff` list is recorded under the sequence's `hand_off` (logged and not recorded when the sequence names none) [check 24].

## 5. The client half (`dev.acemagex.stint.api.client`; client code only)

```java
public final class RegisterStintClientEvent extends Event implements IModBusEvent {
    public <A> void stepClient(ResourceLocation stepType, StepClient<A> client);
}
public interface StepClient<A> { default void shown(ClientStepQuery q) { } default void forgotten(ClientStepQuery q) { } }
public record ClientStepQuery(ClientRecord record, ClientStep step) { }
public final class StintClientApi {
    public static ClientRecords records();
    public static <A> void act(TargetIdentity target, String step, A act);   // the server refuses it unless the step type takes client acts
}
public interface ClientRecords {
    Optional<ClientRecord> get(TargetIdentity identity); Optional<ClientRecord> at(BlockPos member); Optional<ClientRecord> of(Entity entity);
    void onUpdate(Consumer<ClientRecord> listener); void onRemoved(Consumer<TargetIdentity> listener);
}
public record ClientRecord(TargetIdentity identity, ResourceLocation targetFile, boolean released, Optional<ResourceLocation> sequence,
                           List<ClientStep> steps, Map<String, Double> numbers, List<BlockPos> members, Set<UUID> holders) { }
public record ClientStep(String id, ResourceLocation type, StepState state, OptionalDouble score, OptionalLong deadline, Optional<CompoundTag> shown) { }
```

`ClientRecord` holds what the summary carries (section 8.1). Registered in Stint's client `@Mod`, so a dedicated server never loads a client half (rule 4). 0.1.0 keeps the client map, the mark's note handler and the act sender; it draws nothing. `LiveClient` and choreography on the client come with segments 4 and 8.

## 6. The data formats

Each file has a whole-number `format` (1; a higher one refused), a JSON Schema in `suite/stint/schemas/`, and a page ([data formats](data-formats.md)). **A pack may not write under `stint:`**; file IDs and step type IDs are at most 64 characters (they travel in every summary).

### 6.1 A target file: `data/<namespace>/stint/target/<path>.json`

```json
{ "format": 1, "kind": "heddle:block_blob", "blocks": "#mypack:veins/tin", "max_size": 64, "unbreakable": true,
  "floor": "ore", "numbers": { "richness": { "type": "random", "min": 0, "max": 100, "whole": true } },
  "shown": ["richness"], "sequence": "mypack:vein/tier1" }
```

| Key | Meaning |
|---|---|
| `format` | 1 |
| `kind` and the kind's settings | Heddle's (`Targets.read`, every key not Stint's). A kind must not use Stint's key names (to be listed in Heddle's `targets.md` [check 6]) |
| `sequence` | Required: the sequence a new stint on this target plays |
| `floor` | **Required:** `"ore"` (the builder's floor) or `"none"` [check 19]; a zone is never `"ore"` |
| `numbers` | Named Heddle quantities drawn once when the record is first written, with the target in the context; kept through a reset |
| `shown` | At most 8 of those numbers, sent to clients |
| `watch` | Zones only: `{ "above": <0 to 8> }`, layers above the box that are watched too |

The pack's vein blocks must not set `requiresCorrectToolForDrops`: the harvest breaks them with no tool, and such a block then drops nothing [check 23].

### 6.2 A sequence file: `data/<namespace>/stint/sequence/<path>.json`

```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "rest", "type": "mypack:wait", "optional": true, "length": 1200 },
    { "id": "strike", "type": "stint:beat", "on_fail": "count_as_missed", "settings": { "period": 10, "window": 2 } } ],
  "harvest": true,
  "yield": [ { "score": { "strike": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } } ],
  "hand_off": "mypack:log/felled" }
```

| A step's key | Meaning |
|---|---|
| `id` | Unique in the sequence, `[a-z0-9_]`, 1 to 32 characters |
| `type` | A registered step type's ID; `stint:mark` only first, and required |
| `optional` | Default false |
| `length` | A Heddle quantity of ticks, worked out when the step opens (at least 1): the step is **time-gated**, its deadline that many ticks after it opens; absent: open |
| `on_fail` | `count_as_missed` (default), `end_with_score`, `fail_stint`; must be in the type's `offers()` (section 4.6) |
| `needs` | A Heddle condition, asked when the step begins, with the player's main-hand stack as the item |
| `input` | `{ "item": <ID or #tag>, "count": <quantity>, "returns": "never" or "on_complete" }` (one object: the contract's `"input"` and `"return_inputs"` side by side, folded) |
| `settings` | The step type's own settings, an object, given to `StepType.settings` [check 6] |

Any other key on a step is refused, so a key Stint adds later never meets a type's. The sequence's own keys: `steps` (1 to 32, the last required), `harvest` (default true), `yield` (each `{ "score"?: { <step>: <weight above 0> }, "run": <outcome> }`), `hand_off`. **Optional steps** before the first required one are open from the start; between two required ones they are open together, in any order, until the next required step resolves, then any still pending is `SKIPPED`. A time-gated optional step's deadline starts when it opens.

### 6.3 The checks at load

A file that fails any of these is refused with one log line naming it; the rest load:

1. Format, keys, IDs (`stint:` refused for pack files), step IDs unique, 1 to 32 steps, the last required, `stint:mark` only first.
2. Every step's type registered; its settings accepted by the type; `on_fail` in the type's `offers()`.
3. A target file's `sequence` loaded; a sequence's `hand_off` naming a target file that loaded (until nothing changes).
4. **The floor, for a target file with `"floor": "ore"`:** its sequence has no `on_fail: fail_stint`, no `stint:live_session`, a required step's `needs` only `heddle:tool_can`, and `harvest` true; the target file is refused, the sequence itself stays loaded for other targets. A zone with `"floor": "ore"` is refused. The yield's outcomes must not change the count, which no load check can see: a rule for the pack.
5. A zone file's largest box (its kind's `max_size`) and `watch.above` within a watch's 65,536 positions.
6. A blob file's `max_size` (Heddle's `heddle:block_blob` setting, default 64) at most Stint's ceiling of 64 (`Readers.MAX_BLOB`, the summary's member list): the file sets each vein's size.

## 7. The record

### 7.1 The saved file

One `SavedData` named `stint_records` in the overworld's data storage (`data/stint_records.dat`). **Stored form, format 1:**

```
{ format: 1, targets: [ {
    target: <Heddle Target>, file: "<target file ID>", numbers: { <name>: <double> }, begun: <game time>,
    released?: true,                                   // and then none of the rest
    sequence?: "<ID>",
    steps?: [ { id, type, state, score?, opened?, deadline?, reason?, data?: { format, value } } ],   // data present: the step has begun
    inputs?: [ { stack, step, returns } ],
    props?: [ <opaque line> ], props_format?: 1,       // not written by 0.1.0 (segment 4: Heddle 0.10.0's lines with their step)
    live?: { format, value },                          // a live mechanic's checkpoint
    playing?: { id, start, ticks, params },
    expected?: { box, palette: [<block state>], bits, data: <long[]> }   // a held zone's expected blocks
} ] }
```

- **`target`** is Heddle's `Target` form, and **`file`** names the target file (the contract's record line says `"target"`; named `file` here so it does not sit beside Heddle's `target`). Heddle's `Target`, `TargetIdentity` and `Anchor` forms are embedded, so a change to their codecs is a Stint file migration [check 15].
- **A step's `data`** is its type's state under the type's own format, encoded whenever the state changes (so a save never meets a value its codec refuses), read only when the step is next used; a state of a newer format fails that step's call (logged), not the file. Its presence marks a step as begun [check 10].
- **What can go wrong on disk** [check 15]: a record that cannot be read is kept as it was and written back, never dropped; a record that cannot be written keeps its last good form; a file of a newer format is **frozen**: nothing is read, it is never written over (`setDirty` refused), and stints refuse to begin with a reason (`DimensionDataStorage` would make a fresh empty file of a throwing load and overwrite the real one, so Stint's load never throws).
- **A record whose sequence changed** (its steps' IDs or types differ from the sequence now loaded) is kept and cannot be played: a touch is refused with a reason, logged once, until an operator resets or prunes it [check 15]. Settings changes alone are fine.
- **The holder is never saved.**

### 7.2 The indexes (in memory)

Built when the file loads, kept as records change, each record remembering exactly what it was indexed under: **member to record** (a blob's), **chunk to records** (every chunk a blob's members or a zone's box touch), **entity UUID to record**. A position inside a zone is found by a box test over its chunk's zones. Entity records are not indexed by chunk (they are found by their entity).

### 7.3 Clean-up

| When | What |
|---|---|
| A stint completes | The record is removed; members the harvest could not take keep a released record with the same numbers |
| A stint fails | The record is removed, its inputs lost |
| `/stint reset` | Released: target, file, numbers, begun; inputs dropped at the target |
| A blob's chunk loads, or it is touched | The kind's `stillThere`: `GONE` ends it `TARGET_GONE` (inputs dropped at the target) |
| A zone in play | Judged by its watch, never by its kind's `stillThere` (whose `ground` condition a garden's own tilling would fail) [check 13]; a released zone asks the kind |
| A creative player breaks a member (C20) | Allowed by Stint's guard; checked at the end of the tick, ends `TARGET_GONE` |
| An entity target is killed or discarded | `TARGET_GONE`; a null removal reason (a chunk unloading), unloaded or changed dimension keep it [check 11] |
| `/stint prune` | Removed outright; no end posted |

## 8. Sending

Payloads, network version `"1"` (any change moves it): `stint:summary` (to a client; summaries), `stint:forget` (identities to drop), `stint:holders` (an identity's holders), `stint:choreography` (identity, ID, start, ticks, params), `stint:act` (to the server: identity, step, the act's bytes, at most 1 KiB, all of which must be read; at most 4 acts a player a tick), `stint:format` (never sent; its version is checked at login). `stint:live` comes with segment 8.

### 8.1 The summary

`{ format: 1, identity, file, sequence?, released, steps: [ { id, type, state, score?, deadline?, shown? } ], numbers: { <shown name>: <double> }, preview: [ { key, value } ], members: [<packed long>], playing? }`.

- **The cap: 8 KiB encoded** (`Summary.MAX_BYTES`), measured in encoded bytes. Every field is bounded: an identity whose key is at most 256 characters (longer refused at begin), file and type IDs at most 64, step IDs 32, 32 steps, 8 numbers, 8 preview lines, 64 members (a blob file's `max_size` above 64 refused at load, a larger blob refused at begin as a backstop), params 1 KiB, a step's shown data 4 KiB. `fit` drops, in order, resolved steps' shown data, every step's, the preview past 4 lines, and the choreography playing; what is never dropped (identity, file, steps, numbers, 4 preview lines, members) is under 7 KiB at every bound, shown by `SummaryTest` [check 8].
- **The preview is built on the server** (Heddle's ask): a translation key `stint.number.<name>` and the value for each shown number, which a client makes text of. A Jade plugin and the lines a describer would draw come later.
- **Members are always sent,** so every client holds every member and so every chunk of the target.

### 8.2 When

| When | Sent |
|---|---|
| A chunk is sent to a player (`ChunkWatchEvent.Sent`) | Each record in it counts one more chunk for that player; at the first, its summary |
| A player stops watching a chunk (`UnWatch`) | Each record in it counts one fewer; at zero, `stint:forget` [check 9] |
| An entity with a record starts or stops being tracked | Its summary; a forget |
| A record begins | Every player already watching one of its chunks starts holding it |
| A record changes | Its summary, once per tick at the tick's end, to every player holding it [check 24] |
| A record ends | `stint:forget` to every player holding it |
| Logout, a change of dimension | The player holds nothing; the client empties its map |

## 9. The world's clock

- **Every stored time is the overworld's game time:** `begun`, a step's `opened` and `deadline`, a choreography's `start`.
- **Deadlines are found** by a queue ordered by deadline, checked each server tick. A deadline that has passed is resolved when its target is loaded (a blob's or zone's identity chunk; an entity found); otherwise it waits and is tried again once a second, when a chunk of the target loads (`ChunkEvent.Load`, acted on at the next tick on the server only), when an entity record's entity joins a level (`EntityJoinLevelEvent`) [check 10], and when the target is touched.
- **A deadline always resolves its step** with `StepReason.DEADLINE_PASSED`: the type's `deadline` decides, and what it leaves unresolved fails. Its player is the target's online holder in the target's level, if there is one, so the next step begins at once; a deadline resolved with nobody there opens the next step but does not begin it: **a step begins only with a player present** (the next touch begins it), and **a stint completes only with the whole target loaded and a harvesting player** (section 10.5).

## 10. The session, the mark, failing, the yield

### 10.1 The session

- **Activity kind `stint:session`:** priority 20; claims `heddle:attack` and `heddle:beat`; `whenOutranked(END)`; ends on death, logout and change of dimension; kept through a reload; survival only; idle 1,200 ticks and 8 blocks from the target's box, **constants in 0.1.0** (Heddle fixes an activity kind's rules at registration, before a server config loads [check 20]; the author tunes them in play); key the identity's `asKey()`; anchored around the blob's members' box or the zone's box, or following the entity.
- **One holder per act-driven target**, kept in memory, never saved. Another player's touch while a session runs is refused ("<name> is working this"); when it ends, anyone may take over. **A player touching a second target leaves the first** (leaving loses nothing) [check 20].
- **Ending the session is leaving,** never ending the stint (C3); the open steps hear `left`.
- **Stint's touch guard** (`stint:records`), at a blob record's members, any state: a creative player's game break passes first (C20), and the record is checked at the end of the tick; Stint's own harvest passes; every other break is refused; another player's suite `INTERACT` at a held record is refused (the game asks guards for breaks and placements only) [check 21]. Zones get no guard: they are watched.

### 10.2 The mark: `stint:mark`

- **The click:** Stint listens to `UnusedUseEvent` at `EventPriority.HIGH`; on a block or an entity it calls `Stints.touch`; `Begun`, `Resumed` and `Refused` handle the click (a refusal's reason on the action bar); `NotThis` leaves it to a knack.
- **The note** (one `long` under `stint:mark`): a hash of the identity of the record the client holds at the hit block or entity, 0 for none (`net/MarkNote.of`, in common code, so the test row builds it with Stint's own code). The server compares it with its own answer and acts on its own view; a disagreement is logged at debug.
- **The step type** passes at once, scored 1, when it begins; only first in a sequence. **On a released record** the members and numbers are reused.

### 10.3 Failing

Only `failStint` (where the type offers it), an `on_fail: fail_stint` failure, a live mechanic's deadline, and a held zone disturbed end a stint `FAILED`. Then: inputs lost, the zone's watch stopped, the sessions ended, the record removed, `StintEndedEvent(FAILED, detail)` posted, a forget sent, every online holder told the reason.

### 10.4 A held zone

- **Begun only when** its watched box (the box and `watch.above` layers) is within 65,536 positions and the build height, wholly loaded, and overlapping no other record [check 12]. Its expected blocks are the box as it is then.
- **Watched while in play,** held or not (C5); stopped when any of its chunks unloads, and started again when all are back, after comparing the stored expected blocks with the world [check 14]. A restart is the same path.
- **The author's C12, applied by Stint** [check 3]: a change at a position expected to be air counts only when Heddle names its cause; an unnamed one (snow, a vine) does not, and becomes the expected block there. Since the rule compares the block the holder expects, an unnamed change that keeps the block and its fluid and changes only the block's properties (grass turning snowy under that snow) does not count either: **the author's, 2026-12-12** (proposed by B-142 and accepted: "A change can count only if a known cause made it. That's fine for now."; without it, natural snow on a grass plot would fail it, which the C12 answer's "snow falling" example meant not to). Any other change counts: a block replaced, a fluid coming in, anything Heddle names a cause for. The comparison after an unload or a restart has no cause, so it follows the same rule. A counting change fails the stint, the cause in its reason.
- Stint's own changes go through `place` and `setExpected`, written into the stored expected blocks; while a zone is unwatched, `place` sets the block directly.

### 10.5 Completion and the yield

When the last required step resolves: pending optional steps are skipped; **if the sequence harvests, the whole target must be there (`stillThere` = `THERE`) and the acting player in its level, not creative or a spectator** (a creative break drops nothing); otherwise the record waits, every required step resolved, for the next touch by such a player [check 2]. Then the kind's `harvest`; the yield's outcomes run on the drops with the target's numbers in the context and the weighted mean of the named steps as the score; the drops and the returned inputs go to the player (inventory first, the rest at their feet); experience as orbs; hand-offs recorded; `StintEndedEvent(COMPLETED)`; the record removed. **Qualia absent:** a `qualia:` outcome is Heddle's stand-in, and the yield is plain.

## 11. Commands and scripts

- **`/stint`** (permission level 2): `inspect <pos>` or `inspect entity <entity>` (file, sequence, steps with states, scores and deadlines, numbers, holders, inputs), `reset`, `complete` (every pending required step `COMPLETED_BY_COMMAND` scored 1, optional ones skipped; the yield to the command's player if a harvester, else the record waits), `prune`; `prune unloadable`. Under the test switch: `test bulk <n>`, `test save` (answers the milliseconds), `test clear_bulk`, `test restart`, `test reload` (section 12). And `/stintclient` on a client: the records that client holds.
- **The KubeJS plugin** (`compat/kubejs/`, found through `kubejs.plugins.txt`): `StintEvents.begun`, `stepResolved`, `completed`, `failed`, `ended` (server notices), and a read-only global `Stint` with `recordAt(level, pos)`, `recordOf(entity)`, `byKey(level, identityKey)` and `count(level)`. Typings in `suite/stint/typings/stint.d.ts`.

## 12. The test switch and the test world (module T)

- **`-Dstint.test=true`** registers `stint:test_open` (an open step that counts the acts it gets, passes on an act of a score from 0 to 1 and fails on a negative one at a quarter; offers all three consequences; takes no acts from clients, so T3 checks the server-only refusal on it) and `stint:test_mechanic` (a live mechanic with a counter checkpoint; its deadline fails the stint), and `/stint test`. With Heddle's own `-Dheddle.test=true` a stand-in player may hold a session.
- **`/stint test restart`** is the in-run restart stand-in [check 23]: it saves the record file, drops the engine (sessions, watches, the deadline queue, the senders' counts), reads the file back through its factory, and starts a new engine on it, so the indexes, the deadline queue and the zone comparison run as after a restart, in one server.
- **Test content** (vanilla only, written by the test world's script under the pack's namespace while the switch is on): a blob of `minecraft:clay` (no tool needed, four clay balls each) [check 23], one of `minecraft:bedrock` with `unbreakable` and `"floor": "ore"` (the creative exception and the guard), a zone, and a `minecraft:cow` with no AI as the entity target (an armor stand consumes a real client's right-click) [check 23].
- **The rows** (contract, "3. Stint's core"; built as [testing.md](testing.md) lists them): module T, run together: T1 files and load checks; T2 the mark through Heddle's own server path with the note from `MarkNote.notes`, the record and indexes, a second stand-in refused while the first holds and then taking over, leaving keeping the stint (no act of a player's ends it), completion, the guard and C20's creative exception; T3 steps (inputs drawn, a client act refused for a server-only step, no return to pending, returned on completion, lost on failure, a required step lacking inputs not begun and not failed, the live session stub failing at its deadline); T4 the clock (a deadline passing while its chunk is unloaded, resolved at load); T6 entities (a record surviving its chunk unloading, ended when killed); T7 a held zone (fails on a changed ground block and on water flowing in; not on a walk-through, nor on unnamed changes in its air or of a block's properties); T8 the yield (a Qualia outcome on a test quale; with `--drop-mod qualia`, plain). Module U, each alone: U1 persistence (`/stint test restart` and `/stint test reload`, Stint's part of a /reload, which a real /reload would cut off from the runner), U2 5,000 records saved and timed. Optional steps' skipping is `ProgressTest`'s. **And** the bare server (Heddle and Stint alone).
- **JUnit** (no game): sequences, no return to pending, the load checks and the floor, the summary at every bound, a record's stored form round trip with deadlines in game time, `MarkNote`.
- **Only a real client shows** (the author's page): the mark by right-click on a block and on the cow; a second player seeing the first's record change; walking out of view distance and back; the `/stint` commands; a creative non-holder breaking a held vein block.

## 13. The version rule, checked against Heddle's releases

**The rule** (contract, "The discipline it needs"): while 0.x, a patch never breaks; a minor may add, and may break only where its sketch says so, every break named in the release note, a changed stored or data format with a migration, every dependent rebuilt and released in the same segment; from 1.0 a break moves the major. **A break:** a removed or changed public method, type or constant; a new abstract method on an interface system mods implement; a stored or sent format read differently; a data field's meaning changed, **a data key newly required or a default changed**; an event's timing changed; **an interface mods implement called at new moments, from new origins or with new values** [check 22].

**How Heddle's releases actually behaved** (its README's change list; Heddle has no written rule):

| Release | Kind | What changed | Under Stint's rule |
|---|---|---|---|
| 0.5.1 | patch | "no public signature changes and no file format changes" | allowed |
| 0.6.0 | minor | records gained components (one-component patterns stop compiling); `reason`, `subject`, `heddle_*` no longer handed to `parse`; rule types server-only by default; a negative merge throws | breaks, each named: allowed |
| 0.7.0 | minor | Heddle-only interfaces gained methods; the network version moved to "2" | a sent-format break, named: allowed |
| 0.7.1, 0.7.2 | patch | fixes and a client setting; "no API, payload or file format changed" | allowed |
| 0.8.0 | minor | safeguards; added types | allowed |
| 0.9.0 | minor | the note's type changed (Knack rebuilt as 0.3.0 in the segment); guards called from the game's events (an implemented interface called from new origins); `TouchKind` gained `PLACE`; `ActivityAnchor`, `TouchQuery` gained components; `heddle:activities` gained stored fields **without moving its format** | breaks, named; the last is laxer than Stint's rule, which moves a stored format's number for any new field |

So Heddle kept the rule in practice, and Stint's stored-form rule is stricter. **Ranges** (the plan session's call, recommended by the check): under a rule that lets a minor break, an open range (`[0.9,)`) turns a break into a crash at first use, not a refusal at load (Knack 0.2.3 against Heddle 0.9.0); while 0.x, a mod requiring Stint could declare `[0.y,0.(y+1))`, and Stint Heddle the same way. 0.1.0 keeps `[0.9,)` until the plan session decides.

## 14. What breaks if a field is added later

| Form | Adding an optional field | Why |
|---|---|---|
| The record file | Not a break if the format number moves: a newer Stint reads the old file, an older one freezes the newer file | A codec drops unknown fields on save |
| A step's or mechanic's state | The type raises its own format and adds a migration | Each state carries its own format |
| The props' lines | `props_format` moves with a migration | Segment 4 will store Heddle's lines there |
| The summary and every payload | A break of the network version: an old client is refused at login | A stream codec has no unknown fields; a new payload (segment 15's step changes, segment 8's live changes) also moves it, in a minor whose sketch names it |
| A data file | Not a break for old files; an older Stint refuses a newer file that uses the key | Unknown keys are refused; step settings sit under `"settings"`, so a Stint key never meets a type's |
| `StepContext`, `LiveContext`, `RecordView`, `StepView`, `StintRecords` | Not a break | Only Stint implements them |
| `StepType`, `LiveMechanic`, `StepClient` | A default method: not a break; an abstract one: a break | System mods implement them |
| An api record | A break for constructors and patterns | Java records |

## 15. Worked examples, written against this api

### 15.1 The tiered vein (Stint's own types, the pack's data; segment 4 builds `set_props`, `beat`, `drive`)

```json
{ "format": 1, "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "strike", "type": "stint:beat", "on_fail": "count_as_missed",
      "settings": { "period": 10, "window": 2,
        "count": { "type": "clamp", "value": { "type": "sum", "terms": [ { "type": "target_number", "name": "size" }, 4 ] }, "min": 12, "max": 60 } } } ],
  "yield": [ { "score": { "strike": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } },
             { "run": { "type": "qualia:set_quale_from_number", "quale": "mypack:richness", "carrier": "item", "number": { "type": "target_number", "name": "richness" } } } ] }
```

Tier 2 adds `{ "id": "spikes", "type": "stint:set_props", "input": { "item": "mypack:spike", "count": { "type": "clamp", "value": { "type": "round", "value": { "type": "product", "factors": [ { "type": "target_number", "name": "size" }, 0.1 ] } }, "min": 2, "max": 4 }, "returns": "on_complete" }, "settings": { "prop": "mypack:spike" } }` and `{ "id": "drive", "type": "stint:drive", "settings": { "props": "spikes", "effect": "mypack:vein_split" } }`. The beat's Java, so a system mod sees the shape:

```java
final class Beat implements StepType<BeatSettings, BeatState, BeatHit> {
    public Class<BeatHit> actType() { return BeatHit.class; }      // server only: clientActs() stays false
    public void begin(StepContext<BeatSettings, BeatState> ctx) {
        final int count = (int) ctx.settings().count().value(ctx.rules().build());
        ctx.session().ifPresent(owner -> HeddleApi.timedInputs().start(ctx.player().orElseThrow(), BEAT, owner,
                TimedInputSpec.of(/* period, window, count */).data(/* the record's key and ctx.step() */)));
    }
    public void act(StepAct<BeatSettings, BeatState, BeatHit> a) { /* add the hit; at the run's end, pass(hits / count) */ }
    public void left(StepContext<BeatSettings, BeatState> ctx) { ctx.pass(ctx.state().share()); }   // unplayed beats missed
}
// its TimedInputHandler, on each beat: the record by StintApi.records(server).byKey(owner.key()), then
// StintApi.stints().act(player, record.identity(), stepFromData, BeatHit.of(result))
```

### 15.2 A toy system mod: a garden-like live mechanic and a felling step on an entity

```java
@Mod("toygarden")   // neoforge.mods.toml: requires heddle and stint
public final class ToyGarden {
    public ToyGarden(IEventBus modBus) {
        modBus.addListener(RegisterStintEvent.class, e -> { e.liveMechanic(id("plot"), new Plot()); e.stepType(id("fell"), new Fell()); });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, ToyGarden::stake);
    }
    static void stake(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !holdsTool(p)) return;
        switch (StintApi.stints().begin(p, id("plot"), new Touched.Box(staked(p, e.getPos())))) {   // its target file: heddle:zone, "floor": "none"
            case StintStart.Begun b -> e.setCanceled(true);
            case StintStart.Refused r -> p.displayClientMessage(r.reason(), true);
            default -> { }
        }
    }
}
final class Plot implements LiveMechanic<PlotSettings, Board, TileAct, BoardChange> {
    public DataResult<PlotSettings> settings(StepSettings in) { return PlotSettings.read(in.json(), in.rules()); }
    public Party party(PlotSettings s) { return Party.upTo(s.maxHolders()); }
    public void tick(LiveContext<PlotSettings, Board, BoardChange> ctx) { /* grow; ctx.place(pos, weed); ctx.send(change) */ }
    // deadline: the default fails the stint ("If the timer runs out, they lose.")
}
// { "id": "session", "type": "stint:live_session", "length": { <the tier's timer, a quantity> },
//   "settings": { "mechanic": "toygarden:plot", "mechanic_settings": { "max_holders": 4 } } }, with "harvest": false

final class Fell implements StepType<FellSettings, FellState, Cut> {     // on a heddle:entity target
    public boolean clientActs() { return true; }                          // a cut is the player's aim
    public Set<OnFail> offers() { return EnumSet.of(OnFail.COUNT_AS_MISSED, OnFail.END_WITH_SCORE); }
    public void act(StepAct<FellSettings, FellState, Cut> a) {
        final FellState s = a.ctx().state().cut(a.act());
        a.ctx().state(s);
        if (s.through()) { a.ctx().handOff(logTarget(a.ctx()), id("log")); a.ctx().pass(s.score()); }
    }
}
```

It names only `dev.acemagex.stint.api` and `dev.acemagex.heddle.api`; its board's real blocks go through `place`, so its own watch never reports them; its loss is the mechanic's `deadline`, and a disturbed plot is Stint's.

### 15.3 `stint:carve` and `stint:trace` (segment 15)

```json
{ "id": "carve", "type": "stint:carve", "on_fail": "end_with_score", "settings": { "resolution": 16, "pattern": "mypack:stave/oak_rod" } }
{ "id": "inscribe", "type": "stint:trace", "settings": { "paths": "mypack:sigil/ember", "tolerance": 0.08, "rate": 20 } }
```

Both take client acts (`clientActs` true: a chip with its size, 1, 2 or 3 by C21, and quantised samples), keep their state in the record, and show it in the summary: a 1 by 1 by 2 log's mask at 1/16 is 1,024 bytes, inside a step's 4 KiB of shown data. Changes as small messages (the contract's "then as small changes") would be a new payload, a network version's move in segment 15's minor, named in its sketch. Block-resolution carving is a **zone** target with `place` (a blob's members cannot shrink) [check 26].

## 16. Open points

**The plan session's answer (2026-12-11):** each default below stands; the blob's size became the target file's `max_size` with Stint's ceiling 64, refused at load; the session limits stay constants, written down with what making them data would take ([data formats](data-formats.md)); the dependency ranges are a suite-wide question for the author. **For the plan session (told 2026-12-11; each taken here as the check recommended, to be overridden by message):** `floor` required; step settings under `"settings"`; C12 applied by Stint; client acts off by default; `OnFail` open; session limits as constants; a blob over 64 members refused; the record's `file` key; `input` as one object; the test module's letter T and `test restart`; and Heddle's and Stint's dependency ranges (left `[0.9,)`; bounded ranges recommended while 0.x). **For the plan session to reconcile with B-141:** props as Heddle 0.10.0's `PropLine` with their owning step (segment 4). **For segment 9's tool change:** section 3's two additions. **Contract wording to correct when the build is recorded** [check 26]: a zone may be 64 on every axis (a watch 65,536 positions); block-resolution carving is a zone target; `records(MinecraftServer)`.

**For the author: none.** C20 is built as answered: "A player in creative mode may break a vein block by hand", a survival operator may not.

**Not in 0.1.0, on purpose:** anything that draws; `set_props`, `beat`, `drive`, choreography's client side (segment 4); the pack's veins (segment 5); a party and real live sessions (segment 8); `carve` and `trace` (segment 15); `tools/suite.js check`'s rule for system mods (segment 9).

## 17. The order of building, in commits

1. The sketch (`284a4c9d`). 2. The module (`764f7fb4`). 3. The frozen enums and the sequence logic (`42f37317`). 4. The api types, readers, record file and summary (`2f644fcc`). 5. The engine, sessions, zones, sending, commands and wiring, with the first review round's fixes and this second sketch (`8309ee76`). 6. The client half, the KubeJS plugin and the test world's modules T and U (`9b8963d2`). 7. The engine review's fixes: a changed sequence skipped on every path, a partial harvest's members kept in a record of their own, a deadline's player, the client's NBT reads, the event before the send, a zone's completion. 8. Schemas, typings, the mutants, pages and the author's page; the rows run.
