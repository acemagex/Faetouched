# Heddle 0.6.0: the signatures sketch (the phase 1 review round, slice 2)

On paper only: nothing here is built. It is what slice 3 builds Heddle 0.6.0 from, and it stands alone. Qualia's half is [Qualia's 0.9 sketch](../../qualia/docs/api-sketch-0.9.md). Written for backlog item B-114 from the round's ledger (`reference/research/2026-12-04-phase1-review-ledger.md`, rows H1, H2, H5, H8, H9 and the question of `Services` and `install`), revised to the list of changes in `reference/research/2026-12-04-phase1-review-sketch-rulings.md` (items 1 to 26 here, 27 to 49 in Qualia's).

**The author's answers it builds on** (recorded in the two contracts' "Open questions", 2026-12-04):

- **A1, a repeated blend:** "The holder keeps the remainder." A vessel, a tank or a gas cell keeps the exact running figure; a stack taken out carries the rounded one. A merge has no random source.
- **A2, rules on a client:** "option 1 plus the service, but I want the default value to be server-only typing." Every type says whether it can answer on a client, the default is no, and a service carries the server's answer to a client.
- **A3, gas:** "Keep it with the mark." `gas` is a fluid stack the asker marks as gas; the mark is built with Effluvia's port (phase 3a).

Still the author's, and nothing here decides them: A4 (refusing unknown keys) to A9, among them who may register a merger for another mod's component type (A9). Slice 3 hands every type a plain copy of its settings, so a later "which keys did you read" stays possible (A4).

**The rule on interfaces.** An interface a mod implements (`Condition`, `Quantity`, `Outcome`, the three `*Type`, `Merger`, `MediumEngine`) gains only `default` methods. One only Heddle implements (`RuleReader`, `RuleTypes`, `Mergers`, `Medium`, `SyncChannel`, `HeddleApi.Services`, `RegisterHeddleEvent.Registrar`) may gain abstract ones. Heddle 0.5.1's `api/package-info.java` says so. Each section ends with **Breaks** and **Test**.

**Network and saved forms.** Heddle's payload version stays "1": nothing here crosses the wire (H1's context and remainders never leave the server; H2 and H8 change how a rule is read; H5 is a local callback; H9 is not built). Heddle saves nothing new; the one new saved form is Qualia's remainder tag, which a holder saves (Qualia's sketch, section 1).

## 1. H1: one merger call for many portions, each with its remainder

**Why.** `Merger.merge(a, amountA, b, amountB)` takes two sides and nothing else, so a merger cannot round once over three inputs (blending levels 1, 2 and 3 pairwise gives 1 or 2 by order), cannot keep a holder's remainder (A1), cannot be told which side's data to read (Qualia guesses from the thread), and cannot be told a fluid stack is gas (A3). Every portion may come from a holder: two gas cells evening out are both holders, so each portion carries its own remainder.

### New types (all in `dev.acemagex.heddle.api`)

```java
/** One portion handed to a merger: a component value (null: the portion carries none), the amount it sits on, and the
 *  remainder its holder kept from its last merge (null: none). The tag is copied in and out. Since 0.6.0. */
public record MergePortion<T>(@Nullable T value, long amount, @Nullable Tag remainder) {
    public MergePortion { if (amount < 0) throw new IllegalArgumentException("amount below 0"); remainder = remainder == null ? null : remainder.copy(); }
    public MergePortion(@Nullable T value, long amount) { this(value, amount, null); }
    @Override public @Nullable Tag remainder() { return remainder == null ? null : remainder.copy(); }
}

/** What the portions are, as the asker says (A3: gas is a fluid stack the asker marks). Since 0.6.0. */
public enum MergeKind { ITEM, FLUID, GAS, OTHER }

/** Where a merge runs. Made by the asker with of(...); immutable. Since 0.6.0. */
public final class MergeContext {
    public static MergeContext of(LogicalSide side, @Nullable HolderLookup.Provider registries, MergeKind kind);
    public static MergeContext of(Level level, MergeKind kind);          // the level's side and registries
    public LogicalSide side();                                            // whose loaded data the merger reads; never guessed
    public Optional<HolderLookup.Provider> registries();                  // absent where the asker has none
    public MergeKind kind();
}

/** One holder's (or a plain stack's) portion of a whole prototype, for Mergers' many-portion form: its patch, its
 *  amount, and its remainders by component type. Tags copied in and out. Since 0.6.0. */
public record HeldPortion(DataComponentPatch patch, long amount, Map<DataComponentType<?>, Tag> remainders) {
    public HeldPortion(DataComponentPatch patch, long amount) { this(patch, amount, Map.of()); }
}
```

