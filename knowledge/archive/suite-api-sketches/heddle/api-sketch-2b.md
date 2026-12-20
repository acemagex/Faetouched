# Heddle 0.3.0: script-registered types and the medium interface, on paper

Backlog B-096 (phase 1, segment 2b). The sketch the brief asks for before any implementation, beside 2a's design record ([api-sketch.md](api-sketch.md)), whose shapes it keeps: nothing in 0.2.0's `api` changes, and everything below is added. Nothing here is built yet. Once agreed, the pack maker's and the mod author's pages in this folder are written from it, and this page becomes the record of 2b's choices.

Sources: the brief (`.claude/handoffs/2026-12-01-phase1-heddle-scripts-medium-brief.md`); [Heddle's contract](../../../knowledge/apis/suite-heddle.md), "Shared services" (the medium row and its two additions) and the open question on the script gas engine; the gameplan's "Five shapes fixed in phase 1", "Gas sites and chunk loading" and the author's answer on packs without KubeJS. KubeJS was read in the source clone `reference/source/kubejs` (commit `2461c98`, branch `2101`; its match to the installed `2101.7.2-build.381` is marked **uncertain** in `reference/sources.json`, so every claim below is rechecked against the installed jar with `tools/jar.js` before it is built on): `KubeJSPlugin` (`registerEvents`, `afterScriptsLoaded`), `EventGroup.server`, `EventHandler.post`, `ScriptManager.reload` (calls every plugin's `afterScriptsLoaded` after the scripts ran), `ServerScriptManager` (made and loaded inside `createPackResources` at startup), `ReloadableServerResourcesMixin` (`/reload` reloads the server scripts at the head of `loadResources`, on the server thread), `KubeJSCommands.reloadServer` (`/kubejs reload server-scripts` calls the same `reload()`), `KubeJSPlugins.loadFromFile` (a mod's `kubejs.plugins.txt`, each line a class and the mod IDs it needs). Rhino (`reference/source/rhino`): `Context.createInterfaceAdapter` and the functional-interface branch of its conversion, which turn a script function into a Java functional interface.

**Status.** Agreed by the plan's session (f6861012) on 2026-12-02, all sixteen choices as written, with six points folded in below (revision 2): (1) installing from another thread, shown safe ("Threads"); (2) the gas adapter's guard safe in the gas tests' stub; (3) the reload rows as a test of their own, with no change to the test world's runner; (4) the cost of compiling against the pack's jars, written into the README; (5) an outcome that throws leaves the outputs partly changed; (6) `shouldTickBlocksAt` checked, and a condition's error line saying "return true or false". The first review's seven corrections are folded in too (the command is `server-scripts`; `/reload` loads the scripts twice; `score()` is an `OptionalDouble`; settings drop `type` as well as `reason`; the two refusal rows merged; the build's cost; one file, not two).

**Marks.** A line ending **(choice)** is a decision the contract or the brief left open; each is listed again under "Choices" at the end.

## The shape in one paragraph

A KubeJS plugin inside Heddle, in one package that only KubeJS ever loads, adds a server event group, `HeddleEvents`, with two events: `registerTypes` (conditions, quantities, outcomes as script functions) and `medium` (a script engine answering the medium interface). Each time KubeJS finishes loading server scripts (at startup, on `/reload`, on `/kubejs reload server-scripts`), the plugin posts both events and hands what the scripts gave to Heddle's core: the types as a new `kubejs` source on the lookup, replaced whole (2a's `TypeLookup.putSource`), and the engine into the medium's script slot, replaced whole. Rules already read from data heal by late binding. The medium interface is a small service in the `api`: a suite mod emits a fluid stack at a cell and gets an `Emission` back (accepted, of which vented); it reads a cell as a `MediumReading` (the stacks there, and whether their data was stored or is the default); and it asks whether anything simulates there. One engine answers: a Java engine registered in `RegisterHeddleEvent` (Effluvia, phase 3a) wins over a script engine (the pack's gas scripts, until then); with none, everything emitted is accepted and vented.

## 1. Script-registered types

### What a pack's script writes

