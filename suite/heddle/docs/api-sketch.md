# Heddle 0.2.0: the public surface, on paper

Backlog B-095 (phase 1, segment 2a). This is the sketch the brief asks for before any implementation: every public type in `dev.acemagex.heddle.api`, with its signature and one line on what it promises. Nothing here is built yet. Once agreed, it becomes the mod author's documentation under `suite/heddle/docs/` (or is replaced by it).

Sources: [Heddle's contract](../../../knowledge/apis/suite-heddle.md), [Qualia's contract](../../../knowledge/apis/suite-qualia.md), the gameplan's "Five shapes fixed in phase 1", and the brief. NeoForge names were checked against 21.1.265 with `javap` on 2026-12-01 (`OnDatapackSyncEvent.getPlayer`/`getRelevantPlayers`, `PayloadRegistrar.playToClient`/`versioned`, `PacketDistributor.sendToPlayer`/`sendToAllPlayers`, `FluidStack.getComponentsPatch`, `ModLoader.postEventWrapContainerInModOrder`, `AddReloadListenerEvent`, `RegisterCommandsEvent`).

**Marks.** A line ending **(choice)** is a decision this sketch makes that the contract or the brief left open; each is listed again under "Choices" at the end.

**Status.** Agreed by the plan's session (f6861012) on 2026-12-01 with six changes, all folded in below (revision 2): (1) rules bind late and heal themselves when types change; (2) `DataFormat` takes the oldest format its owner reads; (3) a sync channel's value comes from the server; (4) `heddle:sync` skips a channel it does not know; (5) what a made notice's listener may do with the outputs; (6) four small ones together (a rename, `rules()` with no server, the KubeJS claim checked, exact equality in `compare`). The reviewer's six notes on revision 1 are folded in too. **Built in Heddle 0.2.0;** this page is now the design record, and the documentation for mod authors is the other pages in this folder (start at [the README](../README.md)). Where the build differs from revision 2, each now written into the tables below: `DataFormat.Builder.build()` requires a change line for every version from 2 to the current one; `heddle:score` was added; `/heddle made` was added; a few small api members ("Small members added in the build"); and every command returns a number a script reads ([commands](commands.md)).

## The shape in one paragraph

Heddle keeps three lookups of its own (not game registries), keyed by type ID: condition types, quantity types (the author named this registry "quantities" on 2026-12-01; the contract first called it the numbers registry) and outcome types. A **type** turns the JSON settings of one rule into a **rule** object; a rule answers when handed a **context**. Rules are read from JSON through Heddle's reader (also exposed as Codecs). What the reader hands back for any `{ "type": ... }` is Heddle's own **bound rule**: it holds the type ID and the settings, resolves them against the lookup, and resolves again whenever the lookup's generation has moved, so a later source of types (segment 2b's scripts) joins the same lookup and rules read before it heal by themselves. A **merger** is registered per data component type; Heddle walks two carriers' components and asks the mergers. The **made notice** is a NeoForge event. **Sync** is one Heddle payload carrying any number of named channels, sent on join and after `/reload`. **Data formats** are checked by one helper. Everything a mod registers, it registers in one mod-bus event.

## The package `dev.acemagex.heddle.api`

### Rules and their types

