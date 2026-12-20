# Phase 1 review round, the signatures sketch: Claude Fable 5.2's answer (2026-12-04)

A research note, not a decision. It answers the builder's slice 2 sketch (B-114): `.tasks/B-114/suite/heddle/docs/api-sketch-0.6.md` and `.tasks/B-114/suite/qualia/docs/api-sketch-0.9.md`, read against the code in `.tasks/B-114/suite/`. Gemini's answer to the same sketch was not opened. The author's answers A1, A2 and A3 are taken as fixed.

**Marks.** **[read]** names the file; "sources jar" is NeoForge 21.1.265's, `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`. **[run]** gives the command. **[inferred]** is reasoning, not seen happening.

**What was run.** One scratch build (a copy of `suite/` with a `ServiceLoader` probe added to Heddle; `gradlew build`, exit 0) and one attempt at a bare dedicated server with it, which the tool refused because the author's game is open ("a Minecraft client seems to be running (pid 17912) ... close it first, or pass --allow-client"). The refusal stands; `--allow-client` was not passed. P6 is therefore settled from bytecode, and the run that would show it is written out for whoever has the game closed.

## The five changes that matter most

1. **The remainder belongs to each portion, not to the context** (H1). With one remainder per merge, two holders that even out (two gas cells, two vessels poured together) lose one side's exact figure at every merge, which is finding 1 again for the case A1 was asked about.
2. **The remainder as a fraction in lowest terms grows without bound** (Qualia H1). Keep a whole-number total and the amount it was taken over instead.
3. **`light` is a wrong "yes"** (H8). A client level sets its sky darkening once, when it is made; a server level every tick.
4. **A type's answer on a client depends on its settings**, so the declaration takes the settings (H8). It is a signature every type implements: change it now or never.
5. **Do not use `ServiceLoader` for `Services`** (both sketches' last section). It would work, but it makes a second object that must reach the mod's state through a static holder, which is `install` again under another name. A caller check on `install` does the job in three lines.

## Heddle 0.6

### H1, one merger call for many portions: **build with changes**

It does what the ledger row asks for sides, context and kind. It does not do what A1 asks once two holders meet.

- `MergeContext.remainder()` and `Mergers.merge(..., Map<DataComponentType<?>, Tag> holderRemainders)` carry one remainder, for "the first portion" [read, sketch lines 40-44, 95-96]. Effluvia's cells even out cell against cell: both sides are holders, both have a remainder, and the result is written back to both. The second cell's remainder has nowhere to go, so its exact figure is replaced by its rounded one at every merge. That is the drift of finding 1 at half strength, in the one engine the contract's gas rule exists for [inferred]. The Qualia sketch's own test ("sixty-four cells ... evened pairwise with their remainders until stable, all store 69 or 70") cannot be written against this signature: a pairwise merge of two cells can pass only one cell's remainder.
- The sketch names `MergeResult.Merged`; the record on the branch is `MergeResult.Joined` (`api/MergeResult.java:11`) [read]. `Merged.Value` is `record Value<T>(T value)` (`api/Merged.java:28`) [read]; adding a component changes its canonical constructor and its record pattern, so any `case Merged.Value<T>(var v)` stops compiling. Keep the one-argument constructor, as the sketch says, and grep Heddle's and Qualia's own code for a record pattern before the change.
- "The 0.5 methods ... call `merge(ctx, portions)` with a context made from the server" [read, sketch line 85]: a call on a client would then read the server's side in single-player and have no server at all on a joined client. Make the 0.5 forms take the side as they do today (the thread's), say so, and deprecate them.

Changes asked for:

1. `public record MergePortion<T>(@Nullable T value, long amount, @Nullable Tag remainder)`, with a two-argument constructor for a portion that has none. Drop `MergeContext.withRemainder` and `MergeContext.remainder()`.
2. `MergeResult merge(DataComponentMap prototype, MergeContext ctx, List<HeldPortion> portions);` with `public record HeldPortion(DataComponentPatch patch, long amount, Map<DataComponentType<?>, Tag> remainders)`. Heddle hands each merger its own component's value and remainder per portion. `MergeResult.Joined` gains `Map<DataComponentType<?>, Tag> remainders()`.
3. Say in `Merger`'s Javadoc what a holder does when it divides its contents between two holders: each keeps a copy of the remainder (see Qualia H1, change 2, for why a copy is enough).
4. Fix the name `MergeResult.Merged` to `Joined` in the sketch.