```js
// kubejs/server_scripts/whatever.js; reloaded with /reload and /kubejs reload server-scripts
HeddleEvents.registerTypes(event => {
  // a condition: (context, settings) => true or false
  event.condition('mypack:roofed', (ctx, settings) => {
    var pos = ctx.position().orElse(null)
    return pos != null && !ctx.level().canSeeSky(pos.above())
  })
  // a quantity: (context, settings) => a number
  event.quantity('mypack:depth', (ctx, settings) => ctx.position().map(p => 64 - p.y).orElse(0))
  // an outcome: (context, outputs, settings) => nothing; changes the outputs in place (never adds or removes one)
  event.outcome('mypack:double', (ctx, outputs, settings) => {
    var items = outputs.items()
    for (var i = 0; i < items.size(); i++) items.set(i, items.get(i).copyWithCount(items.get(i).count * 2))
  })
})
```

and data then writes `{ "type": "mypack:roofed", "reason": "mypack.needs_a_roof" }` exactly as for a Java type.

### The surface

| Member | Script signature | Promise |
|---|---|---|
| `HeddleEvents.registerTypes(handler)` | a server event, posted once per load of the server scripts | The only place script types are registered. Types from the last load replace all types from the one before, whole: a type the new scripts no longer register is gone (rules naming it answer as stand-ins again) |
| `event.condition(id, fn)` | `fn(ctx, settings)` returns `true` or `false` | `false` is a no, with the rule's own `reason` when it has one (2a's generic `reason` handling, unchanged), else `heddle.script.no` naming the type |
| `event.quantity(id, fn)` | `fn(ctx, settings)` returns a number | A finite number is the answer |
| `event.outcome(id, fn)` | `fn(ctx, outputs, settings)`; its return is ignored | Runs only on the logical server, as every outcome does (2a's runner) |

- **`id`** is a string `namespace:path` (or a `ResourceLocation`). A malformed ID is refused with one error line naming it; the rest of the event goes on.
- **`ctx`** is Heddle's `RuleContext` itself (`ctx.level()`, `ctx.position()`, `ctx.item()`... each optional field a Java `Optional`, so `.orElse(null)`, `.map(...)`, `.isPresent()`; `ctx.score()` is an `OptionalDouble`, so `.orElse(0)` and `.isPresent()`, no `.map`). **`outputs`** is the same `Outputs` a Java outcome gets, with its lists fixed in size.
- **`settings`** is the rule's JSON object turned once, at read time, into plain Java values a script reads with dots: a `Map` for an object, a `List` for an array, a `Double` for a number, `String`, `Boolean`, `null`. It is unmodifiable, and it holds neither `type` nor `reason`, which are Heddle's own keys (a Java type's `parse` is handed the whole object, both keys included; a script has no use for them, and Heddle applies `reason` itself) **(choice: the script reads `settings.min`, never Gson's `getAsDouble()`)**.
- A script type takes any settings: Heddle cannot check them at read time, so a script type never makes a read fail. The function itself reads what it needs **(choice; a settings check can be added later as an optional third argument, which is additive)**.

**When the function goes wrong** (the brief: never break the caller). Heddle calls it inside a guard:

| What happens | The answer | The log |
|---|---|---|
| it throws (any `Throwable` but a `VirtualMachineError`; a script error arrives as Rhino's `RhinoException`) | the stand-in: a condition says no (reason `heddle.script.failed` with the type), a quantity is 0, an outcome stops where it was: **the outputs keep whatever it changed before it threw** (no roll-back; the pack maker's page says so) | one ERROR line naming the kind, the type and the error |
| a condition returns anything but a boolean (Rhino gives a `Boolean`; `undefined`, a number, a string are wrong) | no, reason `heddle.script.failed` | one ERROR line naming the type and what came back, and saying "return true or false" (with a note that `a && b` in JavaScript is not a boolean) |
| a quantity returns anything but a finite number (`NaN`, infinity, a string, `undefined`) | 0 | the same |

One line per type, kind and load of the scripts, so a function that throws every tick does not flood the log **(choice)**; `/heddle eval` answers `no: The script type <id> failed (see the log)` (or 0), and the log holds the error from the first failure of that load. A rule carrying its own `reason` shows that reason instead, as it does for an unknown type in 0.2.0 (the rule's reason replaces every no's); the log still holds the failure (revision 3, at the review of `127aec6`). (Revision 2: the sketch first promised that `eval` prints the error of its own call; that would need a channel from the guard to the command that nothing else uses, so the log line stands for it.)

### The namespace rule

A script type's ID may use any namespace **except `minecraft`, and the ID of any loaded mod** (`heddle`, `kubejs`, `qualia`, `effluvia` once installed...): those belong to Java code. A refused ID gets one WARN line ("script condition type qualia:x refused: qualia is a loaded mod's ID, and a script uses a namespace of its own", or "... is Minecraft's") and is left out; the rest load **(choice)**. 2a's rule that a later source can never take an ID the Java source holds stays as a second guard, though in the game the namespace rule already catches every such ID first, since a Java type's ID is always in its mod's namespace (2a's choice 12). Why a whole namespace and not only the IDs Java registered: a mod that adds its first type in an update would otherwise break, or silently be shadowed by, a pack script that had used its namespace. The pack's scripts use the pack's own namespace (`faetouched:` here, which is no mod's ID: the pack's own mod is `faetouched_fixes`).

### How the second source is built and replaced

All of this is Heddle's core, in an internal package with no KubeJS type in it (`dev.acemagex.heddle.script`), so plain Java tests cover it:

- `ScriptTypes` (internal) collects one load's registrations: for each, the kind, the ID and the function, behind three internal functional interfaces (`ScriptFunctions.Condition`, `.Quantity`, `.Outcome`, each returning `Object`: Rhino turns a script function into any Java functional interface). It checks the namespace rule and wraps each function as a `ConditionType`, `QuantityType` or `OutcomeType` whose `parse` turns the settings into plain Java values and keeps them, and whose rule calls the function inside the guard above.
- `ScriptHost.install(ScriptTypes)` calls `putSource(new TypeSource("kubejs", ...))`: the old `kubejs` source goes whole, `generation` goes up once, and every bound rule naming a script type resolves again at its next evaluation, now holding the new function. A load that registers nothing still installs an empty `kubejs` source, so types a script stopped registering are gone.
- When the server stops, the `kubejs` source is removed (`removeSource`), so in single-player no function of a closed world's scripts outlives it **(choice)**.

**At which point of each reload route.** KubeJS calls every plugin's `afterScriptsLoaded(ScriptManager)` at the end of `ScriptManager.reload()`, after the scripts ran; Heddle's plugin acts there when the manager's `scriptType` is `SERVER`. That one hook covers all three routes, because each calls `reload()`:

| Route | Where KubeJS reloads the server scripts | Thread |
|---|---|---|
| Startup (a dedicated server; each world opened in single-player) | `ServerScriptManager.createPackResources`, while the data packs are listed, before data is read; creating a world loads them twice (`.claude/rules/kubejs.md`) | the server's (or the client's, for the integrated server's first load) |
| `/reload` | **twice** (the reviewer's read of the installed jar): `MinecraftServerMixin.kjs$modifyResourceReload` calls `createPackResources`, which makes a new manager and loads its scripts; then `ReloadableServerResourcesMixin` calls `reloadAndCapture` on the old manager at the head of `loadResources`. Both before the new data is read | the server's |
| `/kubejs reload server-scripts` | `KubeJSCommands.reloadServer`; data is not read again | the server's |

So on startup and `/reload` the types arrive before data is read (rules read with them resolved at once), and on a script-only reload after it (rules heal at their next evaluation). Late binding makes both the same, which is what 2a built it for. Where a route loads the scripts twice, each load replaces the source whole and the last one wins; nothing counts loads, and a test must not either.

**Threads** (the plan's session's point 1). A load may be handed over from a thread that is not the server's (the integrated server's first load, above), while rules may be evaluated on the server thread. The install is not moved: it is safe as it stands. `TypeLookup.putSource` runs under the lookup's lock, writes the new map of later sources (a `volatile` field holding an unmodifiable map of immutable `TypeSource`s) and only then raises `generation` (also `volatile`). A bound rule reads `generation` first and the sources second, so by the Java memory model a rule that sees the new generation sees the new sources; one that still sees the old generation keeps its old function and resolves again at its next evaluation. The medium's script slot is one `volatile` reference to an immutable slot, written under the service's lock. `ScriptHostTest` runs 400 loads on one thread while another evaluates the same rule 200,000 times: every answer comes from one load or the other, and after the last load the rule answers with it.

### KubeJS optional, in the build and at load

- **At load.** Everything that names a KubeJS or Rhino type is in one package, `dev.acemagex.heddle.compat.kubejs`: the plugin class (`HeddleKubePlugin implements KubeJSPlugin`), the event group, and the two event classes (`RegisterTypesKubeEvent`, `MediumKubeEvent`, each `implements KubeEvent`, each a thin wrapper over the core's `ScriptTypes` and `ScriptMedium` builders). Nothing outside that package names a class in it. The only way in is the resource `kubejs.plugins.txt`, one line: `dev.acemagex.heddle.compat.kubejs.HeddleKubePlugin kubejs`. KubeJS reads that file only when KubeJS is loaded (`KubeJSPlugins.loadMod`), and the line also names `kubejs` as required. Without KubeJS no file is read, no class of the package is loaded, and Heddle runs as 0.2.0 does, with an empty `kubejs` slot that no one fills.
- **`neoforge.mods.toml`** declares `kubejs` as `type="optional"`, `versionRange="[2101.7,)"`, `side="BOTH"`, `ordering="NONE"` **(choice: the range starts at the KubeJS 7 line the plugin is written against; a later breaking KubeJS would need a new range)**.
- **The compile-time dependency.** `compileOnly` on the installed jars, never shipped in Heddle's jar: KubeJS (`kubejs-neoforge-2101.7.2-build.381.jar`) and Rhino (`rhino-2101.2.8-build.91.jar`), read from the main folder's `minecraft/mods/`. `tools/suite.js` finds them by mod ID through `reference/modlist.csv` and passes their paths as Gradle properties (`-PkubejsJar=... -PrhinoJar=...`), as it already finds the JDK; a task folder has no jars, so they always come from the main folder. With a property missing the build stops with a message naming the file it looked for **(choice: the exact installed jars rather than a Maven repository, so what Heddle compiles against is what the pack runs, and no download)**. The Java tests get the same classpath (2a's `testCompileClasspath.extendsFrom compileClasspath`), but test only the core's `script` package, which names no KubeJS type. **The cost** (the reviewer and the plan's session's point 4): a plain `gradlew build` without the properties fails, so `suite/README.md`'s "a plain gradlew build in this folder works too" is changed, and nobody without this pack's mods folder can build Heddle. That is a known limit against "fit to publish", written into the README with what replaces it before a release: a Maven coordinate for KubeJS and Rhino at the same versions (KubeJS's own repository), so the build needs no pack.
- **`tools/suite.js check`.** Heddle's entry gets `optional: { kubejs: ['dev/latvian/mods/kubejs/', 'dev/latvian/mods/rhino/'] }` (Rhino comes with KubeJS, which requires it, so its classes are listed under KubeJS rather than declared as a second optional mod). And a new rule beside rule 4, so "no class naming a KubeJS type is loaded without KubeJS" is enforced on the built classes, not only promised: **a class that names an optional mod's classes must sit under `dev/acemagex/<mod id>/compat/<that mod's id>/`, and no class outside that package may name a class inside it.** Two new mutants prove it bites (a KubeJS class named from `rule/`; a class of `rule/` naming the plugin class), and `tools/test-suite.js` gets the byte-level cases. Rule 4's text in `suite/README.md` grows by that sentence.
- **The direct proof** stays `node tools/suite.js server --bare` (NeoForge, Heddle, Qualia; no KubeJS): the mod list is exactly those, and the server starts. Then `server` beside the pack's mods (KubeJS present) for the other side.

## 2. The medium interface

### Every public type it adds to `dev.acemagex.heddle.api`

| Type | Signature | Promise |
|---|---|---|
| `Medium` | `interface`; `Emission emit(ServerLevel level, BlockPos cell, FluidStack stack, IFluidHandler.FluidAction action)`; `MediumReading read(ServerLevel level, BlockPos cell)`; `boolean simulating(ServerLevel level, BlockPos cell)`; `Optional<ResourceLocation> engine()` | The service a suite mod calls, from `HeddleApi.medium()`. It never throws for an engine's fault (below). Callable only on the server thread: a call from another thread throws `IllegalStateException`, before any engine is asked **(choice: a script engine must never run off the server thread, and no gas engine is thread-safe)** |
| `MediumEngine` | `interface`; the same three methods (`emit`, `read`, `simulating`) | What an engine implements. Heddle hands it a copy of the stack (so it cannot change the emitter's) and an amount above 0 (an empty stack gets `Emission.NONE` without asking it). With `SIMULATE` it must change nothing |
| `Emission` | `record Emission(int accepted, int vented)`; `static Emission NONE`; `static Emission ventedAll(int amount)`; `static Emission stored(int amount)` | `accepted` is how much the medium took (the emitter removes that much; the rest stays with it); `vented` is the part of `accepted` that was lost rather than stored. The constructor refuses `0 <= vented <= accepted` broken. Heddle also refuses an engine's reply with `accepted` above the amount offered |
| `MediumReading` | `record MediumReading(List<FluidStack> contents, boolean stored)`; `static MediumReading EMPTY` | What is at the cell, as stacks (an unmodifiable copy; empty for nothing). `stored` says whether each stack's data components are what the engine stored, or only the defaults: until the gas engine is ported it stores no qualia, so the script engine always answers `false` |

And two additions to 2a's types, both additive:

| Member | What it is |
|---|---|
| `HeddleApi.medium()` | the `Medium` service; never null, answering "vented" when no engine is present. `HeddleApi.Services` gains `medium()` (Heddle implements `Services`, so nobody else breaks) |
| `RegisterHeddleEvent.mediumEngine(ResourceLocation id, MediumEngine engine)` | registers the Java engine. Its ID must be in the registering mod's namespace, as a type's is; a second Java engine from any mod throws ("one engine answers at a time"). `RegisterHeddleEvent.Registrar` gains the same method |

**What the service promises around the engine** (all of it Heddle's code, tested in plain Java):

- **No engine:** `emit` answers `Emission.ventedAll(amount)` ("all of it, vented"; with `SIMULATE` the same), `read` answers `MediumReading.EMPTY`, `simulating` answers `false`.
- **One engine at a time.** A Java engine, once registered, answers for the whole run. A script engine fills the script slot; when a Java engine is present a script engine is refused with one WARN line naming both, and the Java one answers **(choice: as a Java ID wins over a script type)**. Within one load of the scripts a second script engine is refused the same way. The port of 3a is then: Effluvia registers its engine, and the pack's gas scripts are taken out; nothing else changes.
- **When the engine goes wrong** (it throws, or replies out of bounds: `accepted` above the amount offered, a negative number, a `null`): `emit` answers `Emission.NONE` (the emitter keeps everything: nothing is lost by an engine's fault) **(choice: rather than "vented")**, `read` answers `EMPTY`, `simulating` answers `false`; one ERROR line per engine, method and load of the scripts.
- **What "simulating" means** (the contract's addition, decided by the engine): "a process coupled to the medium at this cell should run live, because the medium here is being stepped now". The script gas engine steps cells in every loaded, ticking chunk, so it answers `level.shouldTickBlocksAt(cell)`. Effluvia will answer from its own state (and its chunk holds). No engine: `false`, so a gas-coupled process settles on load, as the gameplan's "settled (no gas engine present)" mode says.
- **Granularity is the engine's.** The gas engine works in 125 mB layers, so offering 100 mB gets `accepted` 0, and 300 mB gets 250. An emitter keeps what was not accepted and offers it again later.
- **Stack data passes through.** Heddle never reads a stack's components; an engine that stores qualia keeps them (Effluvia, after the port), one that does not drops them, and says so in `stored`.

### Its script binding

```js
HeddleEvents.medium(event => {
  event.engine('mypack:gases')
    .emit((level, pos, stack, simulate) => /* the amount accepted, a whole number from 0 to stack.amount */ 0)
    .read((level, pos) => /* a FluidStack, a list of them, or null for nothing */ null)
    .simulating((level, pos) => /* true or false */ false)
})
```

- `engine(id)` returns a builder; each of the three functions is optional (a missing `emit` refuses everything: `Emission.NONE`; a missing `read` reads `EMPTY`; a missing `simulating` answers `false`). The script engine is installed when the event ends, replacing the one before whole; a load with no engine empties the slot, and so does the server stopping.
- `emit`'s script answer is one number, `accepted`; `vented` is 0 for a script engine **(choice: the script engine stores everything it accepts; a vent-capable script can be given `{accepted, vented}` later, additively)**. `simulate` is a boolean. A non-integral, negative, too large or non-number answer is "out of bounds" (above).
- `read`'s answer is always reported `stored = false` **(choice: a script engine stores no data on its cells today; when one does, the builder can take a `.stored(true)`)**.
- The ID follows the namespace rule of script types.

### The pack's scripts as emitters

A KubeJS script that wants to emit (a KubeJS machine) calls the same service with no binding: `Java.loadClass('dev.acemagex.heddle.api.HeddleApi').medium().emit(...)`. No global is added **(choice: the made notice already works this way, and a binding can be added later)**.

## 3. The commands it adds

Under `/heddle`, operator level 2, each returning a number a script reads through Brigadier as H1 does:

| Command | Answer | Returns |
|---|---|---|
| `/heddle medium emit <fluid> <amount> [simulate]` | `accepted <a>, vented <v> (engine <id>\|none)` at the source's position | `a` |
| `/heddle medium read` | the stacks at the source's position, and `stored`/`default` | the total amount |
| `/heddle medium simulating` | `yes`/`no` | 1 or 0 |
| `/heddle medium engine` | the engine's ID and kind (`java`, `script`) or `none` | 2 java, 1 script, 0 none |

`<fluid>` is a fluid ID (no fluid argument exists in vanilla's commands, so a resource location checked against the fluid registry). `/heddle types` already lists the `kubejs` source and its types; it gains nothing.

## 4. Worked examples

**A pack's script registering a condition type** is the first block of section 1. Data in the pack (a Qualia carry rule later, `/heddle eval` now):

    /heddle eval condition {"type":"mypack:roofed","reason":"mypack.needs_a_roof"}

Edit the script so the function reads `settings.depth`, run `/kubejs reload server-scripts`, and the same command (or any rule a mod read from data an hour ago) answers with the new code: nobody re-reads a file.

**The pack's gas engine answering the medium** (step 3; the exact text is in section 5):

```js
if (typeof HeddleEvents !== 'undefined') HeddleEvents.medium(e => e.engine('faetouched:gases')
  .emit((level, pos, stack, simulate) => gasMediumEmit(level, pos, stack, simulate))
  .read((level, pos) => gasMediumRead(level, pos))
  .simulating((level, pos) => level.shouldTickBlocksAt(pos)))
```

**How Effluvia answers in phase 3a** (Java):

```java
modBus.addListener(RegisterHeddleEvent.class, e ->
        e.mediumEngine(ResourceLocation.fromNamespaceAndPath("effluvia", "cells"), new EffluviaMedium()));

final class EffluviaMedium implements MediumEngine {
    @Override public Emission emit(ServerLevel level, BlockPos cell, FluidStack stack, IFluidHandler.FluidAction action) {
        final int took = Cells.of(level).add(cell, stack, action.simulate()); // keeps stack's components as the cell's qualia
        return Emission.stored(took);
    }
    @Override public MediumReading read(ServerLevel level, BlockPos cell) {
        return new MediumReading(Cells.of(level).stacksAt(cell), true);
    }
    @Override public boolean simulating(ServerLevel level, BlockPos cell) {
        return Holds.of(level).isLive(cell);
    }
}
```

**How Hand and Hearth emits** (phase 3b; it never names Qualia or Effluvia):

```java
final FluidStack steam = boiler.steamWithQualia();          // a fluid stack carrying whatever components Qualia wrote
final Emission e = HeddleApi.medium().emit(level, vent, steam, IFluidHandler.FluidAction.EXECUTE);
boiler.drainSteam(e.accepted());                             // the rest stays in the boiler
final boolean live = HeddleApi.medium().simulating(level, vent); // live, or settle on load
```

## 5. Step 3, last and separate: the pack's gas engine answering

Before any of it: check that no other session holds uncommitted work in the gas scripts (`git status`, `knowledge/now.md`; on 2026-12-02 the file held no uncommitted change, and B-034's claim, owner `9d920b2e`, records the author's call that the gas system moves into its own mod: the adapter is the bridge until then).

**The change is a small adapter beside the engine, in one file:** an addition at the end of `minecraft/kubejs/server_scripts/faetouched_gases.js` (today 4,277 lines; after its last line, the `/gas` command registration that ends at line 4277), about 30 lines, and no line of the engine changed. It uses only what the engine already has:

- `GAS_BY_FLUID` (line 205, filled at 259-261): fluid to gas index, for the still and flowing fluids.
- `gasAddRoom(level, pos, gi)` (line 982): the layers `gasAdd` could place at `pos` now, for `simulate`.
- `gasAdd(level, pos, gi, layers)` (line 988): places up to `layers` at and around `pos` and returns what it could not place, already used by the vent (`gasVentRelease`, line 1818).
- `gasCell(level, pos)` (line 774) and the codes at lines 158-160: a cell's gas index (`code >> 4`) and layers (`code & 15`), or air, blocked, permeable.
- `GAS_LAYER_MB` (line 44), `GasFluidStack` (line 71), `GASES[gi].fluid` (line 259).

```js
// --- Heddle's medium interface (B-096): the script engine answers until Effluvia's port (phase 3a) ---
function gasMediumEmit(level, pos, stack, simulate) {
  var gi = GAS_BY_FLUID.get(stack.getFluid())
  if (gi == null) return 0
  gi = Number(gi)
  var layers = Math.floor(Number(stack.getAmount()) / GAS_LAYER_MB)
  if (layers <= 0) return 0
  if (simulate) return Math.min(layers, gasAddRoom(level, pos, gi)) * GAS_LAYER_MB
  return (layers - gasAdd(level, pos, gi, layers)) * GAS_LAYER_MB
}
function gasMediumRead(level, pos) {
  var code = gasCell(level, pos)
  if (code < 0) return null
  return new GasFluidStack(GASES[code >> 4].fluid, (code & 15) * GAS_LAYER_MB)
}
if (typeof HeddleEvents !== 'undefined') {
  HeddleEvents.medium(e => e.engine('faetouched:gases')
    .emit((level, pos, stack, simulate) => gasMediumEmit(level, pos, stack, simulate == true))
    .read((level, pos) => gasMediumRead(level, pos))
    .simulating((level, pos) => level.shouldTickBlocksAt(pos) == true))
}
```

- The guard is `typeof HeddleEvents !== 'undefined'` (the plan's session's point 2), safe wherever the name is missing: without Heddle, and in the gas tests' stub (`prototypes/gases/tests`), which runs the script with only the names it defines. Before the adapter is written: check what the stub defines, run its unmutated baseline, and check in the game that the event group is a global in server scripts. `level.shouldTickBlocksAt(BlockPos)` is checked on the installed game's classes before the adapter relies on it (point 6).
- Emitting places at the cell, then the cell ahead (above for a rising gas), then the four sides: `gasAdd`'s own spread, the vent's behaviour, so an emitter at a wall still gets its gas out.
- The new IDs `faetouched:gases` (an engine ID, not a registry entry) and any script type ID the test world registers go into `reference/dumps/extra-ids.txt` with a comment, if the pack's ID guard asks for them.
- **Its control.** The gas tests' mutant lists patch the engine's own text; the adapter adds no mutant of its own unless a reviewer asks for one, since the in-game row below covers it. While iterating, `ONLY=` on `prototypes/gases/tests/control-par.js` with the prefixes of the mutants nearest the lines read (`gasAdd`, `gasCell`); the full control once, on the final text, before the commit, launched in the background, waiting on the author's click in its start window, and reported to the plan's session as waiting.

## 6. Tests

By the author's four rules. **Plain Java** (with every build), on the core's internal `script` and `medium` packages, which name no KubeJS type:

| Test | Fact |
|---|---|
| script types | a script condition, quantity and outcome answer through a rule read from data; a rule read before its script type existed heals at the next evaluation; a second load replaces the function (the rule answers with the new one) and drops a type no longer registered (stand-in); a throwing function, a wrong-kind return, `NaN` give the stand-in, one log line per type per load; the namespace rule (`minecraft:`, a loaded mod's ID refused; the Java-ID rule still holds); `settings` arrive as plain values without `type` or `reason`; a failing script condition in a rule with its own `reason` shows that reason |
| medium | no engine: vented all, empty reading, not simulating; a Java engine answers; a script engine answers; Java wins over script, and a second script engine is refused; an engine that throws or replies out of bounds gives `NONE`/`EMPTY`/`false`; the engine gets a copy of the stack; an empty stack never reaches it; an off-thread call throws |

**The test world, module H** (one new test, **H2**, beside H1, and the reload rows apart, below; one fact per row; read through Brigadier as H1 is; its script lives in the pack's test-world folder and registers types under a test namespace):

| Row | Fact |
|---|---|
| script type | a condition and a quantity registered by the test's own script answer through `/heddle eval` |
| script reload (**H3**, a test of its own) | a quantity returns a stamp drawn at random once per load of the script (no `global`, which server scripts cannot assign, and no count of loads, which `/reload` makes two); after `/kubejs reload server-scripts` it answers with a different stamp, with no data reload |
| data reload (**H3**) | after `/reload` the stamp changes again |
| throws | a type whose function throws gives the stand-in (condition: 1, quantity: 0) |
| wrong kind | a quantity returning a string gives 0 |
| a mod's namespace refused | script registrations of `heddle:all` (a Java ID) and `minecraft:x` are refused by the namespace rule (the WARN line "... is a loaded mod's ID" / "... is Minecraft's"): `{"type":"all","conditions":[]}` still says yes (Java's), and `minecraft:x` reads as unknown. 2a's Java-ID refusal cannot be reached from a script in the game, so it is covered by the plain Java test alone |
| medium engine | before step 3: `none`, and `emit` answers vented all; after step 3: the gas engine answers (`script`) |
| medium emit and read | after step 3: emitting 250 mB of `faetouched:steam` in open air accepts 250, and reading the cell gives steam with `default`, from the script |

The reload rows are **H3**, a test of their own, because a reload in mid-test reloads the test world's own scripts and its stub expects a reload to cut a running test off (`prototypes/test-world/stub/stub.js`); `runner.js` belongs to the test world's session and is not changed (the plan's session's point 3). How H3 runs across a reload without a runner change is settled while building (for example: its first run records the stamp in its result and a second, separately started run compares); if it needs a runner change, the work stops and the plan's session is told. Run headless with `--test-world H1,H2` (H1 must still pass), and the reload check apart. **As built:** the reload rows are not a test world test at all but a headless console run with a checker (`prototypes/heddle-reload/`), since the runner cuts off any test running across a reload. Nothing needs the author's eye.

`node tools/suite.js check`, `mutants` (with the two new ones) and `server` (bare and beside the pack) keep passing; Heddle's version goes to 0.3.0 with what `suite/README.md`, "Changing a mod's version", lists.

## Order of building

1. The core's `script` and `medium` packages and the `api` types, with their Java tests (no KubeJS).
2. The `compat/kubejs` plugin, the build's `compileOnly`, `tools/suite.js`'s optional entry, its new rule and mutants.
3. The commands, the docs (a page for a pack maker writing script types and a script engine; a page for a mod author using and answering the medium), the README, 0.3.0.
4. H2 and the reload check headless; the bare and pack servers.
5. Step 3, the gas adapter, with its control; H2's medium rows against it.

## Choices

1. A script reads `settings` as plain Java values (maps, lists, numbers), unmodifiable, without `type` or `reason`.
2. A script type never fails a read: it cannot check its settings; a check can be added later as an optional argument.
3. A failing script function logs once per type, kind and load of the scripts; `/heddle eval`'s answer names the failed type and points at the log.
4. A script type's namespace may be anything but `minecraft` and a loaded mod's ID; on top, Java IDs always win.
5. The `kubejs` source and the script engine are removed when the server stops.
6. `kubejs` declared optional from `[2101.7,)`.
7. Heddle compiles against the installed KubeJS and Rhino jars, found by `tools/suite.js`, not a Maven repository.
8. A new build rule: optional-mod classes only under `compat/<mod id>/`, which nothing else names; two mutants.
9. The medium is called on the server thread only; an off-thread call throws.
10. `MediumEngine` takes a `FluidAction`, so an emitter can ask first (the gas engine has `gasAddRoom` for it). Adding it later would change a signature every engine implements.
11. `MediumReading` holds a list of stacks, not one: a cell holding two media later (a mod other than this pack's) needs no new signature.
12. A Java engine wins over a script engine, as a Java ID wins over a script type; a second engine of either kind is refused.
13. An engine's fault gives `Emission.NONE` (the emitter keeps it), not "vented".
14. A script engine's `emit` answers only `accepted` (its `vented` is 0); its readings are always `stored = false`.
15. No script global for emitting: scripts load `HeddleApi` as they load `MadeEvent`.
16. `/heddle medium` commands with a fluid ID argument; the test world needs them.