**The form of an absent registries (builder's choice): `Optional<HolderLookup.Provider>`.** A context made on a thread with no registries to hand (a merge on a client before the world is loaded, a plain test) is then honest about it, and a merger that needs registries says so by asking; a nullable getter would push a null check into every merger without saying so in the type.

### `Merged` and `MergeResult` gain a remainder

```java
public sealed interface Merged<T> {
    static <T> Merged<T> value(T value);                                  // as in 0.5: no remainder
    static <T> Merged<T> value(T value, @Nullable Tag remainder);         // since 0.6.0
    static <T> Merged<T> absent();                                        // as in 0.5
    static <T> Merged<T> absent(@Nullable Tag remainder);                 // since 0.6.0: every value at its default, not exactly
    static <T> Merged<T> refused(Component reason);
    record Value<T>(T value, @Nullable Tag remainder) implements Merged<T> { public Value(T value) { this(value, null); } }
    final class Absent<T> implements Merged<T> { public Optional<Tag> remainder(); }   // no longer one shared instance
    record Refused<T>(Component reason) implements Merged<T> { }
}

public sealed interface MergeResult {
    record Joined(DataComponentPatch patch, Map<DataComponentType<?>, Tag> remainders) implements MergeResult {
        public Joined(DataComponentPatch patch) { this(patch, Map.of()); }  // what the 0.5 forms give
    }
    record Refused(DataComponentType<?> type, Component reason) implements MergeResult { }
}
```

Every `Tag` is copied on the way in and on the way out (`MergePortion`, `HeldPortion`, `Merged`, `MergeResult.Joined`), so a holder that changes its own tag afterwards never changes a result.

### `Merger`: one new default method, and the holder's duties

```java
@FunctionalInterface
public interface Merger<T> {
    /** The 0.5 call, unchanged: two portions, no context, no remainder. */
    Merged<T> merge(@Nullable T a, long amountA, @Nullable T b, long amountB);

    /**
     * Since 0.6.0: every portion at once, with where it runs. Heddle calls this one. The default folds the portions
     * pairwise in order through the two-portion call, ignores the context and every remainder, and returns no
     * remainder: exactly 0.5's answer, so a 0.5 merger keeps working. Fewer than two portions, or a null element, is
     * refused with an IllegalArgumentException; an absent result mid-fold carries on as a null value; the amounts add
     * with an overflow check (Math.addExact). A merger that can do better (round once, keep a remainder, read the
     * context's side) overrides it.
     */
    default Merged<T> merge(MergeContext ctx, List<MergePortion<T>> portions) { ...fold... }
}
```

`Merger`'s Javadoc states **a holder's duties** (A1's holder keeps the remainder; Heddle only carries it):

- keep the remainder tags a merge returns beside its contents, and save them with its own data;
- drop them when it empties, and whenever anything but a merge sets its contents (a rule, a command, a script);
- when it divides its contents between two holders, give each a copy of the remainder (a remainder is valid for any part of the contents: taking some out does not change the mean of what is left);
- when it takes in more of what it already holds, call the merger even when the incoming value equals its own: a "same contents, so just grow the amount" shortcut keeps a remainder that is no longer true.

A stack taken out carries the patch (the rounded figure, which is what is shown) and no remainder. What a remainder means is the merger's (Qualia's: its sketch, section 1).

### `Mergers` (Heddle-implemented): the many-portion form

```java
public interface Mergers {
    /** The 0.5 forms, not deprecated: the side is the calling thread's (as in 0.5), no remainder in or out. */
    MergeResult merge(DataComponentMap prototype, DataComponentPatch a, long amountA, DataComponentPatch b, long amountB);  // kind OTHER
    Optional<ItemStack> mergeItems(ItemStack a, ItemStack b);            // kind ITEM
    Optional<FluidStack> mergeFluids(FluidStack a, FluidStack b);        // kind FLUID
    boolean hasMerger(DataComponentType<?> type);

    /** Since 0.6.0: any number of portions of one prototype, each with its remainders; one merger call per component. */
    MergeResult merge(DataComponentMap prototype, MergeContext ctx, List<HeldPortion> portions);
}
```

The 0.5 forms stay without deprecation: a caller with no holder (a mod merging into a tank that is not the suite's, as a Create compatibility mod would) needs exactly that. On a client the thread rule gives the client's side, as today; their registries are the calling level's where Heddle has one, else absent.

**Heddle's walk over components (`MergersImpl`)** for the many-portion form: the component types considered are the union of every portion's patched keys and every portion's remainder keys. For each type, the merger is skipped only when every portion's value is equal **and** no portion carries a remainder for that type (an equal-values shortcut would otherwise keep a remainder that the merge should have diluted). Otherwise its merger gets each portion's own value and remainder, in order. A refusal fails the whole merge, as in 0.5.

**What slice 3 builds:** the types, the default method, `Mergers`' new form and the walk, and every merge Heddle runs going through `merge(ctx, portions)`. **Not built:** any holder. The first holder (phase 2b, Hand and Hearth's vessel) is where a remainder is first kept.

**Breaks:** `Merged.Value` and `MergeResult.Joined` gain a record component. Their one-argument constructors stay, so `new Value<>(x)` and `new Joined(p)` compile; a record pattern (`case Merged.Value<T>(var v)`) stops compiling, and `== Merged.absent()` stops holding once an absent result may carry a remainder (compare with `instanceof Merged.Absent`). Nothing is published, so the break is accepted; Heddle and Qualia use neither form today (grep before the change: `MergersImpl.java:93` uses `instanceof Merged.Value<T> v`, which still compiles). A mod's merger keeping only the 0.5 method answers as in 0.5.

**Test (`MergeTest`):** the default `merge(ctx, portions)` over three portions equals the pairwise fold (a counting merger), refuses one portion and a null element, and adds amounts with an overflow check; two portions each with a remainder reach the merger with both; a portion with a remainder and a value equal to the others still reaches the merger; a tag changed by the caller after the call does not change the result; the context's side reaches the merger from a plain test thread with `LogicalSide.SERVER`.

## 2. H2: setting names Heddle owns

**Why.** A type is handed every key Heddle does not take off, and Qualia's `quale_is` reads any unknown key as its test, so each key Heddle added to every rule later would turn such rules into read errors. Today Heddle takes off `subject` only (`Reader.java:153`); `reason` is read by Heddle (`:73`) and then handed on as an ordinary setting.

```java
public interface RuleReader {
    /**
     * Since 0.6.0: the setting names Heddle owns on every rule, now and in every later version: type, reason, subject,
     * and every name starting with "heddle_". Heddle takes them off (on a copy) before any type's parse sees its
     * settings, except type, which a type still reads. No type reads one as its own; no shape test, write mode or
     * recipe requirement may be named one.
     */
    Set<String> RESERVED = Set.of("type", "reason", "subject");
    String RESERVED_PREFIX = "heddle_";
    /** Whether a key is Heddle's; false for null. */
    static boolean reserved(@Nullable String key) { return key != null && (RESERVED.contains(key) || key.startsWith(RESERVED_PREFIX)); }
    ...
}
```

Heddle reads `reason` before it strips the settings; the stripping works on a copy, so `source()` keeps the caller's JSON untouched (as for `subject` since 0.4.0). The script binding's own key list (`ScriptTypes.HEDDLE_KEYS`, used by `PlainJson.settings`) is replaced by `RuleReader::reserved`. `ConditionType`'s Javadoc ("its `type` and Heddle's own `reason` included") changes to say what a type is now handed. No type in either mod reads `reason` from its settings (checked by grep over both `src/main/java` trees: only `Shape.RESERVED`, `Demand.NOT_TESTS` and `QualeIs.OWN` name it, each to skip it). Every key Heddle adds later is spelt `heddle_<name>`.

**Breaks:** a Java quantity or outcome type that read `reason` no longer finds it (none does). A pack rule whose type read a key starting with `heddle_` as its own loses it (none in the pack: grep `minecraft/kubejs` and the test data before the change).

**Test (`SubjectsChanceIfTest` or a new `ReservedKeysTest`):** a spy type of each kind is handed settings with `type` and without `reason`, `subject` and a `heddle_note` key; `source()` is unchanged after a read; `RuleReader.reserved(null)` is false. Qualia's half (its `RuleReadTest`, `RecipeDemandTest`) is in its sketch, section 4.

## 3. H5: a channel tells its subscribers when the client's value is cleared

**Why.** `SyncChannel.onClientUpdate` tells a subscriber of each new value, but `SyncService.clearClient()` on logout clears the value in silence, so a subscriber's own view outlives the world. Qualia 0.8.2 drops its views from its own logout listener; the channel should say it instead.

```java
public interface SyncChannel<T> {        // implemented by Heddle only
    ResourceLocation id();
    Optional<T> clientValue();
    void onClientUpdate(Consumer<T> listener);
    /**
     * Since 0.6.0: told on the client when the value is cleared (leaving a world), after every channel is empty.
     * "Cleared" is also the state before the first value arrives, so a subscriber builds nothing until onClientUpdate.
     * The listener may not be null.
     */
    void onClientCleared(Runnable listener);
    void push(MinecraftServer server);
}
```

`SyncService.clearClient()` runs in two passes: first it empties every channel, then it tells every channel's cleared listeners, each call in its own try (a throwing listener is logged once and the rest still run), so one channel's listener sees every channel already empty.

**Breaks:** none (only Heddle implements `SyncChannel`).

**Test (`SyncTest`):** a cleared listener is told once by `clearClient()`, after `clientValue()` is empty; with two channels, A's cleared listener sees B's `clientValue()` already empty; a throwing listener does not stop the next; a null listener is refused.

## 4. H8: every type says whether a rule can answer on a client; the default is no

**Why.** Qualia's item tooltip evaluates Heddle quantities on the client, and a type that exists or answers only on the server gives a stand-in in silence. A2: each type declares it, server-only by default. The answer belongs to a rule, not to a type: `light` answers rightly on a client for one setting and not for another.

### The type's declaration, given the settings

```java
public interface ConditionType {         // the same default on QuantityType and OutcomeType
    DataResult<Condition> parse(JsonObject settings, RuleReader reader);

    /**
     * Since 0.6.0: whether a rule of this type, with these settings, can answer on a client: it reads only what a
     * client holds (the context's level, position, entity, stacks, synced data), draws no random number and needs no
     * server state. Called by Heddle after a successful parse, with the same settings. Default false: a type is
     * server-only unless its author says otherwise. The declaration is the author's promise for everything the rule
     * evaluates: a type that evaluates a rule it did not read through the reader it was handed (JSON kept and read
     * later, a rule built in code, a rule looked up by ID) folds that rule's answer into its own, or declares false.
     */
    default boolean answersOnClient(JsonObject settings) { return false; }
}
```

An outcome type's answer is ignored: outcomes never run on a client (since 0.2.0). The method is on `OutcomeType` for symmetry.

### The rule's answer, with and without a level

```java
public interface Condition {             // the same two defaults on Quantity and Outcome
    Verdict test(RuleContext ctx);
    /** Since 0.6.0: whether this rule can answer on a client. Default false. */
    default boolean answersOnClient() { return false; }
    /** Since 0.6.0: whether it can answer on this level: always on a server level, on a client one only if answersOnClient(). */
    default boolean answersOn(Level level) { return !level.isClientSide() || answersOnClient(); }
}
```

A server command can report `answersOnClient()` without a client level (Qualia's `/qualia effect check`). A rule a mod builds itself, outside any type (a lambda implementing `Condition`), keeps the default: server-only.

### How Heddle works it out

A rule read through Heddle answers `answersOnClient()` true when its type said yes for its settings **and** every rule its `parse` read through the handed reader says yes. Heddle's reader records the rules each parse reads through it. It is worked out again at every re-parse (each script load) and never kept across a reload. The wrappers:

- the bound rules (`Bound`'s condition, quantity and outcome): their type's declaration and their nested rules', as above;
- `BoundRules.Constant` (a bare number): yes;
- the three focused wrappers (a rule with `subject`): their inner rule's answer;
- the script binding's late rules (`Heddle.test`/`value`/`apply` from a script, read before the server starts): no;
- every outcome: no.

A rule evaluated anyway on a client where it cannot answer gives the stand-in (no with the reason `heddle.rule.server_only`, 0, nothing) and logs once per rule. The key `heddle.rule.server_only` ("This needs the server") goes into Heddle's `en_us.json` (the build's check requires every key the code names).

`rules.md`'s "Registering a type" and the three `*Type` Javadocs state the rule for a type's author given in the Javadoc above.

### Which built-ins declare yes

- **Yes:** `all`, `any`, `not`, `compare`, `if` as a quantity (Heddle registers `if` as a quantity and as an outcome, `Builtins.java:52, 59`; there is no condition `if`), `constant` and a bare number, `sum`, `product`, `clamp`, `curve`, `score` (a field of the context), `min`, `max`, `difference`, `quotient`, `round`, `fluid_is` (the context's fluid), `health` (synced entity data and a synced attribute; to see on a client), `time_of_day` and `moon_phase` (with the page saying a client's clock can differ from the server's by up to a second between time packets, and that a mod which smooths the client's clock, BetterDays in this pack, moves it within that span, so a rule at an exact threshold can flip a moment early or late on a client), `light` with `"kind": "sky"` or `"block"` (stored light, sent with chunks).
- **No:** `light` with `"kind": "combined"` or no `kind` (a client level updates its sky darkening once, when it is made, `ClientLevel.java:201`, while a server level does it every tick, `ServerLevel.java:267, 358`, so a client's combined light at night or in rain is stale; computing the darkening on the client is not done in 0.6, since it needs a client to prove); `chance`, `random`, `pick` (a random draw); `predicate`, `loot_number` (vanilla's loot machinery is the server's); the outcome `if` and every other outcome; every script type.
- **Qualia's:** its sketch, section 5.

**Script types stay server-only.** There is no option to declare a script type answering on a client: a client joined to a dedicated server runs no server scripts, so such a type could answer only in single-player, which is the split between single-player and a server this row exists to end; and Rhino's adapter keeps the registering thread's context.

### What Qualia's tooltip does

A formula that names a server-only type shows no bonus line in the tooltip until a watch service exists (section 5). Qualia's sketch, section 5.

**Breaks:** none at compile time. In behaviour, a client that used to compute a stand-in now computes nothing for a rule that cannot answer there.

**Test (`RulesTest`):** a spy type with the default answers `answersOnClient()` false; one declaring yes answers true; a `sum` of the two answers false; a rule focused on a subject follows its inner rule; a bare number answers yes; one test per built-in that declares yes, for the settings that matter: `light` with `"kind": "combined"` and with no `kind` answers no, with `"kind": "sky"` yes; a rule evaluated on a client level where it cannot answer gives 0 and logs once (the client level `PromisesTest.clientLevel()` makes).

## 5. H9: the watch service, a first draft to be redone with Knack

**Not built in 0.6, and not settled.** This is a first draft of a service by which the server evaluates a rule a client needs and sends its answer when it changes. It is to be redone in phase 2a with Knack's screen in hand, its first real caller. What a real one must have, which this draft lacks:

- a request that starts from the client: a tooltip hovers a stack the server knows nothing about, so a watch the server starts cannot serve it, and a `ResourceLocation` is a poor key for a hovered stack;
- a first answer at once when a watch starts, not up to a second later;
- a way for the owner to say "this changed, look again";
- a handle that ends a client's listener;
- what happens on respawn and on changing dimension;
- answer types named so they do not shadow `dev.acemagex.heddle.api.Verdict` and `java.lang.Number`.

The draft, kept for reference:

```java
public interface RuleWatches {           // Heddle-implemented; reached through a new HeddleApi.watches()
    Watch watch(ServerPlayer player, ResourceLocation key, Condition rule, Supplier<RuleContext> context);   // server
    Watch watch(ServerPlayer player, ResourceLocation key, Quantity rule, Supplier<RuleContext> context);
    Optional<WatchAnswer> answer(ResourceLocation key);                                                     // client
    void onAnswer(ResourceLocation key, Consumer<Optional<WatchAnswer>> listener);
    interface Watch { void cancel(); boolean active(); }
}
public sealed interface WatchAnswer {
    record NumberAnswer(double value) implements WatchAnswer { }
    record VerdictAnswer(boolean passed, Optional<Component> reason) implements WatchAnswer { }
}
```

The draft's running rules: each watch evaluated on the server thread every 20 ticks, its context made fresh by the owner's supplier; an answer sent only when it changed, at most once per 10 ticks per watch and 64 sends per player per tick; the payloads `heddle:watch` and `heddle:watch_end` under Heddle's payload version "2"; on logout the player's watches dropped and the client's answers cleared; on `/reload` watches kept (their rules bind late); with nothing watched, one map read per server tick. When it is built, Heddle's payload version moves and a 0.6 client cannot join.

## 6. `Services` and `install`

**The constraint.** The build's rule 1 forbids the `api` from naming an internal class, and Java forbids an internal class from implementing an interface it cannot see, so `HeddleApi.Services` stays public in `api`. Only its use can be closed. A `ServiceLoader` provider would be a second object made by the loader, which has none of the `@Mod` instance's state (`Services` reads Heddle's `lookup`, `mergers` and `medium`), so it would need a static holder the mod fills: `install` again under another name.

**`install` stays and checks its caller:**

```java
@ApiStatus.Internal
public static synchronized void install(final Services impl) {
    final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
    if (caller.getModule() != HeddleApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.heddle")) {
        throw new IllegalStateException("HeddleApi.install is Heddle's own");
    }
    if (services != null) throw new IllegalStateException("Heddle's services are already installed");
    services = Objects.requireNonNull(impl, "services");
}
```

Under NeoForge each mod jar is its own module, so the module test is exact in the game; the package test covers a plain test run, where everything is in the unnamed module. The one caller is `Heddle`'s constructor (`dev.acemagex.heddle.Heddle`, `Heddle.java:75`). No plain test installs today; a test that needs to lives in a test class in `dev.acemagex.heddle`. `@ApiStatus.Internal` also goes on `Services` (JetBrains' annotations are on the compile class path). Qualia does the same (its sketch, section 7).

**Breaks:** a caller of `HeddleApi.install` outside `dev.acemagex.heddle`: none. **Test:** a call to `install` from a test class in another package is refused with the message; `tools/suite.js check` still passes.

## 7. What slice 3 builds, in order

1. H2 and H5: small, and every later mod reads them.
2. H8: the declaration, `answersOnClient()`/`answersOn`, the wrappers, the built-in declarations, the stand-in key.
3. H1: the merge types, the default method, `Mergers`' new form and walk.
4. Section 6: the caller check on `install`.
5. Not in slice 3: H9 (phase 2a, with Knack).

Each test first; Heddle 0.6.0 when done (its README's change list says what breaks: the record components of section 1, and `reason` no longer handed to types).