**Later mods.** Hand and Hearth's vessel: `mergers.merge(prototype, MergeContext.of(level, MergeKind.FLUID), List.of(held, pourA, pourB))`, held carrying the vessel's remainders: fits. Effluvia: two `HeldPortion`s each with its cell's remainders: fits only with change 1. The Create compatibility mod merging in a tank that is not the suite's: `mergeFluids(a, b)`, no remainder, the rounded answer, which is what A1 says of anything that is not a holder.

**Test.** The three Heddle tests are tests that would fail. Add: two portions each with a remainder reach the merger with both.

### H2, setting names Heddle owns: **build as sketched**

`Reader.java:153` takes off `subject` only, and `:73` reads `reason` from the settings it then hands on [read], as the sketch says. `"reason"` is read as a setting nowhere else in either mod's main code [run: `grep -rn '"reason"'` over both `src/main/java` trees: only `Shape.RESERVED`, `Demand.NOT_TESTS` and `QualeIs.OWN`, each of which lists it to skip it], so the confirmation the sketch defers to slice 3 is done. One addition: `Demand.read` is not a Heddle rule and never passes through Heddle's reader, so it must skip reserved keys itself; the sketch's test covers it, the text does not say it.

### H5, a channel tells its subscribers when it is cleared: **build as sketched**

Nothing to add. Say in the Javadoc that "cleared" is also the state before the first value arrives, so a subscriber builds nothing until `onClientUpdate`.

### H8, every type says whether it can answer on a client: **build with changes**

It keeps A2's default. Two faults.

**A wrong "yes": `light`.** `light` with no `kind`, or `combined`, calls `level.getMaxLocalRawBrightness(p)` (`rule/WorldRules.java:79`) [read], which subtracts the level's `skyDarken`. `Level.updateSkyBrightness()` is the only writer of that field (`Level.java:816-821`) [read, sources jar]. `ServerLevel` calls it in its constructor and in every tick (`ServerLevel.java:267, 358`); `ClientLevel` calls it once, in its constructor (`ClientLevel.java:201`), and nowhere in its tick [run: grep of the three classes for `updateSkyBrightness`]. So a client's combined light at night or in rain is whatever it was when the player entered the dimension. `sky` and `block` read stored light, which is sent with chunks, and are right.

**The rest of the list, read on the branch and against the sources jar:**