| Type | Signature | Promise |
|---|---|---|
| `RuleContext` | `final class`; `Level level()`, `Optional<BlockPos> position()`, `Optional<String> part()`, `Optional<Player> actor()`, `Optional<ItemStack> item()`, `Optional<FluidStack> fluid()`, `OptionalDouble score()`; `static Builder of(Level)`; `Builder toBuilder()` | Immutable once built; the builder copies the stacks it is given, so an answerer can never change the asker's stacks. `score` is refused outside 0 to 1. Every rule reads only from here |
| `RuleContext.Builder` | `position(BlockPos)`, `part(String)`, `actor(Player)`, `item(ItemStack)`, `fluid(FluidStack)`, `score(double)`, `build()` | Each setter optional; `level` is the only required field |
| `Condition` | `interface`; `Verdict test(RuleContext ctx)`; `JsonElement source()` | Answers yes or no; never throws for a missing context field (answers no, with a reason) |
| `Verdict` | `record Verdict(boolean passed, Optional<Component> reason)`; `static Verdict yes()`, `static Verdict no(Component reason)` | A no always carries a translatable reason: the constructor refuses a no without one |
| `Quantity` | `interface`; `double value(RuleContext ctx)`; `JsonElement source()` | A plain number, no unit (the brief's "no, for now"). The name is a **(choice)**: `Number` clashes with `java.lang.Number` |
| `Outcome` | `interface`; `void apply(RuleContext ctx, Outputs outputs)`; `JsonElement source()` | Does something. Runs only on the logical server: Heddle's runner skips it, with one log line, when `ctx.level().isClientSide()` |
| `Outputs` | `final class`; `List<ItemStack> items()`, `List<FluidStack> fluids()`; `static Outputs none()`, `static Outputs of(List<ItemStack>, List<FluidStack>)` | The stacks about to be given. The lists are **fixed in size**: a holder may change a stack or replace the one at an index (`set`), never add or remove one (those throw), so a poster that maps outputs to slots can always hand them back. `of` copies the lists it is given; `none()` holds none **(choice: see below)** |
| `ConditionType` | `@FunctionalInterface interface`; `DataResult<Condition> parse(JsonObject settings, RuleReader reader)` | Turns one rule's settings into a rule; `reader` reads nested rules. A missing or malformed setting is an error result naming it |
| `QuantityType` | the same, returning `DataResult<Quantity>` | |
| `OutcomeType` | the same, returning `DataResult<Outcome>` | |
| `RuleReader` | `interface`; `DataResult<Condition> condition(JsonElement)`, `DataResult<Quantity> quantity(JsonElement)`, `DataResult<Outcome> outcome(JsonElement)`; `HolderLookup.Provider registries()`; `Codec<Condition> conditionCodec()`, `Codec<Quantity> quantityCodec()`, `Codec<Outcome> outcomeCodec()` | The one way to read a rule from JSON, for a mod's own data files. The Codecs dispatch the same way, so a rule can sit inside a mod's own Codec; encoding gives back `source()`. Every rule it returns is bound late (below) |
| `RuleTypes` | `interface`; `Optional<ConditionType> condition(ResourceLocation)` (and `quantity`, `outcome`); `Set<ResourceLocation> conditionIds()` (and the other two); `int generation()` | Read-only view of what is registered now, from every source. `generation` goes up whenever a source changes (never in 2a after startup; in 2b when scripts reload) |

**Rules are bound late** (the plan's session's change 1). For each `{ "type": ... }` the reader returns Heddle's own wrapper, which holds the type ID, the settings and the registries it was read with. On each evaluation it compares the lookup's `generation` with the one it last resolved at (one int compare); when they differ it resolves again: it finds the type and calls its `parse`. So:

- a type that arrives after the data was read (a script type, in 2b) starts answering at the next evaluation, and one that is replaced answers with its new code; nobody holding parsed rules has to do anything, and the order of reloads stops mattering;
- at the **first** read, a known type with bad settings is an error result, as before, so the owning mod can refuse its file; an unknown type is not an error (below);
- at a **later** re-resolve, bad settings (a script type replaced by one that reads its settings differently) give one log line and the stand-in until the next generation.

So the `RuleTypesChangedEvent` of revision 1 is dropped: with rules that heal themselves it has no user left. A mod that caches something derived from rules (a recipe viewer's text) could want it; it can be added then, as a new event, without changing anything here.

**How a rule is written** (the contract's form, read by `RuleReader`):

- `{ "type": "<namespace>:<name>", ...settings }`. A type ID with no namespace means `heddle:` **(choice)**, so Heddle's own `all`, `any`, `not` read as the contract writes them.
- Where a quantity is expected, a bare number is `heddle:constant`. Where an outcome is expected, a bare array is `heddle:sequence` **(choice)**.
- Any condition may carry `"reason"` (a translation key, or a text component as JSON); when the condition says no, that reason replaces its own **(choice)**. Heddle reads it before handing the settings to the type.
- **An unknown type** (no source has it) reads successfully; while it stays unknown the bound rule answers as a stand-in: a condition that says no (reason `heddle.rule.unknown_type`, with the ID), a quantity of 0, an outcome that does nothing. One WARN line per type ID and kind, at the first read, and again only after `generation` changes. So data naming an absent mod still loads, and starts working if the type arrives later.
- **A known type with bad settings** is an error result naming the path inside the JSON (`all.conditions[2].min: expected a number`). Whether that refuses the whole file is the owning mod's call; Heddle's own commands report it.

**Heddle's own types** (all in `heddle:`):

| Kind | Type | Settings | Answer |
|---|---|---|---|
| condition | `all` | `conditions: [...]` | yes when every one is yes (none: yes); else the first no's reason |
| condition | `any` | `conditions: [...]` | yes when one is yes; else the first no's reason (none: no) |
| condition | `not` | `condition` | the opposite; its reason when no is `heddle.condition.not` with the inner rule's type |
| condition | `compare` | `left`, `right` (quantities), `op`: `<`, `<=`, `=`, `>=`, `>`, `!=` | the comparison; reason names both values. `=` and `!=` compare the two doubles exactly (so `0.1 + 0.2 = 0.3` is no): use `<=` and `>=` for a range **(choice: not in the contract's list; without it the vocabulary cannot turn a number into a condition)** |
| quantity | `constant` | `value` | the value |
| quantity | `sum` | `terms: [...]` | their sum (none: 0) |
| quantity | `product` | `factors: [...]` | their product (none: 1) |
| quantity | `clamp` | `value`, `min`, `max` (quantities; `min` or `max` may be left out) | the value held between the bounds |
| quantity | `curve` | `input` (a quantity), `points: [[x, y], ...]` sorted by x | straight lines between the points, flat beyond the ends **(choice: piecewise linear; a named easing can be added later as another key)** |
| quantity | `score` | optional `default` (0) | the context's score, or the default when it has none **(added in the build: without it no rule written in data can read the score, so "a curve of the score" could not be written)** |
| outcome | `sequence` | `outcomes: [...]` | each in order, with the same context and outputs |

### Registering

| Type | Signature | Promise |
|---|---|---|
| `RegisterHeddleEvent` | mod-bus `Event`, `IModBusEvent`; `void condition(ResourceLocation id, ConditionType type)`, `quantity(...)`, `outcome(...)`; `<T> void merger(DataComponentType<T> type, Merger<T> merger)`; `<T> SyncChannel<T> syncChannel(ResourceLocation id, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Function<MinecraftServer, T> serverValue)` | Posted once, on the main thread during common setup, to each mod in mod order with its container active **(choice)**. A type's ID must be in the namespace of the mod registering it; a second registration of an ID, merger or channel throws. After the event everything registered in Java is fixed |

A mod registers like this:

```java
modBus.addListener(RegisterHeddleEvent.class, e -> {
    e.condition(ResourceLocation.fromNamespaceAndPath("mymod", "roofed"), (settings, reader) ->
        DataResult.success(new Roofed(settings)));
});
```

**One lookup, several sources (internal, not in the `api`).** The lookup behind `RuleTypes` is a list of sources consulted in order: the Java source filled by `RegisterHeddleEvent` (fixed after startup), then any later source. A later source can be replaced whole (that is how 2b's scripts reload) and bumps `generation`; it can never take an ID the Java source holds (refused with a log line). 2a builds the list with one source in it. The source interface stays internal for now, since only Heddle's own script binding needs it; making it public later is additive **(choice)**.

### Data formats

| Type | Signature | Promise |
|---|---|---|
| `DataFormat` | `final class`; `static Builder builder(ResourceLocation id, int current)`; `DataResult<Integer> check(JsonObject json, ResourceLocation file)`; `int current()`, `int oldest()` | The one way to read and check a file's `"format"`. Gives back the file's number when it lies from `oldest` to `current` (the caller migrates by it); refuses a missing or non-whole number, a newer one ("made for a newer version of …") and an older one, naming the file and every change since it |
| `DataFormat.Builder` | `oldest(int version)`, `change(int version, String whatChanged)`, `build()` | `oldest` is the oldest format the owner still reads: by default the current one only. Which old formats a mod migrates is that mod's promise, not Heddle's (the plan's session's change 2). `build()` refuses a missing change line for any version from 2 to `current` (so a refused old file always names every change since it, whatever `oldest` is: changed in the build, at a reviewer's note), and an `oldest` outside 1 to `current` |

```java
static final DataFormat QUALE = DataFormat.builder(id("quale"), 1).build();
// in the reload listener, per file:
QUALE.check(json, fileId).ifError(err -> LOG.error(err.message()));
```

Heddle's own rules carry no format of their own: a rule always sits inside a file of its owning mod, whose format covers it. Heddle loads no data files in 2a.

### Merging two carriers' data

| Type | Signature | Promise |
|---|---|---|
| `Merger<T>` | `@FunctionalInterface interface`; `Merged<T> merge(@Nullable T a, long amountA, @Nullable T b, long amountB)` | Given two values (null where a side has none) and the amounts they sit on, gives one result |
| `Merged<T>` | `sealed interface`; `static <T> Merged<T> value(T)`, `static <T> Merged<T> absent()`, `static <T> Merged<T> refused(Component reason)` | `absent` lets a merger say "the result carries none" (Qualia, when every quale lands on its default) |
| `Mergers` | `interface`; `MergeResult merge(DataComponentMap prototype, DataComponentPatch a, long amountA, DataComponentPatch b, long amountB)`; `Optional<ItemStack> mergeItems(ItemStack a, ItemStack b)`; `Optional<FluidStack> mergeFluids(FluidStack a, FluidStack b)`; `boolean hasMerger(DataComponentType<?>)` | The contract's walk: equal kept; different given to its merger; different with no merger, or refused by its merger, fails the whole merge. `prototype` is what both sides share (the item's or fluid's default components), `a` and `b` each side's changes from it, and a joined result is a patch against the same prototype. The stack helpers also require the same item or fluid, and give the summed amount (no stack-size limit: the caller's) |
| `MergeResult` | `sealed interface`; `Joined(DataComponentPatch patch)` or `Refused(DataComponentType<?> type, Component reason)` | Says which component stopped a merge, for the debug command and logs |

One merger per component type **(choice: the contract's open question; Qualia needs one, and several would need an order nobody has asked for)**. The walk compares the two sides' whole component maps (prototype plus patch), so a component one side has and the other lacks is "different", and its merger gets null for the missing side.

### The made notice

| Type | Signature | Promise |
|---|---|---|
| `MadeEvent` | game-bus `Event` (not cancellable); `ResourceLocation process()`, `List<ItemStack> consumedItems()`, `List<FluidStack> consumedFluids()` (both unmodifiable copies), `Outputs outputs()`, `RuleContext context()`; constructor `MadeEvent(ResourceLocation, List<ItemStack>, List<FluidStack>, Outputs, RuleContext)` | Posted by the mod that turns inputs into outputs, on the server, before it hands the outputs over; whatever `outputs()` holds after the post is what it hands over, in the same order and number |
| `MadeEvent.post(...)` | `static Outputs post(ResourceLocation process, List<ItemStack> consumedItems, List<FluidStack> consumedFluids, Outputs outputs, RuleContext context)` | Convenience: posts on `NeoForge.EVENT_BUS` and returns the outputs |

**What a listener may do** (the plan's session's change 5): change a stack in `outputs()`, or replace the stack at an index, never add or remove one; `Outputs` enforces it, since its lists are fixed in size. So a poster that maps outputs to slots (a Multiblocked2 machine's output slots, a crafting result) can always hand them back. None of phase 1's posters (Qualia's carry rules on a crafting result and a Multiblocked2 run, a stint's harvest later) needs a listener to add a stack. One that may later (a knack that adds a bonus drop to a harvest) is better written as an outcome in that process's own data; if a real poster needs extras, a separate `extras()` list can be added without changing this. For an outcome run outside a notice, the caller's `Outputs` decides (`Outputs.none()` when there is nothing to hand over).

A NeoForge event rather than Heddle's own listener list: any mod listens the usual way, with priorities. A KubeJS script can listen to it with no binding from Heddle, through KubeJS's `NativeEvents.onEvent(Java.loadClass('dev.acemagex.heddle.api.MadeEvent'), e => ...)`: read in the KubeJS source clone (`reference/source/kubejs`, whose match to the installed 2101.7.2-build.381 is marked uncertain in `reference/sources.json`): `NativeEventWrapper.onEvent` adds the listener to `NeoForge.EVENT_BUS` for any class extending `Event`, and `ClassFilter` allows a class no rule denies (nothing names `dev.acemagex`). Not run. Both the notice and outcomes are kept, as the brief says. `Outputs` is shared between them, so an outcome that writes onto stacks ("set this quale from this score") writes onto exactly what a made notice would hand over **(choice: `Outputs` on `Outcome.apply`; the contract's outcomes act on the world, but Qualia's "set this quale" outcome needs stacks to act on, and the context is immutable)**.

### Sync

| Type | Signature | Promise |
|---|---|---|
| `SyncChannel<T>` | `interface`; `ResourceLocation id()`; `Optional<T> clientValue()`; `void onClientUpdate(Consumer<T> listener)`; `void push(MinecraftServer server)` | The one way a suite mod sends data loaded on the server to clients. Heddle sends every channel's whole value to a player on join and to every player after `/reload` (both through NeoForge's `OnDatapackSyncEvent`, after the reload listeners have run); `push` sends it again to everyone outside a reload. On the client, `clientValue()` holds the last value received (empty before the first and after leaving a server); listeners run on the client's main thread |

Channels are registered in `RegisterHeddleEvent`, so each mod needs no network registration of its own: Heddle registers one payload type, `heddle:sync`, versioned, and sends one payload per channel: the channel's ID, then its value encoded by that channel's own `StreamCodec`, **prefixed by its length in bytes**. A client that does not know the ID (the two sides have different mod sets) skips the bytes with one log line per ID, never a decode failure; a value whose codec reads fewer or more bytes than were sent is dropped with one log line, and the channel keeps its old value (the plan's session's change 4).

A value is sent whole, so it should stay small: **under 64 KiB** as the guidance, and Heddle refuses to send one whose encoding passes **1,000,000 bytes** (one error line naming the channel; the client keeps its old value). The game's own limit for the body of a clientbound custom payload is 1,048,576 bytes (`ClientboundCustomPayloadPacket.MAX_PAYLOAD_SIZE`, read with `javap` in Minecraft 1.21.1 on 2026-12-01); NeoForge 21.1.265 also has a packet splitter (`GenericPacketSplitter`), which Heddle does not rely on. Qualia's quale definitions are a few hundred bytes each. In single-player the integrated server sends the same payload through memory, so the path is the same. A channel's value is made by its owner's function from the running server at send time (the plan's session's change 3), so the owner keeps no static copy that could outlive an integrated server, and never pushes stale data on join.

Heddle uses one channel itself, `heddle:manifest`: the list of channel IDs the server has and a counter raised at every send round. Its only use is the check that sync reaches a client: the client logs `Heddle sync: received <n> channels, round <r>` on join and after each `/reload`. **(choice: a user of Heddle's own, so the author's one launch has something to see before Qualia exists; it is a few bytes.)**

### The holder

| Type | Signature | Promise |
|---|---|---|
| `HeddleApi` | `final class`; `static RuleReader rules()`, `static RuleReader rules(HolderLookup.Provider registries)`, `static RuleTypes types()`, `static Mergers mergers()`; `static void install(Services)` | The entry point. Heddle's internals call `install` once, from the mod's constructor; a second call throws. `Services` is a nested `interface` bundling them, so the `api` names no internal class |

`RuleReader` also needs a `HolderLookup.Provider` to read settings that name items or blocks: `rules()` gives a reader bound to the running server's registries; when no server is running it throws `IllegalStateException` saying so and pointing at `rules(HolderLookup.Provider)`, never returns null. `rules(registries)` gives one bound to the provider a reload listener was handed (`AddReloadListenerEvent.getRegistryAccess()`), which is the one to use inside a reload, since the server may not have finished starting.

### Small members added in the build

Each adds to the surface without changing anything above, and is now a promise like the rest:

| Member | What it is |
|---|---|
| `Verdict.of(boolean passed, Component reasonIfNot)` | yes, or no with that reason |
| `Outputs.ofItems(List<ItemStack>)` | outputs holding item stacks and no fluids |
| `RuleContext.Builder.noScore()` | clears a score, for a builder made from `toBuilder()` |
| `DataFormat.KEY` (`"format"`), `DataFormat.id()`, `DataFormat.changes()` | the key every file carries; the format's ID; its change lines |
| `RegisterHeddleEvent.Registrar` (nested interface, with a public constructor taking it) | what the event hands registrations to; implemented by Heddle, so the `api` names no internal class |

## The commands (internal, documented)

All under `/heddle`, operator permission (level 2, as vanilla's `/data`). The context is built from the command source: `level` and `position` from where the command runs (so `execute positioned …` and `execute in …` work), `actor` from the source's player if any, `item` from the actor's main hand unless `with <item>` gives one (needed headless, where no player exists). Each prints its answer and writes the same line to the log as `[heddle] <command> -> <answer>`, so a test reads either.

| Command | Answer |
|---|---|
| `/heddle eval condition [with <item>] [score <0-1>] <json>` | `yes`, or `no: <reason>`, or `error: <path: message>` |
| `/heddle eval quantity [with <item>] [score <0-1>] <json>` | the number |
| `/heddle eval outcome [with <item>] [score <0-1>] <json>` | `ran`, with the output stacks after it ran (starting from the `with` stack, if any) |
| `/heddle types [condition\|quantity\|outcome]` | every registered ID, with the source it came from, and the generation |
| `/heddle merge <item a> <item b>` | the merged stack's components, or `refused: <component>: <reason>` |
| `/heddle made <process> with <item>` | posts a test made notice with the item as its one output, and gives the outputs after the listeners **(added in the build: the test world needs a poster to check that the notice reaches a listener, and Heddle has none of its own)** |
| `/heddle sync` | the channels and the last round sent |

`<item>` is vanilla's item argument, components included (`minecraft:iron_ingot[custom_data={a:1}]`); `<json>` is the rest of the line.

## How 2b's script-registered types use it

The script binding lives in Heddle (KubeJS an optional dependency, added in 2b), and adds a second source to the lookup. A pack script:

```js
// server script, reloaded with /reload and /kubejs reload server_scripts
HeddleEvents.registerTypes(event => {
  event.condition('mypack:roofed', (ctx, settings) => {
    // ctx is the RuleContext; settings the rule's own JSON
    return ctx.position().map(pos => !ctx.level().canSeeSky(pos.above())).orElse(false)
  })
})
```

Heddle's binding gathers these into a new source and replaces the old one whole: `generation` goes up, and every bound rule naming a script type resolves again at its next evaluation, picking up the new function; the stand-ins' warnings may fire once more. The script's function becomes a `ConditionType` whose `parse` keeps the settings and whose `Condition.test` calls the function, turning a `false` into `Verdict.no` with a reason from the settings' `reason` or a generic one. Nothing in the `api` changes, and a rule written in data cannot tell a script type from a Java one. Since rules bind late, the order in which a datapack reload and KubeJS's script reload run does not matter: data read before the scripts holds stand-ins that heal at the next evaluation after the scripts register.

## How segment 3's Qualia uses it

```java
@Mod("qualia")
public final class Qualia {
    static SyncChannel<QualeDefinitions> DEFINITIONS;

    public Qualia(IEventBus modBus) {
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            e.quantity(id("quale"), QualeQuantity::parse);        // { "type": "qualia:quale", "quale": "pack:purity" }
            e.condition(id("quale_at_least"), QualeAtLeast::parse); // { ..., "quale": "pack:cut", "value": "fair" }
            e.outcome(id("set_from_score"), SetFromScore::parse);   // writes onto Outputs
            e.merger(QualiaComponents.QUALIA.get(), new QualiaMerger()); // each quale's combine rule
            DEFINITIONS = e.syncChannel(id("definitions"), QualeDefinitions.STREAM_CODEC, server -> QualeDefinitions.of(server));
        });
        NeoForge.EVENT_BUS.addListener(MadeEvent.class, CarryRules::apply); // finds rules by process ID, writes outputs
    }
}
```

- Reading a quale: `QualeQuantity.value(ctx)` reads `ctx.item()` or `ctx.fluid()`, and the default when the stack stores none.
- Loading quale files: its reload listener calls `QUALE_FORMAT.check(json, file)`, then reads the definition, and a carry rule's `through` curve with `HeddleApi.rules(registries).quantity(...)`.
- Effluvia and Hand and Hearth blend two fluids with `HeddleApi.mergers().mergeFluids(a, b)` and never name Qualia; with Qualia absent no merger exists, so only equal fluids join.
- The tooltip (client) reads `DEFINITIONS.clientValue()`.

## What is left out on purpose

- **Rules on the client.** Not built and not closed off: the context takes any `Level`, and a type can later declare whether it answers on the client by a default method (`default boolean clientSafe() { return false; }`), which is additive.
- **The context's `target`** (a stint's target) and values that change over time: both arrive later as new optional fields with new builder methods, which is additive for every registered type. 2a leaves `target` out because its shape belongs to Stint (phase 2b) **(choice)**.
- **A unit on quantities:** none, as the brief says.
- **The medium interface and script types:** segment 2b.
- **Heddle's own data files, named rules shared between files:** not asked for; nothing loads in 2a.

## Choices

All twelve agreed by the plan's session on 2026-12-01; the first then by the author too ("Quantity", 2026-12-01: quantity and quantities everywhere, never "numbers" for the registry). One more decision, which revision 1 did not list: which old data formats a mod still reads is now the mod's own (`DataFormat.Builder.oldest`), at the plan's session's request.

1. `Quantity` as the name of the second registry's rule (`Number` clashes with `java.lang.Number`); the author's word too.
2. A type ID with no namespace means `heddle:`.
3. A bare array where an outcome is expected means `heddle:sequence`.
4. An optional `"reason"` on any condition, replacing its own.
5. `heddle:compare`, a fourth joining condition, so a number can become a condition.
6. `curve` is piecewise linear, flat beyond its ends.
7. `Outputs` passed to `Outcome.apply`, shared with the made notice, with lists fixed in size.
8. One merger per component type.
9. The item and fluid stack as two context fields (`item`, `fluid`), not one; `target` left for 2b.
10. The source-of-types interface internal for now.
11. Heddle's own sync channel, `heddle:manifest`, as the author's check that sync reaches a client.
12. All registration in one mod-bus event, posted during common setup, with each type's namespace checked against the registering mod.
