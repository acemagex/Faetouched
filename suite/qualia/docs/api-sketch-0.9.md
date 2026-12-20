# Qualia 0.9.0: the signatures sketch (the phase 1 review round, slice 2)

On paper only: nothing here is built. It is what slice 3 builds Qualia 0.9.0 from, and it stands alone. It builds on [Heddle's 0.6 sketch](../../heddle/docs/api-sketch-0.6.md): read that first for the author's answers (A1 "the holder keeps the remainder", A2 "server-only by default, plus the service", A3 "gas keeps its mark"), the rule on interfaces, and Heddle's new signatures. Written for backlog item B-114 from the round's ledger (`reference/research/2026-12-04-phase1-review-ledger.md`), revised to the list of changes in `reference/research/2026-12-04-phase1-review-sketch-rulings.md` (items 27 to 49).

**The rule on interfaces, for Qualia:** a mod implements `Shape` and `ShapeType` (default methods only); only Qualia implements `QualiaApi.Services` and constructs a `Quale` (0.8.2's Javadoc says so). Each section ends with **Breaks** and **Test**.

**Versions.** Qualia 0.9.0 requires Heddle 0.6 or later: `neoforge.mods.toml` asks for `heddle` `[0.6,)`, and the README says so. **Qualia's network version goes from "4" to "5"** (`FormatPayload.NETWORK_FORMAT`, with `ValuesTest.networkFormIsPinned`'s pin): a 0.8 client would misread a synced effect or carry file whose rule carries a `heddle_` key, so a 0.8 client cannot join a 0.9 server. Heddle's payload version does not move.

**Saved forms.** The one new saved form is a holder's remainder tag (section 1); no existing saved form changes. `qualia:effects` and `qualia:health` already carry their format number since 0.8.2.

## 1. H1: Qualia's merger rounds once, reads the right side, and keeps every portion's remainder

Qualia registers its merger for `qualia:values` as today and overrides Heddle 0.6's `Merger.merge(MergeContext, List<MergePortion<QualiaValues>>)`:

- **Rounds once over every portion:** each quale that differs among the portions is combined once over all of them, so blending levels 1, 2 and 3 gives 2 in any order.
- **Reads the context's side** for the definitions: `core.definitions().side(ctx.side().isClient())`, never the calling thread.
- **Reads a remainder from every portion** that carries a usable one, and returns the new remainder.
- **Treats `MergeKind.GAS` as `FLUID`** until Effluvia's mark exists (A3); the gas check at load is unchanged.

### The remainder: a bounded total over an amount

```
{format: 1, qualia: {"mypack:purity": {total: "<whole number as text>", over: <amount as a long>, shown: <stored value>}}}
```

`total` is the sum of value times amount over everything that went into the holder, scaled to the amount `over` the holder held when the tag was written; `shown` is the stored value it gave. On the next merge a portion's exact figure is `total * amount / over` at its present `amount`, rounded to nearest in `BigInteger`; a portion with no usable remainder counts as `stored * amount`. The new total is the sum of the portions' figures; the stored value is `floor(total / amount)`, landed by the shape; the new tag holds the new total, the merged amount as `over`, and the stored value as `shown`. Taking some out leaves the tag right (the figure scales with the present amount), and so does dividing a holder with a copy of the tag on each half. `total` is bounded by the largest stored value times the amount held, so it stays a few digits (section 1's tests give the figures). A tag whose total equals its shown value exactly is not written.

### How `weighted` with a remainder runs against `Shape.combine` (builder's choice)

`Shape.combine(Combining, List<Portion>)` takes whole values and returns one, so it cannot carry an exact figure. **Choice: Qualia works the weighted total out itself, and keeps a remainder only for its own built-in shapes** (`levels`, `percentage`, `number`; `labels` offers no `weighted`), whose `weighted` is `Combines.weighted` over stored values, then lands the result through `Shape.land`. For a mod's shape Qualia calls `shape.combine(...)` once over all portions, as in 0.8, and writes no remainder. *Why:* it adds no signature to `Shape`, which every mod shape implements, and a mod shape that defines its own `weighted` (it can today: `combine` is the shape's) cannot have its answer expressed as a total of value times amount anyway. **What a mod shape loses:** a holder's remainder: its blends round at every merge, as every blend did in 0.8. It keeps its own `weighted`.

### A remainder that cannot be used is ignored, never an error

Ignored, with one log line per load at most: a `shown` that differs from the portion's stored value (something else wrote the contents); a `format` that is not 1; a malformed tag; a quale that is not declared, or whose combine is not `weighted`, or whose shape is not one of Qualia's. **No equal-values shortcut** for a `weighted` quale when any portion carries a usable remainder (Heddle's walk calls the merger then; Qualia's own loop must not skip it either). **The limits:** a write that lands on the same shown value keeps a remainder that is no longer true, an error under one stored unit that does not grow; a shape whose `land` snaps values (to steps of 5, say) lets a stale remainder pass with an error up to one step, which is why mod shapes keep none.

`/qualia merge` (`QualiaCommands.java:525, 529`) passes a `MergeContext` made from the command's level.

**What slice 3 builds:** the override, the remainder's reading and writing, the command's context, the tests. **Not built:** any holder (phase 2b).

**Breaks:** none for a caller (Qualia's merger is reached only through Heddle). A merge of three portions can give a different answer than three pairwise merges did, which is the fix.

**Test (`ValuesTest`):**

- **The tank:** 1000 mB at 70, then 200 pours of 10 mB at 90, each fed back with its remainder as a holder would: stored **83** (the true mean is 83.33, floored); without remainders (the 0.5 call): **70**, the control.
- **The 64 cells:** half at 90 and half at 50, 1000 mB each, evened pairwise, both cells carrying their remainders, the result divided equally with a copy of the tag on each half, 6,000 evenings: every cell stores **70** (the true mean), in each of three seeds tried, so the sum over all cells of stored value times amount ends where it began (drift 0); the sum of the carried exact figures (each cell's `total * amount / over`) moved by **576 to 704** from start to end, against an allowance of one stored unit per cell (64 x 1000 = 64,000). Without remainders every cell ends at **65, 66 or 67** by seed, the sum of stored value times amount down by 192,000 to 320,000. The test asserts both: every cell within one stored unit of the true mean, and the drift of the carried exact figures under 64,000.
- **The saved tag's size:** 2,000 cycles of "take 1 mB out, pour 10 mB at 90" into 1000 mB at 70 end at 19,000 mB storing 89; the total is **7 digits** and the largest saved tag **83 characters**; against the true figure kept as an exact fraction, the carried figure stays within about **4** (value times mB) over the 2,000 cycles, where one stored unit is 19,000. (A first run compared it with a reference rounded down at every take-out and reported 959, most of which was the reference's own error.)
- Three portions of levels 1, 2 and 3 give 2 in each of the six orders.
- A remainder with another `shown`, a `format` of 2, and a malformed tag are each ignored (the merge answers as with none).
- A merge with a server context made on a plain test thread reads the server's set, not the client's (two `Definitions` sides holding different quales).

(The figures are from a scratch simulation of these rules in plain arithmetic, `sim-total.js`, written for this sketch; slice 3's tests run them through the real classes.)

## 2. H6: `breed` and `spawned` take a built context, and leave it alone

**Why.** `QualiaApi.breed(..., @Nullable RuleContext.Builder base)` and `spawned(...)` call `position`, `entity`, `actor` and subjects on the caller's own builder, so a caller reusing it gets a changed builder back.

```java
public static int breed(ServerLevel level, Entity parentA, Entity parentB, Entity child, @Nullable Player player,
        @Nullable RuleContext base);     // since 0.9.0: copied with base.toBuilder(); its random source is shared, as toBuilder() shares it
public static int spawned(ServerLevel level, Entity entity, String spawnType, @Nullable Player player,
        @Nullable RuleContext base);     // since 0.9.0
```

**The builder forms are removed in 0.9**, not deprecated: nothing published calls them, and keeping both would make a `null` last argument ambiguous. A context whose level is not the level given is refused with an `IllegalArgumentException`. `Services.breed` and `Services.spawned` take a `RuleContext`; the script binding (`Qualia.breed`, `Qualia.spawned`) builds a context and keeps its own options-map form.

**Breaks:** a caller passing a `RuleContext.Builder` calls `build()` first (none outside Qualia).

**Test** (a test-world row in H8, `minecraft/kubejs/server_scripts/test_world/tests/h8_qualia_entities.js`, since no plain test can make an entity): after `breed` and `spawned`, the context passed in still has no position, entity, actor or subjects; repeatability is shown with two fresh contexts made from the same seed, each given to one call, giving the same draws (one context reused would continue its random stream, since `build()` and `toBuilder()` share one source); a context of another level is refused.

## 3. H7: `Shape` lists and sums up its own values

**Why.** `Lines.shapeSummary` reads an unordered shape's `max()` as a bit mask, which is `LabelsShape`'s private form, and `ItemPropertyValues` casts to `LabelsShape`; a filter screen or a recipe viewer cannot list a levels quale's steps or a labels quale's labels through the `api`.

```java
public interface Shape {
    ...
    /**
     * Since 0.9.0: the stored values a picker offers by name, in order: a levels shape's steps, each label of a labels
     * shape (one value per label). Empty for a shape whose values are a range (a percentage, a number).
     */
    default List<Integer> namedValues() { return List.of(); }

    /**
     * Since 0.9.0: the shape in words for an info page, unstyled: its named values listed ("rough, fair, clean"), else
     * every value when it has at most eight ("0, 1, 2"), else its range ("from 0 to 100"). The default works from
     * namedValues(), min(), max() and display(), counting the values in long arithmetic so bounds billions apart give
     * a range; a shape may say it better.
     */
    default Component summary(ResourceLocation quale) { ... }
}
```

`LevelsShape` and `LabelsShape` override `namedValues()`. `Lines.shapeSummary(q)` returns `q.shape().summary(q.id())` with the line's style. **A label's item property is named from what a file writes:** `shape.written(value).getAsString()` for each of `namedValues()`, not from `display` (a component may be a translation); a name that is not a valid resource path is refused with one log line. `ItemPropertyValues` no longer casts to `LabelsShape`.

Not here (later, with the filter that needs it): a phrase for a mod shape's own test in a demand line.

**Breaks:** none (default methods on an interface mods implement).

**Test (`LinesTest`, `ShapesTest`, `ItemPropertyTest`):** `TestQualia`'s unordered shape `test:origin` (marks 0 to 2, not a bit set) sums up as "0, 1, 2" (today: "2", read as a mask); levels and labels give their named values in order; a percentage gives none and "from 0% to 100%"; the 0.8.2 wide-bounds and largest-int cases still give a range and eight values; a labels quale's item properties are named by the written labels.

## 4. H2: Qualia's reserved names

```java
public interface Shape {
    /** Qualia's own names a shape may not use for a test or a write mode (Heddle's are RuleReader.RESERVED and its prefix). */
    Set<String> RESERVED = Set.of("quale", "carrier", "mode", "value", "score", "outputs", "stored", "subject");
    /** Whether a name is taken: Heddle's (RuleReader.reserved) or Qualia's; false for null. */
    static boolean reserved(@Nullable String name) { return name != null && (RuleReader.reserved(name) || RESERVED.contains(name)); }
}
```

`QualeReader` (a shape's tests and write modes) and `QualeIs` (its one test key) use `Shape.reserved`. Since Heddle 0.6 strips its own keys before a type's `parse`, `qualia:quale_is` with one test and a `heddle_note` beside it reads without error.

**A recipe requirement (`Demand.read`) refuses a reserved name as a test:** `type`, `reason`, `subject` and any `heddle_` key are refused, as its other non-test keys are today; `stored` stays its own test. A requirement is not a Heddle rule and never passes through Heddle's reader, Heddle never adds a key to it, and every other Qualia file refuses a key it does not know.

**Breaks:** the constant `Shape.RESERVED` no longer lists `type` and `reason` (they are Heddle's now; `Shape.reserved(name)` answers for both); it now lists `subject`. A mod shape offering a test or write mode named `subject` or starting with `heddle_` is refused (none known). A recipe requirement with a `heddle_` key or `subject` is refused at load.

**Test:** `RuleReadTest`: `{"type": "qualia:quale_is", "quale": "p:purity", "at_least": 50, "heddle_note": "x"}` reads, `at_least` its one test; a shape offering a test or write mode named `subject` or `heddle_x` is refused. `RecipeDemandTest`: `{"quale": "p:purity", "heddle_note": 1, "at_least": 50}` and `{"quale": "p:purity", "subject": "x", "at_least": 50}` are refused; `stored` still reads.

## 5. H8: Qualia's types declare whether they answer on a client; what the tooltip does

- `qualia:quale` and `qualia:quale_is` declare `answersOnClient(settings)` true (Heddle 0.6's form): they read a stack's component or an entity's synced attachment and the synced definitions, which a client holds, with no draw. The three outcomes keep the default.
- **The item tooltip's `number` formulas.** `Effects.onItemModifiers` on a client computes an item file's `number` only when the rule `answersOnClient()`; otherwise it adds no modifier for that entry on the client (the server applies the real one) and logs once per file ("the formula of <file> names a type that answers only on the server, so the tooltip shows no bonus for it"), in a set emptied when the effect files' channel updates and when it is cleared.
- `effects.md` says it in a pack maker's words: a formula that names a server-only type shows no bonus line in the tooltip until Heddle's watch service exists.
- `/qualia effect check` and `/qualia effect list` say, for each item file with a `number`, whether it answers on a client, through the rule's `answersOnClient()` (no client level needed).
- **A limit to write down, not to fix in 0.9:** the server evaluates an item file's `number` with the overworld, and the client with the player's level (`Effects.java:519-525`), so a formula reading `time_of_day` or `moon_phase` can disagree in the Nether and the End. `effects.md` says so.

**Breaks:** a tooltip that showed a stand-in bonus (0) for a server-only formula now shows none, and the log says why.

**Test (`EffectReaderTest`).** Its reader today reads a `number` through a stand-in function that answers a constant (`EffectReaderTest.java:43-46`); the new case builds a second `EffectReader` whose `number` reader is a Heddle `Reader` over a `TypeLookup` holding Heddle's built-ins (`Builtins.register`) and Qualia's two read types (a test may name Heddle's internal classes: Qualia's tests compile against the Heddle project, and the build's rules read only the jars, which hold no tests; no Qualia test does it today): an item file whose `number` is `{"type": "sum", "terms": [{"type": "qualia:quale", ...}, 2]}` answers on a client; a sum naming `random` does not (`chance` is a condition and cannot be a number); one naming `loot_number` does not. The tooltip itself needs a client.

## 6. H5: the views follow the channel

`Definitions`, `Effects`' client item files and `ClientCarry` subscribe to their channel's `onClientCleared` (Heddle 0.6) and drop their view there. `ClientLook.loggedOut` (added in 0.8.2) keeps only what is no channel's: `ViewerReport.hook` and the look's own caches.

**Breaks:** none. **Test:** 0.8.2's `DefinitionsTest.leavingAWorldDropsTheClientsSet` stays as it is; plain tests that `Effects.clearClient()` and `ClientCarry.clearClient()` empty their views (and section 5's logged set).

## 7. `Services`, `install` and `Quale`'s constructors

As Heddle's (its sketch, section 6): `QualiaApi.install` checks its caller (the module is Qualia's and the package `dev.acemagex.qualia`; its one caller is `Qualia`'s constructor, `Qualia.java:165`), and refuses any other; `@ApiStatus.Internal` on `Services`, `install` and `Quale`'s three public constructors; no fourth constructor: a new field goes through one internal factory on `Quale`.

**Breaks:** none outside Qualia. **Test:** a call to `install` from a test class in another package is refused; `tools/suite.js check` passes.

## 8. What slice 3 builds, in order

1. Section 4 (reserved names), with Heddle's H2.
2. Section 3 (`namedValues`, `summary`, the two callers).
3. Section 5, with Heddle's H8.
4. Section 6, with Heddle's H5.
5. Section 1, with Heddle's H1.
6. Section 2 (the context forms, the test-world row).
7. Section 7.
8. The version: Qualia 0.9.0, Heddle `[0.6,)`, network version "5" (with both pins), its README's change list (what breaks: `Shape.RESERVED`'s contents, the builder forms of `breed` and `spawned`, a requirement's reserved keys, the network version).

Each test first.