| Type | Reads | On a client |
|---|---|---|
| `all`, `any`, `not`, `compare`, `if`, constants, `sum`, `product`, `clamp`, `curve`, `min`, `max`, `difference`, `quotient`, `round`, `score` | the context and nested rules | yes [read, sketch's list; `score` is a field of the context] |
| `time_of_day`, `moon_phase` | `level.getDayTime()`, `getMoonPhase()` (`WorldRules.java:44,46`) | yes: a client advances day time each tick and is corrected by the server's time packet (`ClientLevel.java:247-250`) [read]; it can differ by a tick or two between packets |
| `health` | `getHealth()`, `getMaxHealth()` (`WorldRules.java:99-101`) | yes: health is synced entity data and maximum health a synced attribute [inferred from vanilla; not reread] |
| `fluid_is` | the context's fluid | yes |
| `light` `sky`, `block` | stored light | yes |
| `light` `combined` (the default) | stored light less `skyDarken` | **no**, above |
| `qualia:quale`, `qualia:quale_is` | a stack's component, an entity's synced attachment, the synced definitions | yes [read in the first pass: `Qualia.java:108-109`, `QualiaCore.set(ctx)`] |

**The declaration is per type, and the answer is per rule.** `light` is the proof inside Heddle itself; Stint's `stint:target_number` with a `name`, and any type with a "which" setting, will be the same. A boolean on the type forces such a type to say no for all its rules.

Changes asked for:

1. On the three `*Type` interfaces, in place of `answersOnClient()`:
   `default boolean answersOnClient(JsonObject settings) { return false; }`
   called by Heddle after a successful `parse`, with the same settings.
2. `light`: either declare `!"combined"` (the default kind then answers no on a client), or compute the darkening from the level's own time and weather when `level.isClientSide()` and pass it to `getMaxLocalRawBrightness(p, darken)`. The second is four lines and makes the yes true; it needs a client to prove, so the first is the safe one for 0.6.
3. Drop `{client: true}` for script types (P5).
4. State the rule P4 arrives at in `rules.md`.

**Test.** The sketch's test would fail if the default flipped. It cannot see a wrong "yes": add a plain test per built-in that declares yes, asserting what it reads for the settings that matter (`light` with `kind: combined` answers no).

### H9, the watch service: **do not build now, and do not print the api as a promise**

P7 below. The sketch's recommendation to wait for Knack is right; the api as written does not serve the one caller the sketch names today.

### `Services` and `install`: **build with changes** (no `ServiceLoader`)

P6 below for what was shown. The reason against it is in the design, not the class loading: `ServiceLoader` makes a new object of the provider class. Heddle's `Services` is an inner class of the `@Mod` instance and reads its `lookup`, `mergers` and `medium` (`Heddle.java:158-187` on `main`) [read]. A provider made by the loader has none of those, so it must find them in a static holder the constructor fills, and must answer "not loaded yet" when asked first: that is `install`, moved to an internal class, plus a second object. And `Services` stays public either way, as the sketch says, so the binary-stability point is not touched.

Change asked for, in place of the sketch's section 6:

```java
public static synchronized void install(final Services impl) {
    final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
    if (caller.getModule() != HeddleApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.heddle")) {
        throw new IllegalStateException("HeddleApi.install is Heddle's own");
    }
    ...as today
}
```

Under NeoForge each mod jar is its own module (P6), so the module test is exact in the game; the package test covers a plain test run, where everything is the unnamed module (the tests install from `dev.acemagex.heddle` test classes today, or move to that package). Add `@ApiStatus.Internal` to `Services` and `install`: it is on the compile class path [run: the scratch build compiled an interface carrying it].

## Qualia 0.9

### H1, Qualia's merger: **build with changes**

Rounding once and reading `ctx.side()` are right. The remainder's form is not.

- **It grows without bound.** `{n, d}` is the exact mean in lowest terms. A weighted mean of `n/d` over amount `a` with a whole value over amount `b` has denominator `d * (a + b)` before reduction; nothing bounds it, since each pour brings new factors. A tank fed 10 mB at a time for an hour holds a denominator of thousands of digits, and a gas cell that evens out every tick never stops [inferred from the arithmetic; not run]. The tag is saved with the holder.
- **It is ignored on the side that is not first** (Heddle H1 above).
- **The stale test misses a write that lands on the same shown value** (P2).

Change asked for: the remainder for a `weighted` quale is `{format: 1, qualia: {"<id>": {total: "<whole number as text>", over: <amount as a long>, shown: <stored value>}}}`: `total` is the sum of value times amount over everything that went in, scaled to the amount `over` that was there when it was written. On the next merge a portion's exact figure is `total * amount / over` (its present amount; a division rounded to nearest, in `BigInteger`), which is right after some was taken out and right for both halves of a divided holder holding a copy. The new total is the sum of the portions' figures; the stored value is `floor(total / amount)`, landed by the shape. `total` is bounded by the largest stored value times the amount held, so it stays a few dozen digits at most. The one rounding left is to nearest and is at most half of one unit of value-times-amount per event, so it does not drift [inferred].

**Test.** The tank test is a test that would fail (70 without the remainder, 83 with). The cell test as written cannot be built; with the changes above it can, and should also assert that the sum over all cells of value times amount moves by less than one stored unit per cell from start to end, which is the promise. Add: a remainder whose `shown` differs is ignored; a remainder written by a newer `format` is ignored, not an error.

### H6, `breed` and `spawned`: **build with changes**

The new forms are right. The deprecated builder forms are not needed: nothing outside this repository calls them, no version has been published, and the suite's own callers are the script binding and the commands [inferred from the first pass's read of `QualiaApi`]. Remove the builder forms in 0.9 and say so in the change list; two forms kept for a release nobody has is two signatures to test. If they are kept, `base.build()` can throw for a builder holding an own block and no position (`RuleContext.java:379` on `main`) [read], which the 0.4 forms never did.

