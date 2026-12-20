# Qualia 0.2.0: the public surface, on paper

Backlog B-097 (phase 1, segment 3). The sketch the brief asks for before any implementation: every public type of `dev.acemagex.qualia.api` with its signature and one line on what it promises, the definition file, the stored form, what Qualia registers into Heddle, the script-facing surface, the commands, the answers to the contract's open questions, and every choice made where the contract left it open. Nothing here is built yet. Once agreed, the pack maker's, the mod author's and the script writer's pages in this folder are written from it, and this page becomes the record of segment 3's choices.

Sources: the brief (`.claude/handoffs/2026-12-02-phase1-qualia-core-brief.md`); [Qualia's contract](../../../knowledge/apis/suite-qualia.md) (its marks: **[author]** settled, **[proposal]** this project's own); the gameplan's "Qualia", "Five shapes fixed in phase 1" (shape 2 is this segment's: every read goes through the context, the stored form carries a format number) and the author's answers; Heddle 0.3.0's `api` as built (`suite/heddle/src/main/java/dev/acemagex/heddle/api/`, read 2026-12-02) and its docs; the two Heddle reports' notes "For segment 3"; the spike's results (tiers A, B, C1); the Jade research note (a fluid's components reach the client in what Jade syncs, through `JadeFluidObject.CODEC`'s `components` patch, so the component needs a registry-aware codec and stream codec, which it has anyway). KubeJS was read in the source clone `reference/source/kubejs` (`KubeJSPlugin.registerBindings`, `BindingRegistry.add`, `ServerEvents.GENERATE_DATA`, `FluidWrapper` using NeoForge's `FluidStack`); each claim is rechecked against the installed jar with `tools/jar.js` before it is built on.

**Status.** Agreed by the plan's session (f6861012) on 2026-12-02 with seven changes, all folded in below (revision 2): (1) quale files refused only in `minecraft` and `qualia`; (2) the Stint example's result corrected to `clean`, with threshold edge rows in JUnit; (3) `QualiaApi.value` returns an `Optional`, and gas reads are stated; (4) an outcome with no `carrier` writes every kind the quale lists; (5) which side `quale` and `qualia` answer from, and the client's set emptied on logout; (6) floor toward the lower number, both amounts 0, and what the game really does with a newer format on disk and on the network (the per-stack format byte dropped for a login check); (7) the client-side sync row recorded as `skipped` on a dedicated server. The four points for the author (an unordered flag with no unordered shape built, even thresholds, undeclared values kept, data files only) are taken as proposed and built so each is one place to change.

**Marks.** A line ending **(choice)** is a decision this sketch makes that the contract or the brief left open; each is listed again under "Choices" at the end. **(check)** marks a fact about the game or a mod that the build confirms first, with `javap` or the jar, before relying on it.

## The shape in one paragraph

A pack declares each quale in a data file, `data/<namespace>/qualia/quale/<path>.json`, whose ID is `<namespace>:<path>`; Qualia reads them in a reload listener, checks each with Heddle's `DataFormat` and the contract's refusals, and keeps the accepted ones as `Quale` objects. A quale's shape comes from a **shape type** in Qualia's own lookup (`qualia:levels`, `qualia:percentage`, `qualia:number`; another mod adds its own in `RegisterShapesEvent`). A value lives in one data component, `qualia:values`, on an item stack or a fluid stack: a small map from quale ID to stored whole number, sorted by ID, never holding a default, removed when empty. Qualia registers four rule types and a merger into Heddle in Java, so another suite mod reads, tests, sets and blends qualia through Heddle without naming Qualia, plus a sync channel that carries the definitions to clients for segment 4's tooltip. Every read of a value takes a `RuleContext`, so a value that changes over time can arrive later without changing a caller. A KubeJS binding, `Qualia`, lets a server script read, set and test values; KubeJS stays optional exactly as for Heddle. `/qualia` commands drive all of it for the test world.

## 1. A quale as data

### The file

`data/<namespace>/qualia/quale/<path>.json` declares the quale `<namespace>:<path>` **(choice: the folder; `qualia/carry/` is left for segment 4's carry rules)**. A pack declares its qualia in its own namespace; a mod that ships qualia ships them as data files in its own jar, under its own namespace, as every mod ships data. Qualia refuses only `minecraft` and `qualia`; elsewhere the game's ordinary datapack order decides which file wins, as for any data file **(choice, revision 2: the plan's session's change 1; Heddle's rule for script types does not fit data files, which a mod ships in its own namespace)**.

| Key | Required | Written as | Meaning |
|---|---|---|---|
| `format` | yes | `1` | Checked by `DataFormat` (`qualia:quale`, current 1, oldest 1) |
| `shape` | yes | a string (the shape type, for a shape with no settings: `"percentage"`), or an object `{ "type": ..., ...settings }` | Which shape, with its settings. A type with no namespace means `qualia:` **(choice)** |
| `default` | no | a value in the shape's written form | The value a carrier that stores none is taken to have. Left out: the shape's lowest value, the author's "a missing quality is the lowest" as the default of the default **(choice)** |
| `carriers` | yes | a list of `"item"`, `"fluid"`, `"gas"`, at least one, no repeats | Which kinds it may sit on |
| `combine` | for `fluid` or `gas` | `"weighted"`, `"lowest"` or `"highest"` | How two amounts with different values become one ("Combine rules", below) |
| `name` | no | a translation key (string) or a text component (object) | The quale's name. Left out: the key `quale.<namespace>.<path>` **(choice)** |
| `colour` | yes | `"#RRGGBB"` or a named text colour (`"gold"`) | The colour this quale's line is drawn in. Required, since the author asked for a colour per quale **(choice: required rather than a fallback colour)** |
| `bands` | no | a list of ranges (below) | Where a value is drawn bad, middle or good |

Any other key is refused, naming it, so a typo (`"colur"`) is caught when the file loads instead of silently ignored **(choice)**.

**Bands** are a list of objects `{ "from": <value>, "to": <value>, "band": "bad" | "middle" | "good" }`, each bound written in the shape's own written form and inclusive; `from` left out means the shape's lowest value, `to` left out its highest **(choice: the written form the contract left open)**. Refused when the file loads: a bound the shape cannot read, `from` above `to`, two ranges that overlap (named by their positions in the list). A value in no range is drawn plain (contract, [proposal]). Bands are read, checked and synced here and drawn in segment 4.

### One example per shape

```json
// data/mypack/qualia/quale/cut.json: three levels, item only, no combine needed
{
  "format": 1,
  "shape": { "type": "levels", "steps": ["rough", "fair", "clean"] },
  "carriers": ["item"],
  "colour": "#B08D57"
}
```

```json
// data/mypack/qualia/quale/purity.json: a percentage on items and fluids, with bands
{
  "format": 1,
  "shape": "percentage",
  "default": 0,
  "carriers": ["item", "fluid"],
  "combine": "weighted",
  "colour": "#E0C060",
  "bands": [
    { "to": 19, "band": "bad" },
    { "from": 20, "to": 79, "band": "middle" },
    { "from": 80, "band": "good" }
  ]
}
```

```json
// data/mypack/qualia/quale/grit.json: a number from 0.0 to 10.0 in tenths
{
  "format": 1,
  "shape": { "type": "number", "min": 0, "max": 10, "decimals": 1 },
  "default": 0,
  "carriers": ["item", "fluid", "gas"],
  "combine": "weighted",
  "colour": "gray"
}
```

`levels` with thresholds written out (the score a step needs, the first 0, rising):

```json
"shape": { "type": "levels", "steps": ["rough", "fair", "clean"], "thresholds": [0, 0.5, 0.9] }
```

### The loading checks

Each is a refusal that names the file and leaves the rest of the files loading: one ERROR line per file, and the file listed by `/qualia refused` until the next reload. From the contract: a `default` the shape cannot store; a `combine` the shape does not allow; a `fluid` or `gas` carrier with no `combine`; a `gas` carrier whose `combine` is not `weighted`; overlapping bands. Added here: a missing or bad `format` (`DataFormat`'s own message); an unknown shape type; the shape's own settings refused by its type (each shape's checks are in section 2); an empty or repeated `carriers`; the namespace `minecraft` or `qualia`; an unknown key; a `colour` that is not a colour; a band bound the shape cannot read or `from` above `to`; a `number` shape whose bounds, in stored units (value × 10^decimals), do not fit in a whole number of Java's `int` (max 1,000,000 with 4 decimals is 10,000,000,000, refused) **(choice: the added refusals)**.

A refused file declares nothing: a quale is either accepted whole or absent, never half-read.

## 2. Shapes

### What a shape supplies

A **shape type** reads a quale's `shape` settings into a **shape**; the shape is everything the contract's table "What a shape supplies" lists. The stored form is always whole numbers between the shape's `min()` and `max()`, inclusive; the shape decides what they mean.

| The contract's line | On `Shape` |
|---|---|
| A stored form: whole numbers with bounds | `int min()`, `int max()` |
| An order, or the mark "unordered" | `boolean ordered()` (stored order is the shape's order when true) |
| A reading as a number | `double read(int stored)` |
| A way back from a number, landing on the stored form | `int fromNumber(double number)`: rounds down, then clamps into bounds |
| From a score of 0 to 1 | `int fromScore(double score)` |
| The combine rules it allows | `Set<Combine> combines()` |
| A display: text, exactly what is stored | `Component display(int stored)` (the text alone; colour, band and cue are segment 4's) |
| A way to read a value written in data | `DataResult<Integer> parse(JsonElement written)`, and back: `JsonElement written(int stored)` |

The two rules, for every shape: **what is shown is what is stored** (a shape never stores more precision than `display` shows, so two stacks that read the same are the same), and **landing on the stored form rounds down** (`fromNumber`, `fromScore` and every combine floor, then clamp). Qualia's JUnit tests hold each built-in shape to both; a mod's shape gets a small test helper in the docs (`docs/shapes.md`) that runs the same checks on it **(choice: the helper is a documented pattern, not a public class, so the `api` stays small)**.

### The first three

| | `levels` | `percentage` | `number` |
|---|---|---|---|
| Settings | `steps`: a list of at least 2 step IDs (lower case, `[a-z0-9_]`, no repeats); optional `thresholds`: one per step, the first 0, strictly rising, each from 0 to 1 | none | `min`, `max` (required, `min` < `max`), `decimals` (0 to 4, default 0) **(choice: at most 4)** |
| Stored | the step's position, 1 to n | 0 to 100 **[author]** | `round(value × 10^decimals)` for the bounds, so `min`, `max` written with more decimals than `decimals` are refused; stored from `min × 10^d` to `max × 10^d` |
| Ordered | yes | yes | yes |
| Reads as | its position | 0 to 100 | `stored / 10^d` |
| Way back | floor, clamp to 1 to n | floor, clamp to 0 to 100 | floor of `number × 10^d`, clamp |
| From a score | the highest step whose threshold the score meets; thresholds even when not written, step i (from 1) needing `(i − 1) / n` | `floor(score × 100)` | `fromNumber(min + score × (max − min))` |
| Combines allowed | all three | all three | all three |
| Written in data | a step's ID: `"fair"` (a position number is refused, so data reads as its maker means) **(choice)** | a whole number `70`, or text `"70"` or `"70%"` | a number `2.5` or text `"2.5"`; more decimal places than `decimals` is refused, not rounded **(choice: a value written in data is exact)** |
| Written back | the step's ID | the number | the number with exactly `decimals` places |
| Display | the step's translated name, key `quale.<namespace>.<path>.<step>` (falls back to the step ID) **(choice)** | `70%` | the number with exactly `decimals` places (`2.5`, `10.0`) |

**"Rounds down" is a floor toward the lower stored number, never truncation toward zero** (revision 2): a `number` shape may have a negative `min`, and `-2.55` in tenths lands on `-2.6`. A JUnit row covers it, and one more covers a score just under and exactly at each even threshold of three steps (0.3333 is still the first step's, 1/3 the second's, 0.72 the third's). A score of exactly 1 with even thresholds lands on the top step; `percentage` from a score of 1 is 100. Floating point is guarded where it bites: a value within 4 units in the last place (`Math.ulp`) of a whole number counts as that number before the floor (revision 3: a relative 1e-9 would reach a whole stored unit near 1e9 and turn the floor into rounding; in ulps it never does, so `999999999.6` still lands on 999999999), so `0.29 × 100` (28.999999999999996 as a double) lands on 29 and `0.57 × 100` on 57, not 28 and 56; and below zero too: `-0.07 × 100` is -7.000000000000001 as a double, which floors to -8 without the guard and lands on -7 with it **(choice; JUnit rows built from 0.29 and 0.57, which fail without the guard: checked by building once with the guard off)**.

### Combine rules

`Combine` is a closed set of three, the contract's words: **`weighted`** (the amount-weighted average of the stored numbers, rounded down), **`lowest`**, **`highest`**. They work on stored numbers, so a combine never leaves the stored form and never needs `read`. `lowest` and `highest` need an ordered shape; `weighted` needs an ordered shape whose stored numbers are evenly spaced, which is all three of the first **(choice: so a mod's unordered shape allows none, and the contract's refusals follow without a special case: a fluid or gas quale on an unordered shape has no allowed combine and is refused)**. A side that stores none takes part at the quale's default, with its amount, as the contract's "an input that stores no value reads as the default" does for carry rules. The weighted average is computed in exact integer arithmetic (`BigInteger` when the products would pass a `long`) and floored toward the lower number (`Math.floorDiv`, so a negative average rounds down, not toward zero), so a large gas amount can never round a value up **(choice)**. With both amounts 0, `weighted` gives the plain mean of the two, floored; `lowest` and `highest` ignore amounts. A negative amount is refused (`IllegalArgumentException`) **(revision 2)**.

### Registering a shape

```java
modBus.addListener(RegisterShapesEvent.class, e ->
        e.register(ResourceLocation.fromNamespaceAndPath("mymod", "origin"), OriginShape::parse));
```

`RegisterShapesEvent` is a mod-bus event posted once during common setup, to each mod in mod order with its container active, as Heddle's `RegisterHeddleEvent` is; an ID must be in the registering mod's namespace, and a second registration of an ID throws. After it the shape types are fixed **(choice: Qualia's own lookup filled by an event, the same pattern as Heddle's lookups, rather than a NeoForge registry)**. Shape types are registered on both sides, which the sync below relies on.

## 3. Values on items and fluids: the stored form

One data component type, **`qualia:values`**, registered in Minecraft's data component registry, which item stacks and NeoForge's `FluidStack` share (Fable checked that a fluid stack carries components) **(check: the registry and `DeferredRegister.createDataComponents`)**. Its value is an immutable map from quale ID to stored whole number, sorted by the ID as text, with equality and hash code by content, so two stacks with the same values stack and two with different values do not, as the spike saw with a custom mark.

- **Only Qualia writes it.** The component type is not in the `api`; every write goes through `QualiaApi` (or Qualia's rule types, commands and script binding). A script can still write it raw with KubeJS's `stack.set('qualia:values', ...)`; the docs say not to, and Qualia lands such a value on the stored form at its next write.
- **A value equal to its quale's default is never stored, and a component left empty is removed.** Every write lands the whole map: each declared entry is clamped onto its shape's bounds and dropped if it equals the default; an empty map removes the component. So a stack at every default is a plain stack.
- **The format number** sits inside the component's saved form: `{ format: 1, values: { "mypack:purity": 70, "mypack:cut": 2 } }`. A plain stack has no component at all, so the number costs it nothing; a graded stack pays about a dozen bytes. The in-memory value carries no number (it is always the current form); decoding an older format migrates it, a newer one is a codec error naming Qualia's format **(choice)**.
- **What the game then does with a newer format on disk** (revision 2, read in Minecraft 1.21.1's classes with `javap`, 2026-12-02): `ItemStack.parse` decodes with `resultOrPartial`, logging `Tried to load invalid item: '...'`, and a stack's components are a `DataComponentPatch`, whose codec is DFU's `Codec.dispatchedMap`. DFU's map codec keeps the entries that decode as a partial result, so the stack loads **without its qualia** and the log has one error line; a JUnit test runs DFU's own map codec over Qualia's codec to show it. NeoForge's `FluidStack.parse` decodes the same way. So a world saved by a newer Qualia and opened with an older one loses those stacks' qualia, items and fluids alike, wherever the game's own `ItemStack.parse` or `FluidStack.parse` reads them; a mod that decodes stacks with `.result()` or `getOrThrow()` instead may lose the whole stack or throw. Downgrading is not supported, and the docs say so plainly (revision 3).
- **The network form has no per-stack format byte** (revision 2): a stream codec that throws disconnects the client, so a byte could only change the message. Instead Qualia registers one payload type of its own, `qualia:format`, versioned by the network form ("1") and never sent: NeoForge's login negotiation compares every required payload's version and stops a client whose Qualia writes another network form, with its own message ("The client wants the payload to be version: ..., but the server wants it to be version: ..."; `neoforge.network.negotiation.failure.version.mismatch`, read in NeoForge 21.1.265's lang file). NeoForge has no general mod-version check at login. The stream form is the count, then the pairs (ID, varint).
- **Written by hand** (a command or a test), the saved form is vanilla's item argument syntax: `minecraft:raw_iron[qualia:values={format:1,values:{"mypack:purity":70}}]`.
- **Gas:** a `gas` carrier is accepted and checked, and nothing is stored for it here; Effluvia's table (phase 3a) holds gas values and blends them through Heddle's merger, which works on the same component in a `DataComponentPatch`.
- **A value on a kind the quale does not list** is refused when written (`DataResult.error`, naming the quale and the kind) and read as the default if it is there anyway.

## 4. The package `dev.acemagex.qualia.api`

### Definitions

| Type | Signature | Promise |
|---|---|---|
| `Carrier` | `enum { ITEM, FLUID, GAS }`; `String id()` (`"item"`...) | The kinds of carrier, as data writes them |
| `Combine` | `enum { WEIGHTED, LOWEST, HIGHEST }`; `String id()`; `int combine(int a, long amountA, int b, long amountB)` | The combine rules, on stored numbers, rounding down. A closed set **(choice: an enum; a fourth rule would be a new release, and none is asked for)** |
| `Band` | `enum { BAD, MIDDLE, GOOD }`; `String id()` | The author's three bands |
| `BandRange` | `record BandRange(int from, int to, Band band)` | One range, in stored numbers, inclusive |
| `Quale` | `final class`, made by Qualia's loader (a public constructor that checks bounds); `ResourceLocation id()`, `Shape shape()`, `int defaultValue()`, `JsonObject source()`, `Set<Carrier> carriers()`, `Optional<Combine> combine()`, `Component name()`, `TextColor colour()`, `List<BandRange> bands()`, `Optional<Band> band(int stored)`, `boolean carries(Carrier)` | One accepted definition. Immutable; the same object on the server and, rebuilt from the synced form, on the client |
| `Shape` | `interface`; the members in section 2's table, plus `ResourceLocation type()` and `JsonObject settings()` | A configured shape. Implementations must keep the two rules |
| `ShapeType` | `@FunctionalInterface interface`; `DataResult<Shape> parse(JsonObject settings)` | Reads a quale's `shape` object (its `type` included; ignore what you do not read). A missing or bad setting is an error naming it |
| `RegisterShapesEvent` | mod-bus `Event`, `IModBusEvent`; `void register(ResourceLocation id, ShapeType type)`; nested `Registrar` interface with a public constructor taking it, as Heddle's | Posted once during common setup; namespace checked; fixed after |

### Reading and writing values

| Type | Signature | Promise |
|---|---|---|
| `QualeValue` | `record QualeValue(Quale quale, int value, boolean isStored)`; `double number()` (the shape's reading), `JsonElement written()`, `Component display()` | One quale's value on one carrier: `isStored` false means the carrier stores none and `value` is the default |
| `QualiaApi` | `final class`, static: `Optional<Quale> quale(ResourceLocation id)`; `Collection<Quale> qualia()`; `Optional<ShapeType> shapeType(ResourceLocation)`; `Optional<QualeValue> value(RuleContext ctx, Carrier carrier, ResourceLocation quale)` (empty: the quale is not declared; a typo in a pack's data is never an exception inside another mod's code); `List<QualeValue> values(RuleContext ctx, Carrier carrier)` (the stored ones of declared qualia that list the kind, in ID order); `Map<ResourceLocation, Integer> unread(RuleContext ctx, Carrier carrier)` (every other stored entry, below); `DataResult<Unit> set(ItemStack stack, ResourceLocation quale, int value)`, the same for `FluidStack`; `DataResult<Unit> setWritten(ItemStack, ResourceLocation, JsonElement)` and for `FluidStack`; `DataResult<Unit> setFromScore(ItemStack, ResourceLocation, double score)` and for `FluidStack`; `void clear(ItemStack, ResourceLocation)` and for `FluidStack`; `static void install(Services)` | The entry point. **Reads take a `RuleContext`** and the carrier kind to read from it (shape 2 of the five: a value that changes over time arrives later behind the same call); writes act on the stack in place, as `ItemStack.set` does, land the whole map (section 3), and refuse an undeclared quale, a kind the quale does not list, or a value the shape cannot store, changing nothing. `quale` and `qualia` answer from the server's loaded definitions on the server and from the synced ones on the client |
| `QualiaApi.Services` | nested `interface` bundling the above | So the `api` names no internal class; Qualia installs it from its constructor, once |

**Values no other read gives** (no hidden quale, [author]; revision 3): `QualiaApi.unread(RuleContext ctx, Carrier carrier)` gives `Map<ResourceLocation, Integer>`, the stored entries on the context's carrier that `values` leaves out: those whose quale is not declared, and those of a declared quale that does not list this kind (its file changed after they were written). Raw stored numbers, in ID order. With `values`, every entry on a carrier is reached, so segment 4's formatter (and later mods' Jade lines, through whatever Heddle route segment 4 settles for the formatter) can show them as unknown qualia with their raw stored numbers. It reads through the context like every other read.

**`Carrier.GAS` in this version:** nothing stores gas, so `value(ctx, GAS, q)` gives the default (`isStored` false) for a declared quale, whether or not it lists `gas`, and `values(ctx, GAS)` gives an empty list. The same holds for any kind a quale does not list, and for a context with no stack of the kind asked. Writes have no gas form (there is no gas stack).

**Which side answers** (revision 2, the plan's session's change 5). In single-player the server's definitions and the client's synced ones live in one JVM, so there is no single static set. A read that takes a `RuleContext` asks `ctx.level().isClientSide()`; `quale(id)` and `qualia()` (and writes, and the merger) ask the calling thread (revision 3): **on a dedicated server always the server's set** (by `FMLEnvironment.dist`); on a client, the server's set for a thread of the integrated server's thread group and the synced set for any other thread, which is how NeoForge's `EffectiveSide` divides them (it answers "client" for every thread outside the server's group, so a worker thread in single-player gets the synced set). Reading rules at load time never goes through this: a rule's read-time check uses the server's set directly, and a rule answering asks its context's level. The client's set is never a copy Qualia keeps: it is rebuilt from Heddle's channel value whenever that value object changes, and Heddle clears the value on logout, so after leaving a world the client holds no definitions until the next server's first sync arrives. A JUnit row checks that the client view follows the channel value, emptied included.

`set` takes a stored number (for a mod that has one); `setWritten` the written form (`"fair"`, `70`); `setFromScore` a score from 0 to 1 (refused outside it). Writing a value equal to the default removes the entry.

## 5. What Qualia registers into Heddle

All in Java, in `RegisterHeddleEvent`, in Qualia's namespace, so a pack script can never shadow them (Heddle's namespace rule).

**Which carrier a rule reads or writes** (the contract's open question 5, answered here). Every rule below takes an optional `"carrier": "item" | "fluid"`. **For the quantity and the condition**, left out: if the quale lists only one of `item` and `fluid`, that one; otherwise the context's item stack when it has one, else its fluid stack **(choice)**. **For the outcomes**, left out: the outputs of every kind the quale lists, items and fluids both; the context's item is usually an input, and a process that holds an item and makes a fluid would otherwise write nothing **(revision 2, the plan's session's change 4)**. `outputs` positions need `carrier` named when the quale lists both kinds; without it the rule is refused when read if the quale is declared then, else at its first run (one ERROR line, nothing written). A context with neither stack: the quantity reads the default and the condition answers no (`qualia.rule.no_carrier`); the outcomes never read the context's stacks, only the outputs, so they write as usual (revision 3). A `gas` carrier is refused in a rule in this version (nothing stores gas yet).

**Definitions that arrive after a rule is read.** Another mod's reload listener can read a rule naming `mypack:purity` before Qualia's has loaded the quale files: NeoForge orders reload listeners by registration, and no suite mod depends on Qualia. So each rule keeps the quale ID and the written value it was given, checks at read time what can be checked without the definition (the keys, the shape of the JSON), checks the rest against the definition at read time when it is already loaded, and otherwise resolves at its first evaluation after the definitions load, caching the result until they reload. A rule that turns out wrong then (an undeclared quale, a value the shape cannot read, `at_least` on an unordered shape, `outputs` positions with no `carrier` on a quale of both kinds) gives one ERROR line naming the rule and answers as Heddle's stand-ins do (no, 0, nothing) until the next reload. Qualia also adds its reload listener at the highest priority among the listeners mods add **(choice)**. That covers only rules another mod reads in its own listener's apply step (revision 3, the second review): `ReloadableServerResources` puts vanilla's listeners (tags, recipes, functions, advancements) before the list mods add, so a rule inside a recipe file is always read before Qualia's definitions, and so is one a listener reads while preparing. Those rules are checked at their first answer, as above. **And no rule is checked against a stale set** (revision 4, the third review's finding 1, and the sixth review's loot-table finding): from the moment a data load starts until Qualia's listener has read the quale files (the start being `AddReloadListenerEvent` at server start, and on `/reload`, `/datapack enable` and `/datapack disable`, also through `/execute ... run`, NeoForge's `CommandEvent` for that command, which fires before the game reads the loot tables, since those are read before `AddReloadListenerEvent`; not seen, so their loot tables' rules are checked against the previous load: a `reload`, `datapack enable` or `datapack disable` line inside a function, for which NeoForge posts no `CommandEvent`, and a reload another mod starts by code), the read-time check sees no definitions, so a rule that is valid only for the new files is never refused against the old ones; and the server's set is cleared when the server stops, so a second world in single-player starts from none. Checked with `javap` (2026-12-02): `SimpleReloadInstance`'s barrier waits on every listener's preparation and on the previous listener's whole task, so listeners apply one after another in the order they were added.

### `qualia:quale`, a quantity

```json
{ "type": "qualia:quale", "quale": "mypack:purity" }
```

The quale's value on the context's carrier, through the shape's reading as a number: a percentage 0 to 100, a level's position, a number's value. A carrier that stores none reads as the default, never as zero (contract, [both]).

### `qualia:quale_is`, a condition

```json
{ "type": "qualia:quale_is", "quale": "mypack:cut", "at_least": "fair" }
```

Exactly one of `at_least`, `at_most`, `exactly`, its value written as the shape reads data. Compared on stored numbers, so it is exact. Refused: no test or more than one; a value the shape cannot read; `at_least` or `at_most` on an unordered shape (contract, [both]). The no's reason names the quale, the test and the value found (`qualia.rule.quale_is`), unless the rule carries Heddle's own `reason`.

### `qualia:set_quale_from_score`, an outcome

```json
{ "type": "qualia:set_quale_from_score", "quale": "mypack:purity" }
{ "type": "qualia:set_quale_from_score", "quale": "mypack:purity", "score": { "type": "curve", "input": { "type": "score" }, "points": [[0, 0], [0.5, 0.2], [1, 1]] }, "outputs": [0] }
```

Sets the quale on the outputs from a score through the shape's `fromScore`. The score is the context's (`heddle:score`) unless `score` names a quantity, which is the contract's "unless a curve is named", written with Heddle's own `curve` **(choice)**; the quantity's answer is clamped to 0 to 1. With no score in the context and no `score` quantity, nothing changes and one WARN line is logged per rule **(choice)**. `outputs` picks positions in the named carrier's output list; left out, every non-empty output of each kind the outcome writes **(choice)**. Each stack is replaced by a copy carrying the value (`Outputs` allows `set`, never add or remove).

### `qualia:set_quale`, an outcome

```json
{ "type": "qualia:set_quale", "quale": "mypack:cut", "value": "clean" }
```

Sets the quale on the outputs to a written value; `"value": "default"` is not special: write the default's own value, which clears the entry. `carrier` and `outputs` as above.

### The merger

Registered for `qualia:values`. Given the two sides' maps (null for a side with none) and their amounts, for each quale in either map:

- equal on both sides (a missing entry is the default): kept;
- different, declared, with a `combine`: that rule, weighted by the amounts where it asks;
- different and either undeclared (no shape to combine by) or with no `combine` (an item-only quale): **refused**, naming the quale (`qualia.merge.no_combine`, `qualia.merge.undeclared`), so the two stay apart, as the game does today;
- the result is landed (defaults dropped); all defaults gives `Merged.absent()`, so the merged stack is plain.

Heddle calls a merger for items and fluids alike; a quale that lists `item` but not `fluid` still combines by its rule on items (a vessel blending items), and its `combine` is optional there, so such a merge is refused when it has none. Item-only qualia without a combine never blend, which matches the contract's "a carry rule that reads several units of it must name its own aggregate".

### The sync channel

`qualia:definitions`: the accepted definitions, each as its ID and its file's JSON (compacted, `format` included), re-read on the client with the same shape types; a definition the client cannot read (a different Qualia, a shape type the client lacks) is left out on the client with one log line **(choice: the source JSON rather than a stream codec per shape, so a mod's shape needs no network code)**. Sent by Heddle on join and after `/reload`. Size: a definition is about 150 to 400 bytes, so about 160 to 440 fit under Heddle's 64 KiB guidance and about 2,500 to 6,700 under the 1,000,000 bytes Heddle refuses past. Qualia logs a WARN when the encoded value passes 64 KiB, naming the size; past 1,000,000 Heddle refuses to send it (one ERROR line) and the client keeps the value it had, which on a first join is none, so segment 4's tooltip would draw no qualia lines until the pack declares fewer. Splitting the channel is the fix if a pack ever needs more; nothing here closes it off.

## 6. The script-facing surface (KubeJS)

A KubeJS plugin under `dev/acemagex/qualia/compat/kubejs/`, reached only through `kubejs.plugins.txt`, adds one binding, **`Qualia`**, to **server scripts** **(choice: server only; client scripts get it when segment 4 has something for them to draw)**. Qualia's entry in `tools/suite.js` gets `optional: { kubejs: [...] }` and `compileAgainst: ['kubejs', 'rhino']`, and its `build.gradle` the same `compileOnly` block as Heddle's. With no KubeJS the binding does not exist and nothing else changes; `server --bare` shows it.

| Call | Gives | Notes |
|---|---|---|
| `Qualia.read(carrier, quale)` | the value as a number (the shape's reading); the default when none is stored | `carrier` is an item stack or a NeoForge `FluidStack` (KubeJS 7's own fluid type); a string item ID is read as one item **(choice)** |
| `Qualia.written(carrier, quale)` | the value in its written form, as text (`"fair"`, `"70"`, `"2.5"`) | |
| `Qualia.isStored(carrier, quale)` | `true` when the carrier stores a value for it | |
| `Qualia.set(carrier, quale, value)` | the same stack, changed in place | `value` in the written form (`'clean'`, `70`, `'2.5'`); a value equal to the default clears the entry; throws with Qualia's message when refused |
| `Qualia.setFromScore(carrier, quale, score)` | the same stack | `score` from 0 to 1 |
| `Qualia.clear(carrier, quale)` | the same stack | |
| `Qualia.test(carrier, quale, test, value)` | `true` or `false` | `test` is `'at_least'`, `'at_most'` or `'exactly'`, as in data |
| `Qualia.qualia(carrier)` | a map of the stored values, `{ 'mypack:cut': 'clean' }`, written form | Plain JavaScript reads it with dots and brackets |
| `Qualia.quale(id)` | the definition (`Quale`), or `null` | `.shape().type()`, `.carriers()`, `.colour()`... |
| `Qualia.declared()` | the IDs of every declared quale | |

An undeclared quale throws with Qualia's message ("no quale ... is declared") in every call but `Qualia.quale(id)`, which answers `null` so a script can ask whether one is declared, since a script that reads a typo should stop where the typo is (revision 3; `clear` throws too since revision 4). Reads build a `RuleContext` in the server's overworld (the shared clock), so they keep shape 2's promise without a script having to know it; each read call also takes an optional last argument, a level **(choice)**. `set` throws on a refusal rather than returning a flag, because a silent false in a script is the failure nobody notices **(choice)**.

**May a script declare a quale?** The proposal: **data files are the only way in Qualia itself**, and a script that wants to declare one writes the file through KubeJS's own data generation, `ServerEvents.generateData('after_mods', e => e.json('mypack:qualia/quale/purity', {...}))`, which goes through the same loader, the same checks and the same sync **(choice)**. Why: one source of truth for the definitions the server checks and syncs; `/reload` and the refusals work the same for both; a pack without KubeJS declares qualia the same way; and Qualia gets no second loading path to keep equal to the first. (Check, before the docs promise it: the `generateData` event's stages and `json` call in the installed KubeJS.)

## 7. The commands

All under `/qualia`, operator permission (level 2). Each answers in chat, writes the same line to the log as `[qualia] <command> -> <answer>`, and **returns a number**, read through Brigadier as H1 does (`t.cmd` returns nothing).

A **carrier** in a command is `item <item> <count>` (vanilla's item argument, components included, so a test can also hand Qualia a raw stored form) or `fluid <fluid> <amount> <values>`, where `<values>` is a compound tag of written values, `{}` for a plain fluid, `{"mypack:purity":70}` otherwise **(choice: a fluid stack has no vanilla argument)**.

| Command | Answer | Returns |
|---|---|---|
| `/qualia list` | each declared quale: ID, shape, default, carriers, combine | the number declared |
| `/qualia refused` | each file refused at the last load: `file: reason` | the number refused |
| `/qualia check <name> <json>` | runs the loader's checks on a definition given as text, naming `<name>` as its file, and declares nothing | 1 accepted, 0 refused |
| `/qualia get <carrier> <quale>` | the reading, the written form, `stored` or `default` | the stored whole number (the default's, when none is stored) |
| `/qualia set <carrier> <quale> <value>` | the resulting stack with its components, or `plain` | how many qualia the result stores (0: a plain stack); -1 refused |
| `/qualia test <carrier> <quale> at_least\|at_most\|exactly <value>` | `yes` or `no: <reason>` | 2 yes, 1 no, 0 error |
| `/qualia merge <carrier a> <carrier b> [read <quale>]` | through Heddle's `Mergers.merge(prototype, patchA, amountA, patchB, amountB)` (the stack helpers give no reason), the two being the same item or fluid: the joined stack, or `refused: <component>: <reason>` | 2 joined, 1 refused; with `read`, the quale's stored number in the joined stack, -1 refused |
| `/qualia rule quantity <carrier> [score <s>] <json>` | runs a Heddle quantity with the carrier in the context | the answer rounded down |
| `/qualia rule condition <carrier> [score <s>] <json>` | runs a Heddle condition | 2 yes, 1 no, 0 error |
| `/qualia rule outcome <carrier> [score <s>] read <quale> <json>` | runs a Heddle outcome with the carrier as the one output | the quale's stored number on that output afterwards; -1 on error |
| `/qualia sync` | the definitions in the channel's value and its encoded size | how many definitions the server would send |
| `/qualia sync client` | what the client side of the channel last received, in this JVM | how many definitions it holds; 0 on a dedicated server, which has no client side |

`/qualia check` exists so the test world can show a refusal naming its file without a broken file in the pack: a bad file in the test world's datapack would load in every world the pack makes, logging an error on every launch and raising a `[game]` note in every session. JUnit covers every refusal through the same loader function (a departure from the brief's test list: "Departures from the brief", 1).

## 8. Tests

- **JUnit** (no game, with every `suite.js build`): each shape's stored form, order, reading, way back, score and rounding at the edges, and its written form both ways; each combine rule, with a default side and with amounts past a `long`; every loading refusal, each naming the file; "the default is never stored" and "an empty map is removed" through the landing function; bands' overlap and bounds; the merger's four cases and `absent`; the stored form's codec round trip and a newer format refused; DFU's own map codec over Qualia's codec, keeping the other entries when Qualia's fails; the network form's round trip; the sync value's round trip, and the client's set following the channel value, emptied included; both amounts 0 and a negative amount refused; a test shape that is unordered, refused on a fluid and in `at_least` (through `qualia:quale_is` read against a declared quale), and `outputs` positions with no `carrier` refused at read for a quale of both kinds (revision 3).
- **The test world, module H**, new test **H3** beside H1 and H2, one fact per row, driven through `/qualia` and `/heddle`: the test quales load (`/qualia list`); a bad definition is refused with its name (`/qualia check`); a value set on an item reads back; an item set to the default is plain and merges with a plain one; the same two on a fluid; the quantity, the condition and both outcomes answer through Heddle rules; two fluids at different values blend by the quale's combine (`merge ... read`); the server side of the sync holds the definitions. **The client side of the sync** is a row that only a run with a client can answer: it reads `/qualia sync client`. The runner already has a `skipped` row status for a row that cannot run here (`t.row(name, 'skipped', why)`, which `t.fromRows` leaves out of the verdict), so on a dedicated server the test's own logic records that row as skipped with the reason, never a pass, and segment 5's single-player run answers it; the testing page says so (revision 2, change 7). Nothing needs the author's eye.
- The test quales live in the test world's datapack (`minecraft/config/paxi/datapacks/faetouched_test_world/data/faetouched/qualia/quale/`), a percentage on items and fluids and a levels quale on items, named `faetouched:h3_...` so nobody takes them for content; they are declared in every world the pack makes, harmlessly, as the test dimension's preset is. None of the pack's namespace goes into the jar.

## 9. Worked examples

### A pack declares a quale and tests it in a rule

```json
// data/mypack/qualia/quale/cut.json
{ "format": 1, "shape": { "type": "levels", "steps": ["rough", "fair", "clean"] }, "carriers": ["item"], "colour": "#B08D57",
  "bands": [ { "to": "rough", "band": "bad" }, { "from": "clean", "band": "good" } ] }
```

Any suite mod's data that takes a Heddle condition (a stint step's gate, a market's "this or better", say) then writes:

```json
{ "type": "qualia:quale_is", "quale": "mypack:cut", "at_least": "fair", "reason": "mypack.needs_fair_cut" }
```

Tried by hand: `/qualia rule condition item minecraft:raw_iron 1 {"type":"qualia:quale_is","quale":"mypack:cut","at_least":"fair"}` answers `no` (plain ore is rough, the default).

### Stint sets a quale from a score without naming Qualia

Stint knows only Heddle. Its harvest builds a context holding the step's score and runs the outcome its data names:

```json
"on_complete": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut" }
```

```java
// in Stint, names only dev.acemagex.heddle.api
Outcome onComplete = HeddleApi.rules(registries).outcome(json.get("on_complete")).getOrThrow();
Outputs yield = Outputs.ofItems(List.of(new ItemStack(Items.RAW_IRON, 6)));
onComplete.apply(RuleContext.of(level).position(vein).actor(player).score(0.72).build(), yield);
// yield.items().get(0) now carries mypack:cut = clean (even thresholds 0, 1/3, 2/3: 0.72 meets 2/3); with Qualia absent the type is
// unknown, the outcome does nothing, and the ore comes out plain
```

### A pack script reads and sets a value

```js
// kubejs/server_scripts/grading.js: a pack crafting recipe of its own (spike B1's route) keeps the ore's purity
ServerEvents.modifyRecipeResult('mypack:refine_ore', event => {
  if (typeof Qualia === 'undefined') { event.success(event.item); return }   // the result must always be set: a handler that sets none leaves the craft with no result
  var ore = event.grid.find(Item.of('minecraft:raw_iron'))   // finding the input: illustrative, checked against KubeJS 7 before the docs show it
  var purity = Qualia.read(ore, 'mypack:purity')              // 0 when the ore stores none: the default
  event.success(Qualia.set(event.item.copy(), 'mypack:purity', Math.max(0, purity - 5)))
})
```

(Carry rules as data, which make most such scripts unnecessary, are segment 4's.)

## 10. The contract's open questions, answered

| Question | Recommendation | Why | Whose |
|---|---|---|---|
| May a quale have no order (an origin, a maker's mark)? | **Yes, as a shape a mod may add; none of the first three is unordered.** `Shape.ordered()` is in the `api`, and the refusals Fable named follow from it with no special case: an unordered shape allows no combine, so it is refused on fluids and gases; `at_least`/`at_most` are refused on it. A JUnit test shape proves both | It keeps the interface stable for the day an origin quale is wanted, and builds no content now. Adding the flag later would change a signature every shape implements, which is the five shapes' test | The author's, for whether the pack ever wants one; the flag itself is this sketch's |
| Even thresholds for `levels` by default, or always written out? | **Even by default, written out when the settings give `thresholds`** | Three levels is the common case and reads at a glance; a pack maker who wants "fine is rare" writes the thresholds. Either way the data says what it means | The author's (the contract marks it a proposal) |
| What a quale's file looks like per shape, bands included | Section 1 | | Agreed by the plan's session; the author sees it in the pack maker's page |
| A stored value whose quale is no longer declared, or whose shape changed | **Undeclared: kept on the stack untouched**, read by nothing (rules naming it answer as stand-ins, with one log line), refused by the merger when it differs, shown by segment 4 as an unknown quale (no hidden quale). **Shape changed: read clamped** onto the new bounds (rounding down: above the top reads as the top), and landed on the new form at Qualia's next write to that stack; a value now equal to the default is dropped then. A `levels` step removed or reordered changes what stored positions mean, which Qualia cannot see: the docs say to add steps only at the end **(choice)** | Deleting values whose file failed to load would destroy a world's grades over one typo in a datapack; keeping them costs only stacks that do not stack until the file is back | Proposed here; the author's if it should instead strip them |
| What the context's carrier is when a rule has both an item and a fluid | **A `carrier` setting on every rule. Left out, the quantity and the condition read the kind the quale lists if only one, else the item when the context has one, else the fluid; the outcomes write the outputs of every kind the quale lists (revision 2, change 4)** | The common case needs no setting, and a rule over a quale on both kinds can say which | Proposed here |

## 11. Choices

Every decision above that the contract or the brief left open, in order:

1. Definitions in `data/<namespace>/qualia/quale/`; carry rules left `qualia/carry/`.
2. Quale files refused in `minecraft` and `qualia` only; elsewhere datapack order decides (revision 2).
3. A shape type with no namespace means `qualia:`; a shape with no settings may be a bare string.
4. `default` optional, the shape's lowest value when left out.
5. `name` optional, a translation key or a text component, default `quale.<namespace>.<path>`.
6. `colour` required, `#RRGGBB` or a named colour.
7. Bands as `{from, to, band}` in the written form, inclusive, open ends.
8. Unknown keys in a quale file refused.
9. The refusals added to the contract's (section 1).
10. A JUnit helper for a mod's shape as a documented pattern, not a public class.
11. `number`'s `decimals` from 0 to 4.
12. `levels` written values are step IDs only; step names from `quale.<namespace>.<path>.<step>`.
13. Values written in data are exact: more decimals than stored are refused.
14. A tolerance of 4 ulps of the value before every floor (revision 3; a relative 1e-9 would round near the int bounds); a score meets a `levels` threshold within an absolute 1e-9 (scores are 0 to 1).
15. `weighted` needs an ordered, evenly spaced shape; an unordered shape allows no combine.
16. A side with no value combines at the default, with its amount; exact integer arithmetic.
17. Shapes in Qualia's own lookup filled by `RegisterShapesEvent`, not a NeoForge registry.
18. The format number inside the component's saved form (`{format, values}`); the network form versioned by a never-sent `qualia:format` payload, checked at login (revision 2).
19. `Combine` and `Band` as enums.
20. `QualeValue(quale, value, isStored)`.
21. Reads take a `RuleContext`; writes act in place and land the whole map.
22. The carrier a rule uses: a `carrier` setting; else, for the quantity and condition, the rule above, and for outcomes every kind the quale lists (revision 2).
23. Rules resolve their quale late (definitions may load after them); Qualia's reload listener at the highest priority.
24. Rule type IDs: `qualia:quale`, `qualia:quale_is`, `qualia:set_quale_from_score`, `qualia:set_quale`.
25. `set_quale_from_score` takes an optional `score` quantity (the contract's "unless a curve is named"); no score: nothing changes, one WARN.
26. Outcomes write every non-empty output of each kind they write unless `outputs` picks positions, which needs `carrier` named for a quale on both kinds.
27. The merger refuses an undeclared quale, or one with no combine, when the values differ.
28. The sync value is each definition's source JSON, re-read on the client.
29. The KubeJS binding `Qualia`, server scripts only; reads in the overworld unless a level is given; `set` throws on refusal; a string reads as an item.
30. Data files the only way to declare a quale; scripts use KubeJS's `generateData`.
31. A fluid carrier in commands as `fluid <fluid> <amount> <values>`.
32. Undeclared values kept, and readable through `QualiaApi.unread` (with a declared quale's value on a kind it does not list); changed shapes read landed; `levels` steps and labels only appended.

## 12. Revision 4: combining on the shape, the labels shape, and a minimum share

**Status.** Agreed by the plan's session on 2026-12-02 with four changes, folded in below: (1) the combine call carries the share as a record, `Combining`, which "E" defines; (2) a shape reads a written value knowing the mode (`write(mode, written)`), so `remove` and `has` take any labels; (3) reserved names; (4) the empty set's own text. The minimum share ("E") is the author's later call, written here as its own section and built with the rest. The test quales in `kubejs/data` and the `generateData` row stay (listed in the report as things to take out before a release).

The author's call, relayed by the plan's session on 2026-12-02: "We should account for merge rules and just add the label type now, like labels that can be removed on merging or label strengths+group, so that as long as it's in the same group, a stronger label removes the weaker one, ore labels that are non-exclusive, and when they merge, both labels exist on the output." And "Even by default is fine" for `levels` thresholds, which settles that question as sketched. The version stays 0.2.0. Where this section differs from sections 1 to 11, it replaces them.

### A. What changes in the shape interface

A closed `Combine` enum that computes on two stored numbers cannot do a set or a group, so **combining moves onto the shape**, and with it three other things a shape now decides: landing, its tests and its write modes. Qualia's rule types, merger, commands and binding ask the shape by name and never test what kind of shape it is (no `instanceof` on a shape anywhere).

| Member (in `dev.acemagex.qualia.api`) | Signature | Promise |
|---|---|---|
| `Portion` (new) | `record Portion(int value, long amount)`; the constructor refuses a negative amount | One input to a combine: a stored value and the amount it sits on (items, millibuckets, a gas amount; 1 for "one unit") |
| `Shape.combines()` | `Set<String> combines()` (was `Set<Combine>`) | The names of the combine rules this shape accepts. Qualia's five built-in names are `weighted`, `lowest`, `highest`, `union`, `shared`; a mod's shape may accept a name of its own |
| `Combining` (new) | `record Combining(String rule, int minShare)`; `minShare` 0 means none, else 1 to 50 (the constructor refuses anything else); `static Combining of(String rule)` | A quale's combine as its file writes it: the rule's name and its minimum share in whole percent ("E" below) |
| `Shape.allowsMinShare(...)` (new, default) | `default boolean allowsMinShare(String rule)`: true for every name in `combines()` except `weighted` | Whether a rule takes a minimum share; a quale file giving one to a rule that does not is refused |
| `Shape.combine(...)` (new) | `int combine(Combining combining, List<Portion> portions)` | Combines **any number** of portions (at least one) into one stored value, already landed, under the rule and its share. Throws `IllegalArgumentException` for a rule not in `combines()`, a share the rule does not take, or an empty list. One call for the whole list, so `weighted` rounds down once: a pairwise fold of [1, 2, 3] at equal amounts gives 1, the true floor of the mean is 2. Segment 4's carry rules call the same method ("several input units become one reading"; its `mean` is `weighted` with every amount 1) |
| `Combines` (new, final class of static helpers) | `static int weighted(List<Portion>)`, `static int lowest(List<Portion>, int minShare)`, `static int highest(List<Portion>, int minShare)`, `static boolean meetsShare(long amount, long total, int minShare)` | The ordered rules on stored numbers, for any ordered shape to reuse: `weighted` is the floor of the amount-weighted mean, toward the lower number, in exact arithmetic; with every amount 0 it is the plain mean, floored. `lowest`/`highest` with a share as in "E"; with 0 they ignore amounts. `meetsShare` is the one whole-number comparison `amount × 100 ≥ minShare × total` (exact, past a `long`), for a mod's shape to reuse |
| `Shape.land(...)` (new, default) | `default int land(int stored)`; the default clamps into `min()` to `max()` | What every write and every combine passes a value through. A shape with values in its bounds that are still not allowed (two labels of one group) overrides it. "A shape that changed under a value reads clamped" becomes "reads landed" |
| `Shape.fromNumber`, `Shape.fromScore` | `OptionalInt fromNumber(double)`, `OptionalInt fromScore(double)` (were `int`) | Empty: this shape has no way back from a number. Nothing throws: a rule or a call that needs one is refused instead (below) |
| `Shape.tests()` (new, default) | `default Set<String> tests()`: `at_least`, `at_most`, `exactly` for an ordered shape, `exactly` alone for an unordered one | The test names `qualia:quale_is` and `Qualia.test` accept for this shape |
| `Shape.test(...)` (new, default) | `default DataResult<IntPredicate> test(String name, JsonElement written)` | Reads a test's written value once, into a predicate on stored values; refused for a name not in `tests()` or a value the shape cannot read. The default does the three ordered tests on stored numbers |
| `Shape.writes()` (new, default) | `default Set<String> writes()`: `replace` | The write modes this shape accepts |
| `Shape.write(...)` (new, default) | `default DataResult<IntUnaryOperator> write(String mode, JsonElement written)`; the default reads `replace` | Reads a written value once, knowing the mode, into the change it makes to a stored value; Qualia lands the result. Refused for a mode not in `writes()` or a value that mode cannot take (revision 4, the plan's session's change 2: so `remove` can name labels a stored value could never hold together) |
| `Quale.combine()` | `Optional<Combining> combine()` (was `Optional<Combine>`) | The combine rule and its share |
| `Combine` (the enum) | removed | Replaced by names and `Combines` |

**What follows in the rest of Qualia:**

- **The quale file.** `combine` is any name the shape's `combines()` holds, written as a name or as `{ "rule": ..., "min_share": ... }` ("E"). A `fluid` or `gas` carrier still needs one. `gas` needs `weighted`, **or any rule the shape allows with a `min_share`** (the share answers the stray layer the gas rule was for). The consequence "an unordered shape is refused on fluids" (sections 2 and 10) is gone: a shape goes wherever it allows a combine. `bands` need an ordered shape (a range of an unordered value means nothing), so they are refused on any unordered shape: no special case for labels.
- **The merger** hands the shape two portions; carry rules (segment 4) will hand it many.
- **`qualia:quale_is`** reads its test as the one key of the rule that is not `type`, `reason`, `quale` or `carrier`: `{"quale": ..., "has": "blessed"}` as well as `{"quale": ..., "at_least": "fair"}`. With the quale declared at read time, a name not in `tests()` is refused then; otherwise at the first answer, as the other late refusals are (section 5). So a later shape offers its own tests with no change to the rule type.
- **Reserved names** (revision 4, change 3). Since the condition's test is "the one key that is not one of the rule's own", a shape whose `tests()` or `writes()` holds a name the rule types use as a key (`type`, `reason`, `quale`, `carrier`, `mode`, `value`, `score`, `outputs`) is refused: the quale file naming it is refused when it loads, with the shape type and the name. The mod author's page says so.
- **`qualia:set_quale`** gains `"mode"` (default `replace`), checked against the shape's `writes()` the same way. **`qualia:set_quale_from_score`** is refused when the shape's `fromScore` gives nothing (checked against a declared quale at read, else at first run, nothing written).
- **`QualiaApi`** gains `DataResult<Unit> write(ItemStack | FluidStack stack, ResourceLocation quale, String mode, JsonElement written)`; `setWritten` is `write` with `replace`; `setFromScore` is refused (an error result, nothing changed) when the shape has no way back from a score.
- **The `Qualia` binding** gains `Qualia.add(carrier, quale, value)` and `Qualia.remove(carrier, quale, value)` (the modes `add` and `remove`) and the general `Qualia.write(carrier, quale, mode, value)`; `Qualia.test` accepts any name the shape's `tests()` holds.
- **The commands:** `/qualia set <carrier> <quale> <value> [<mode>]`, and `/qualia test <carrier> <quale> <test> <value>` with `<test>` any name the shape offers.

### B. The shape `qualia:labels`

```json
// data/mypack/qualia/quale/vein.json
{
  "format": 1,
  "shape": { "type": "labels",
             "labels": ["iron", "copper", "blessed", "cursed", "faint", "strong"],
             "groups": [["faint", "strong"]] },
  "carriers": ["item", "fluid"],
  "combine": "union",
  "colour": "#9FB0C8"
}
```

| | `labels` |
|---|---|
| Settings | `labels`: 1 to 30 label IDs (`[a-z0-9_]`, no repeats), in a fixed order; optional `groups`: a list of groups, each 2 or more of this quale's labels from weakest to strongest; a label sits in at most one group |
| Stored | one whole number, a bit per label by its position in `labels` (the first label is bit 0); the empty set is 0 and is the default when `default` is left out. 30 labels at most, so the stored number stays a positive `int`; the 31st is refused when the file loads, naming the cap **(the plan's session's spec)** |
| Ordered | no |
| Landing | bits of no label are dropped, then each group keeps only its strongest label present ("a stronger label removes the weaker one"); on every write and after every combine |
| Reads as a number | how many labels it holds |
| Way back from a number, from a score | none (`OptionalInt.empty()`): `set_quale_from_score` and `Qualia.setFromScore` are refused on it |
| Combines | `union` (a label on any side is on the result: "both labels exist on the output") and `shared` (only labels every side holds survive: "labels that can be removed on merging"), then landing; amounts are ignored; a side that stores none takes part at the default, so `shared` with a plain stack keeps only the labels the default holds too (with an empty default, the usual case, the result is plain) |
| Tests | `exactly` (the whole set, landed), `has` (one label, or a list meaning all of them) |
| Write modes | `replace`, `add` (the given labels joined to the stored ones), `remove` (the given labels taken off); each landed after, so adding `strong` to a value holding `faint` leaves `strong` |
| Written in data | a list of label IDs (`["blessed", "strong"]`), a single ID for one label (`"blessed"`), `[]` for none. Refused always: an unknown label. Refused for a value that would be stored (`default`, `exactly`, and the `replace` and `add` modes): two labels of one group (a value written in data is exact, and such a pair could never be stored). Taken as written by `remove` and `has`: `{"mode": "remove", "value": ["faint", "strong"]}` takes off whichever of the group the value holds (revision 4, change 2) |
| Written back | always a list, in the order of `labels` |
| Display | the labels' translated names in the order of `labels`, joined with ", "; keys `quale.<namespace>.<path>.<label>`, falling back to the label's ID. The empty set, which a quale with a non-empty default can store and show, has a text of its own: `qualia.labels.none`, falling back to "none" (revision 4, change 4) |
| Carriers | `item` and `fluid`, each with a combine as for any quale; `gas` only when the combine carries a `min_share` (labels allow no `weighted`), since without one a stray layer would relabel or strip a whole cloud ("E") |
| `bands` | refused (unordered). Whether a single label gets a colour or a band of its own is segment 4's question; it goes in the report |

Refused when the file loads, besides the general refusals: no `labels`, more than 30, a repeat, a malformed ID, a group naming an unknown label, a group of fewer than 2, a label in two groups, an unknown setting **(choice: a group of one is refused as a likely mistake, since it changes nothing)**. Labels are added only at the end of `labels`, as `levels` steps are: a stored value is a set of positions, so removing or reordering a label changes what every stored value means. The pack maker's page says so.

**Rules over a labels quale:**

```json
{ "type": "qualia:quale_is", "quale": "mypack:vein", "has": ["iron", "blessed"] }
{ "type": "qualia:set_quale", "quale": "mypack:vein", "mode": "add", "value": "strong" }
{ "type": "qualia:set_quale", "quale": "mypack:vein", "mode": "remove", "value": ["cursed"] }
```

### C. Tests

- **JUnit:** `union` and `shared` (with a plain side at the default); a group's strongest kept under each, and on a write (`add` of `strong` to `faint`); the written form both ways (a list, one ID, `[]`, unknown and same-group refused); the cap (30 accepted, 31 refused naming it); gas refused (no `weighted`); `at_least` and `set_quale_from_score` refused when read against a declared labels quale; `has` and `exactly`; bands refused; a combine of three or more inputs where `weighted` rounds once ([1, 2, 3] at equal amounts gives 2, not the fold's 1). The existing tests move to the new signatures (`Combines`, `OptionalInt`).
- **The test world, H3**, with a labels test quale `faetouched:h3_marks` (labels `a`, `b`, `weak`, `strong`, group `[weak, strong]`, item and fluid, `{ "rule": "union", "min_share": 10 }`) in `kubejs/data`: one row for two fluids with different labels joining to both; one row for a stronger label replacing a weaker one of its group (an `add`). As built (the sixth review), that row runs the `set_quale` rule with mode `add` through `/qualia rule outcome ... read`, since `/qualia set` answers only a count, and one more row runs `/qualia set ... remove` (the only label taken off leaves a plain stack: 0), so the command's mode path is tested too.

### E. A minimum share on a combine rule

The author's call, relayed by the plan's session on 2026-12-02: a combine rule "that ignores a side below some share of the total" "sounds wise to go ahead and implement now"; and "30 is enough" for the labels cap. Why: `lowest`, `highest`, `union` and `shared` ignore amounts, so one bucket relabels or drags down a whole tank; a minimum share makes a small side not count.

**Written on the quale's combine:** `"combine": "union"` stays valid; the longer form is `{ "rule": "union", "min_share": 10 }`, the share a whole number of percent from 1 to 50. Left out: no threshold, exactly the behaviour without it. Refused when the file loads: a share of 0, above 50, or not a whole number; a share on `weighted` (it already accounts for amounts; generally, on any rule whose shape's `allowsMinShare` says no); an unknown key in the object.

**What it means,** over any number of portions (a side that stores none takes part at the default, with its amount). "Meets the share" is always `amount × 100 ≥ minShare × total` in whole numbers (`Combines.meetsShare`), never floating point; with a total of 0 (every amount 0) every side meets it, so the rule behaves as without a share.

| Rule | With `min_share` |
|---|---|
| `union` | a label is on the result when the amount carrying it meets the share |
| `shared` | a label is taken off only when the amount lacking it meets the share |
| `lowest` | the values sorted from the bottom; the answer is the lowest value at which the amount at or below it meets the share. So many small low sides that together reach the share do count, and there is always an answer (at the top value the amount at or below is the whole total) |
| `highest` | the same from the top |
| `weighted` | a share is refused |

A labels quale's groups are resolved after the rule, by landing, as before. A mod's own shape receives the share in the `Combining` it is handed and decides what it means for its own rules (`Combines` has the comparison and the two ordered rules to reuse).

**The limit, said plainly in the pack maker's page:** the threshold is judged at each merge, and the result remembers nothing. A tank filled in many small pours, each under the share of what is already there, never takes the label, even if most of what went in carried it. Solving it would mean storing more than is shown, which the first rule of every shape forbids; a pack maker designs around it (larger pours, or a lower share).

**Tests.** JUnit: each of the four rules with a side just under and exactly at the share (with a 10 % share: 9 of 100 does not count, 10 of 100 does); several small sides that together reach it (for `lowest` and for `union`); `weighted` with a share refused; a share of 0, of 51 and of 2.5 refused; gas with a share accepted and without one refused (a labels quale and a percentage quale with `lowest`). The test world, H3: one row, two fluids of the labels test quale (`faetouched:h3_marks`, given `{ "rule": "union", "min_share": 10 }`) where the smaller side (50 mB against 1000) is under the share and its label does not arrive.

### D. Choices in this section, for the plan's check

1. `Portion(int value, long amount)` and `int combine(Combining combining, List<Portion> portions)` returning a landed value (revision 4, change 1: the share travels in `Combining`); `Combines` as public helpers for ordered shapes.
2. Combine rules, tests and write modes as names (`String`), each a set the shape declares, read in data as the key or value a pack maker writes.
3. `fromNumber`/`fromScore` return `OptionalInt`; empty refuses the rule or the call.
4. `land` as a shape method with a clamping default.
5. The condition's test is its one extra key, so `has` needs no new field.
6. Adding and removing as write modes of `set_quale` (`"mode"`), not two more outcome types; the binding's `add`/`remove`; `/qualia set ... [<mode>]`.
7. Bands refused on any unordered shape, not on labels by name.
8. A group of one refused; a written value holding two labels of one group refused when it would be stored (`default`, `exactly`, `replace`, `add`) and taken as written by `remove` and `has` (revision 4, change 2).
9. The share as `Combining(String rule, int minShare)` handed to `Shape.combine`, with `allowsMinShare` on the shape (so the `weighted` refusal is the shape's answer, not a name Qualia special-cases) and `Combines.meetsShare` as the one comparison.
10. With every amount 0, a share is met by every side (the rule behaves as without one).
11. H3's labels test quale carries a 10 % share on `union`, so the "both labels arrive" row and the "under the share" row use the same quale: 500 mB against 1000 for the first (both labels arrive), 50 mB against 1000 for the second (the smaller side's label does not).

## Departures from the brief

Not choices the brief left open: each changes a test the brief's list asks for. Both were agreed by the plan's session in revision 2.

1. **"A bad one is refused with its file named"** is shown with `/qualia check <name> <json>`, which runs the loader's own function on a definition given as text, instead of a broken file in the test datapack. A broken file would load in every world the pack makes, logging an error on every launch. JUnit covers every refusal through the same function.
2. **"The definitions reach the client side of the sync"** cannot be answered on the headless dedicated server, which has no client. The row is recorded as `skipped` there by the test's own logic, and segment 5's single-player run answers it.

## Where the build differs from the sketch's signatures

Recorded at the third review (its finding 5); each is in the `api` as built and is a promise like the rest.

- `Shape.display(ResourceLocation quale, int stored)`, not `display(int stored)`: a `levels` step's and a label's text is translated per quale (`quale.<namespace>.<path>.<step>`), so the shape needs the quale's ID.
- `Quale.defaultValue()` (the sketch's `defaultStored()`), and `Quale.source()`, the file's JSON (what the sync channel sends).
- Helpers: `Carrier.byId`, `Band.byId`, `Carrier.id()`, `Band.id()`, and `BandRange.contains(int)`, `BandRange.overlaps(BandRange)`; `Combining.of(String)`, `Combining.hasShare()`, `Combining.MAX_SHARE`; `Combines`' rule-name constants, `total(List<Portion>)` and a `meetsShare(BigInteger, BigInteger, int)` overload for exact sums; `Shape.RESERVED`.
- `QualiaApi.unread` (revision 3) and `QualiaApi.write` (revision 4).

## What is left out on purpose

- **The display**: the formatter, the tooltip, Jade, bands drawn, the triangle (segment 4). `Shape.display` gives only the text of a value. One note for segment 4: a tooltip can be drawn with no level loaded (a menu), and reads take a `RuleContext`, which needs one. A read that skips the context would reverse shape 2 of the five (approved by the author with the layout), so it is not an option for segment 4 to take alone: if the client's level will not serve, it is the author's call.
- **Carry rules** and the made-notice listener (segment 4).
- **Gas values** (Effluvia, phase 3a): the carrier is checked, nothing stored.
- **Values that change over time** (item-only, phase 3b): nothing built; reads already go through the context.
- **Qualia's own Jade plugin and recipe viewer text** (segment 4).