### H7, `Shape` lists and sums up its values: **build with changes**

`namedValues()` and `summary()` as default methods are right, and the wide-bounds case must use `long` arithmetic in the default. One error: "A label's item property is still named by the label (`display` gives the text)" [read, sketch line 75]. `display` gives a `Component`, which may be a translation; a property's ID must come from what a file writes. Use `Shape.written(int)`, which the read-only script object already calls (`compat/kubejs/QualiaReadScript.java:113` on `main`) [read].

Change asked for: in `ItemPropertyValues`, a label's property name is `shape.written(value).getAsString()` for each of `namedValues()`, refused with one log line if it is not a valid path.

### H2 (Qualia's half), H5 (Qualia's half): **build as sketched**

`Shape.RESERVED` loses `type` and `reason` to Heddle's list; a mod shape that read the constant sees a shorter set, which `Shape.reserved(name)` replaces. Say so in the change list.

### H8 (Qualia's half): **build as sketched**, on Heddle's changed signature

"Adds no modifier for that entry on the client" is right and should be said in `effects.md` in the pack maker's words: a formula that names a server-only type shows no bonus line in the tooltip until the watch service exists.

### `Services` and `install`: **build with changes**, as Heddle's

The caller check on `QualiaApi.install`; `@ApiStatus.Internal` on `Services`, `install` and `Quale`'s three constructors.

## P1 to P8

**P1, amounts.** `long` in both today: `Merger.java:24`, `merge(@Nullable T a, long amountA, @Nullable T b, long amountB)`; `Mergers.java:31`, `merge(DataComponentMap prototype, DataComponentPatch a, long amountA, DataComponentPatch b, long amountB)` [read, the branch]. The sketch states them rightly and changes nothing. The new forms take `long`, as sketched.

**P2, the remainder when the contents change behind the merger's back.** The `shown` test catches a write to another value and misses four things. A write that lands on the same shown value keeps a remainder that is no longer true; the error is under one stored unit and does not grow, so it can be left and documented. A holder drained and refilled is the holder's to handle: it must drop its remainders when it empties or when anything but a merge sets its contents, and the Javadoc must say so. Two holders merged, each with a remainder: missed outright; it needs a remainder per portion (Heddle H1, change 1). A stack taken from one holder and poured into another carries the rounded value by A1 and needs nothing. So "the first portion is the holder's own" is not enough: every portion may carry one.

**P3, the types declared to answer on a client.** All right but one, in the table under Heddle H8: `light` with the default kind is wrong on a client, because `ClientLevel` never updates `skyDarken` after its constructor. `health`'s sync was not reread in the sources and is marked inferred; `score` is a field of the context and reads nothing from the level.

**P4, a rule a mod wrote itself.** Recording what a `parse` reads through the reader it was handed is enough for a type that nests rules the ordinary way, and it is recomputed at each re-parse, which the sketch has. It cannot see a type that keeps JSON and reads it later through `HeddleApi.rules()`, or builds a rule in code. That cannot be closed by Heddle; close it by rule: a type's declaration is its author's promise for everything its rule evaluates, and a type that evaluates rules it did not read through the handed reader must AND their `answersOn` into its own or declare no. With `answersOnClient(JsonObject settings)` the type has what it needs to do so. One more case the sketch does not name: a rule a mod makes outside any type (a lambda implementing `Condition`) keeps the interface's default, server-only, which is the right default.

**P5, script types.** Nothing is lost, and something is gained. A client joined to a dedicated server runs no server scripts, so a script type declared `{client: true}` could answer on a client only in single-player. That is the split between single-player and a server that finding 2 was raised to end. Leave script types server-only and drop the option; the Rhino question then needs no answer.

**P6, `ServiceLoader` under NeoForge.** Shown from bytecode, not from a run. NeoForge's jar handler gives a mod jar with no `module-info` an automatic module descriptor and adds a `provides` for each service file it finds: `SimpleJarMetadata` calls `ModuleDescriptor.newAutomaticModule`, then `Builder.packages`, then `Builder.provides(String, List)` [run: `javap -c -p` on `cpw.mods.jarhandling.impl.SimpleJarMetadata` in `securejarhandler-2.1.10.jar`]. By the JDK's rules an automatic module may use any service, and `ServiceLoader` finds providers of the modules in a layer [inferred from the JDK's documented behaviour]. So `ServiceLoader.load(HeddleApi.class.getModule().getLayer(), HeddleApi.Services.class)`, or `ServiceLoader.load(HeddleApi.Services.class, HeddleApi.class.getClassLoader())`, should find it on a server and a client alike. The one-argument `ServiceLoader.load(Services.class)` uses the calling thread's context class loader and should not be relied on: "first use" can come from any thread. `@ApiStatus.Internal` is on the compile class path [run: the scratch build]. **Not run:** the probe in the game. The scratch jar logs one line, `SVCPROBE module=... automatic=... | tccl: ... | loader: ... | layer: ... | tccl on the common pool: ... | loader on the common pool: ...`; to rebuild it, add to Heddle an `api` interface, an internal class with a public no-argument constructor implementing it, the `META-INF/services` file, and that log line in the constructor, then `node tools/headless-test.js run --pack <root> --mods <root>/minecraft/mods --bare --extra-mod <the jar>` with the game closed. The smallest safe alternative, and this note's recommendation whatever the probe says, is the caller check on `install` above.

**P7, the watch service now or with Knack.** With Knack. Nothing in H8 is harder to change later for leaving H9 unbuilt: `RuleWatches` is new, Heddle-implemented, and reached through a new `HeddleApi` method. But do not publish the sketched api as settled, for one reason of substance: every `watch` is started by the server for a player and a key. Knack's "why is this step closed" and Stint's station HUD fit that, since the server knows what the player is doing. Qualia's tooltip does not: the client hovers a stack the server knows nothing about, so the tooltip needs a request from the client ("watch this for me"), which the api lacks, and a key per hovered stack, which a `ResourceLocation` is a poor fit for. So the sketch's sentence "the tooltip asks it for the server's figure instead" names a caller the api cannot serve. Keep H9 as a sketch, and write its first real form with Knack's screen in hand.

**P8, the network version.** With H9 unbuilt, 0.6 and 0.9 change nothing on the wire: H1's context and remainders never leave the server, H2 and H8 change how a rule is read, H5 is a local callback. Neither payload version moves, and the Qualia sketch's last line says so rightly. One new saved form arrives with H1: a holder's remainder tag. No holder exists yet, but the tag's form is fixed the day Qualia's merger writes one, so it carries `format: 1` from the start (the sketch has that) and the reader must treat a newer format as "no remainder".

## What the sketch should have covered and did not

- **Finding 4 of the first pass** (the two attachments saved with no format number) is a stored form and belongs to 0.9 if it was not in slice 1; the sketch does not say which slice has it.
- **Who may register a merger for a component type.** The engine analyst's item: first come, the second throws, and any mod may claim vanilla's or another mod's type. H1 opens `Merger`; say in the same release whether the registering mod must own the component's namespace.
- **A4 by default.** The sketch rightly leaves unknown keys to the author. `answersOnClient(JsonObject settings)` and a later `unread(settings, readKeys)` would both want to know which keys a type read; nothing need be built, but slice 3 should not hand types a view of the settings that makes that impossible later (a plain copy is fine).
