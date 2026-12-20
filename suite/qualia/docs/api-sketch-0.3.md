# Qualia 0.3.0: carry rules and the display, on paper

Backlog B-098 (phase 1, segment 4). The sketch the brief asks for before any implementation: the carry rule's file with a worked example for each route, every public type and call added to `dev.acemagex.qualia.api`, the formatter's contract with the exact text of example lines, where the client code lives, the Jade plugin, the script-facing calls, the new `/qualia` commands, the tests, the answers to the brief's seven questions, and every choice made where the contract left it open. Nothing here is built yet. Once agreed, the pack maker's, the script writer's and the mod author's pages in this folder are written from it, and this page becomes the record of segment 4's choices, as `api-sketch.md` is of segment 3's.

Sources: the brief (`.claude/handoffs/2026-12-02-phase1-qualia-carry-display-brief.md`); [Qualia's contract](../../../knowledge/apis/suite-qualia.md) ("Carry rules", "How qualia are shown", "Where qualia are lost", "As built in 0.2.0"; **[author]** is settled, **[proposal]** may change with a reason); `api-sketch.md` ("What is left out on purpose"); segment 3's report, "For segment 4"; Heddle 0.3.0's `MadeEvent`, `Outputs` and `RuleContext` as built, and its `made-notice.md`, `merging.md`, `sync.md`, `scripts.md`; the Jade note (`reference/research/2026-12-01-phase1-jade-and-attachments.md`, Jade 15.10.6); the spike's B1 and B2 fixtures (`server_scripts/test_world/spike_tier_b.js`, `tests/b1_*.js`, `tests/b2_*.js`, `mbd2/machines/spike_machine.json`); KubeJS 7's `ModifyCraftingItemKubeEvent` (source clone: fields `grid` (a `RecipeInput`), `width`, `height`, `item`, `index`; no recipe ID); Multiblocked2's `MachineBeforeRecipeWorkingEvent` and `MachineOnRecipeFinishEvent` (source clone: both carry `recipe`, an `MBDRecipe`, and `recipeLogic`); `suite/README.md`'s rules; `tools/headless-test.js` (`--overlay` works with `--test-world`; only `ldlib2/assets/mbd2/create_machine/` is copied for a test world run).

**Installed versions** (`reference/modlist.csv`): Jade 15.10.6+neoforge, KubeJS 2101.7.2-build.381, Multiblocked2 21.1.3, Tooltip Overhaul 2.1.1, NeoForge 21.1.265.

**Status.** Agreed by the plan's session (f6861012) on 2026-12-02 with five changes, folded in below (revision 2): (1) the machine script keeps a run's inputs in the machine's own saved data, not a script map keyed by position, and the docs say what a run with unrecorded inputs gives; (2) the test quales get literal names in their own files, and the pack's lang file is left alone; (3) the gate file is never created in the author's instance except through `--overlay`, the play stop does not need it, and the test's docs say EMI needs `/emiacc reload --force` for a new recipe type; (4) every colour and both triangles as named constants in one class; (5) the "kept" line and labels without per-label bands built as proposed, each one place to change, while the plan's session takes both to the author. Also: the docs say why `mean` is refused on labels. **Revision 3** answers the first review (section "Revision 3"): the tooltip reads the level NeoForge's `TooltipContext` carries, so no client entry class is built; the machine route's output-slot rule; how `through` is checked. **Revision 4** takes the author's calls: a quale's `colour` is optional and colours its name only (`Quale.colour()` an `Optional`), and the kept line stays under F3+H.

**Marks.** A line ending **(choice)** is a decision this sketch makes that the contract or the brief left open; each is listed again under "Choices". **(check)** marks a fact about the game or a mod that the build confirms first (`javap`, the jar, or a first run) before relying on it. **(author)** marks a point the plan's session takes to the author.

## The shape in one paragraph

A **carry rule** is a data file, `data/<namespace>/qualia/carry/<path>.json`, naming one **target** (a recipe or process ID) and, for each quale it writes, the inputs it reads (`from`, by item or fluid, ID or tag), how several of them become one reading (`aggregate`, the shape's own combine over many portions), an optional change to that reading (`through`: an offset or a curve on the reading as a number), and the outputs that receive it (`to`); an entry may instead set a fixed `value`. Qualia runs a target's rule in one function, reached two ways: Heddle's **made notice** (a Java poster such as Stint, or a script, posts `MadeEvent` with the target as its process; Qualia listens), and a direct call, `QualiaApi.carry` in Java and `Qualia.carry(target, inputs, outputs)` in a script, which is what the KubeJS crafting callback and the Multiblocked2 machine script use. The **formatter** is one function in Qualia, `QualiaApi.lines(ctx, carrier)`, which turns a carrier's values into lines (the quale's name in its colour, then the value, red, yellow or green in a band, with ▲ or ▼ beside a good or bad value), and which the item tooltip, Jade and the `/qualia lines` command all call. The tooltip is one listener on NeoForge's `ItemTooltipEvent`, in common code, so a server-side test drives the real path with no player, as Jade's dropped-item view does. Jade is optional exactly as KubeJS is: its plugin sits in `compat/jade/` and shows a block's tanks' qualia as lines of their own under Jade's tank bars.

## 1. Carry rules as data

### The file

`data/<namespace>/qualia/carry/<path>.json`, the folder segment 3 left for it; the rule's own ID is `<namespace>:<path>` and is used only in messages and commands. Namespaces `minecraft` and `qualia` are refused, as for quale files (choice).

```json
{
  "format": 1,
  "target": "mypack:refine_ore",
  "carry": [
    { "quale": "mypack:purity", "from": ["#c:raw_materials/iron"], "aggregate": "lowest", "through": { "offset": -5 }, "to": ["minecraft:iron_ingot"] },
    { "quale": "mypack:cut", "value": "rough", "to": ["minecraft:iron_ingot"] }
  ]
}
```

| Key | Required | Written as | Meaning |
|---|---|---|---|
| `format` | yes | `1` | `DataFormat` `qualia:carry`, current 1, oldest 1 |
| `target` | yes | a resource location | What the rule sits on: the ID the poster hands over, the made notice's `process()` or the first argument of `Qualia.carry`. For a crafting recipe, its recipe ID; for a Multiblocked2 machine, its MBD2 recipe's ID (section 2) **(choice)** |
| `carry` | yes | a list of entries, at least one | One entry per quale written |

**An entry:**

| Key | Required | Written as | Meaning |
|---|---|---|---|
| `quale` | yes | a quale ID | The quale written |
| `from` | one of `from`, `value` | a list of input selectors, at least one | Which inputs it reads [author] |
| `aggregate` | no | a combine rule's name, or `{ "rule": ..., "min_share": ... }`, or `"mean"` | How several inputs become one reading [both]. Left out: the quale's `combine` |
| `through` | no | `{ "offset": n }` or `{ "points": [[x, y], ...] }` | A change to the reading, on the shape's reading as a number [proposal] |
| `value` | one of `from`, `value` | a value in the quale's written form (`"rough"`, `70`) | Sets a fixed value instead of carrying one: the contract's "keep **or set** qualia" **(choice)** |
| `to` | yes | a list of output selectors, at least one | Which outputs receive the value [author] |

**A selector** (for `from` and `to`) is an object with one key, `{ "item": "<id>" }`, `{ "item": "#<tag>" }`, `{ "fluid": "<id>" }`, `{ "fluid": "#<tag>" }`, or `{ "item": "*" }` / `{ "fluid": "*" }` for any; a bare string is short for `{ "item": ... }` (`"minecraft:raw_iron"`, `"#c:raw_materials/iron"`) **(choice: inputs and outputs named by what they are, not by position, so one form serves a shapeless grid, a shaped grid and a machine whose slot order is its own)**.

### How a rule runs

Given a target, the stacks it consumed (inputs) and the stacks it is about to hand over (outputs), and a `RuleContext`:

1. **Find the rule** for the target. None: nothing changes.
2. For each entry, in file order:
   1. **Read.** Every input that matches a `from` selector is one **portion**: its value of the quale, read through the context (`ctx.toBuilder().item(stack)` or `.fluid(stack)`, so shape 2 holds: a value that changes over time arrives here too), and its amount (the item count, or the fluid's millibuckets). An input that stores none takes part at the default [author]. An input that matches two selectors counts once.
   2. **Aggregate.** `shape.combine(combining, portions)`, one call for every portion, so `weighted` rounds once [both; segment 3's call]. `mean` is `weighted` with every amount set to 1, so each input stack counts once whatever its size [both]. No input matched: the entry writes nothing, and one WARN line per rule and entry per load says so **(choice: a rule that never matches is a mistake to show, not a default to write)**.
   3. **Through.** `offset`: the reading as a number (`shape.read(stored)`) plus `n`, landed back with `fromNumber` (rounding down, then the shape's `land`). `points`: the reading mapped along straight lines between the points (each `[x, y]` in the reading's own numbers; `x` strictly rising; flat beyond the first and last), then landed the same way. Refused when the file loads on a shape with no way back from a number (labels) **(choice: the contract's "a curve or an offset", written in Qualia's own form; Heddle's `curve` quantity reads a quantity from a context, and the reading here is no quantity, so it does not fit without a context field Heddle lacks)**.
   4. **Write.** The value goes onto every output matching a `to` selector, by Qualia's ordinary write (mode `replace`, landed; a value equal to the default removes the entry), in place on the stack, as `Outputs` allows. Values of other qualia already on that output are left as they are.
3. **An output no entry names is left as it is**, which for a recipe's result is plain [author]: a recipe makes its outputs fresh, and the rule adds nothing to the ones it does not name.

### Refused when the file loads

Each refusal names the file, leaves the other files loading, and is listed by `/qualia carry refused` until the next reload: a missing or bad `format`; an unknown key, in the file or an entry; a missing `target` or an empty `carry`; an entry with both `from` and `value`, or neither; an empty `from` or `to`; a selector that is not one key `item` or `fluid`, or an item or fluid ID not in the registry (tags are not checked: a tag that matches nothing gives the runtime WARN above); **an undeclared quale** (quale files load first, in the same reload listener, so this is checked against the new set); a selector of a kind the quale does not list, in `from` or `to` (a fluid output for an item-only quale writes nothing, so it is a mistake); an `aggregate` the shape does not accept, or a share the rule does not take (the shape's own `combines()` and `allowsMinShare`, so `mean` needs a shape that accepts `weighted`); **no `aggregate` on a quale with no `combine`** (the contract's refusal; see the next paragraph); a `through` with both or neither key, `points` with fewer than two points, a non-rising `x`, or any `through` on a shape with no way back from a number; a `value` the shape cannot read; the same quale in two entries of one file; two files with the same target (the one whose ID sorts later is refused, naming the other) **(choice: the added refusals)**.

**"Reads several units" at load time.** The contract refuses "a rule that reads several units of a quale with no combine and names no aggregate". Whether one craft hands over one unit or several is not known when the file loads (two ore in a shapeless grid, a stack of three in a machine slot), so the check is made on what is known: an entry with `from` whose quale has no `combine` must name an `aggregate`, always. The pack maker's fix is one word (`"aggregate": "lowest"`) **(choice)**.

### Worked example 1: a crafting recipe of the pack's own (the spike's B1 route)

```js
// kubejs/server_scripts/refine.js: the recipe names a callback, and the callback hands the craft to Qualia
ServerEvents.recipes(event => {
  event.shapeless('minecraft:iron_ingot', ['minecraft:raw_iron', 'minecraft:raw_iron'])
    .id('mypack:refine_ore').modifyResult('mypack:refine_ore')
})
ServerEvents.modifyRecipeResult('mypack:refine_ore', event => {
  if (typeof Qualia === 'undefined') { event.success(event.item); return }
  event.success(Qualia.carry('mypack:refine_ore', event.grid, event.item))
})
```

```json
// data/mypack/qualia/carry/refine_ore.json
{ "format": 1, "target": "mypack:refine_ore",
  "carry": [ { "quale": "mypack:purity", "from": ["minecraft:raw_iron"], "aggregate": "lowest", "through": { "offset": -5 }, "to": ["minecraft:iron_ingot"] } ] }
```

Two raw iron at purity 80 and 40 give an iron ingot at 35: `lowest` reads 40, the offset takes 5. KubeJS's crafting event carries no recipe ID, so the script names the target; by convention it is the recipe's ID, which is also the callback's name. The grid counts each non-empty slot as one unit, since a crafting recipe takes one item from each slot. KubeJS calls the callback whenever the result slot is filled (the preview too, read in `KubeJSCraftingRecipe.assemble`), which is why `Qualia.carry` changes stacks and posts nothing (section 2).

### Worked example 2: a Multiblocked2 machine's script (the spike's B2 route)

```js
// kubejs/server_scripts/machines.js: when a run starts its inputs are still in the slot; when it ends the outputs are.
// The run's inputs are kept in the machine's own saved data (MBDMachine.customData: saved with the block and synced),
// so they belong to that machine and survive the server stopping mid-run.
var ListTag = Java.loadClass('net.minecraft.nbt.ListTag')
var ItemStack = Java.loadClass('net.minecraft.world.item.ItemStack')
var RUN_INPUTS = 'mypack_run_inputs'
MBDMachineEvents.onBeforeRecipeWorking('mypack:refiner', e => {
  var m = e.event.machine
  if (m.getLevel().isClientSide()) return
  var list = new ListTag()
  list.add(m.getTraitByName('in_item').storage.getStackInSlot(0).copyWithCount(1).save(m.getLevel().registryAccess()))
  var data = m.getCustomData().copy()
  data.put(RUN_INPUTS, list)
  m.setCustomData(data)                                                  // through the setter, so it is saved and synced
})
MBDMachineEvents.onRecipeFinish('mypack:refiner', e => {
  var m = e.event.machine
  if (m.getLevel().isClientSide() || typeof Qualia === 'undefined') return
  var data = m.getCustomData().copy()
  var list = data.getList(RUN_INPUTS, 10)                                // 10: compound tags
  var inputs = []
  for (var i = 0; i < list.size(); i++) inputs.push(ItemStack.parseOptional(m.getLevel().registryAccess(), list.getCompound(i)))
  data.remove(RUN_INPUTS)
  m.setCustomData(data)
  var item = m.getTraitByName('out_item').storage.getStackInSlot(0)      // stamped in place, as the spike's B2 did
  var tank = m.getTraitByName('out_fluid').storages[0]
  var fluid = tank.getFluid().copy()                                     // a copy, put back with setFluid
  Qualia.carry(String(e.event.recipe.id), inputs, [item, fluid])
  tank.setFluid(fluid)
})
```

The run's inputs sit in the machine's own `customData` tag (read with `getCustomData()`, written back whole with `setCustomData(tag)` so the change is saved and synced; read in Multiblocked2's source, `MBDMachine`, where the field is `@Persisted` and `@DescSynced`) **(change 1; (check) the calls from Rhino in the installed jar)**, in the game's own item stack form, so the script needs nothing from Qualia for it and Qualia names no Multiblocked2 class. **A run whose inputs were not recorded** (a machine that was mid-run when the script was added: the start handler records inputs whether or not Qualia is installed) gives a plain output: no input matches the rule's `from`, so nothing is written, with the rule's WARN line once per load. The pack maker's page says so.

```json
// data/mypack/qualia/carry/refiner_ore.json: the machine's recipe mypack:refine_in_refiner
{ "format": 1, "target": "mypack:refine_in_refiner",
  "carry": [ { "quale": "mypack:purity", "from": ["minecraft:raw_iron"], "aggregate": "lowest", "to": ["minecraft:iron_ingot"] } ] }
```

The water the run also makes is named by no entry, so it stays plain. The target is the MBD2 recipe's ID (`e.event.recipe.id`, **(check)** the field's name in the installed jar), so one machine can run several recipes, each with its own rule; a pack that wants one rule per machine passes the machine's ID instead. The script keeps the run's inputs from the start of the run because they are gone when it ends.

## 2. Running a rule: the made notice and the direct call

**The made notice, as built, serves** (the brief: "if a script cannot raise or use it as built, say exactly what is missing"). Qualia listens to `MadeEvent` on the server and runs the rule whose target is `process()`, with `consumedItems()`, `consumedFluids()`, `outputs()` and `context()`; it only changes stacks in `outputs()`, never adds or removes one, as `Outputs` requires. A Java poster (Stint, Hand and Hearth) gets carry rules by posting, and names no Qualia class. A script can raise the notice too (`Java.loadClass('dev.acemagex.heddle.api.MadeEvent').post(...)` with `Outputs.of(...)` and `RuleContext.of(level).build()`, all public static calls), and nothing is missing from Heddle for it.

**Why the two routes do not post it** **(choice)**: a notice says "this was made, about to be handed over", and other listeners may count it. KubeJS calls the crafting callback each time the result slot is filled, previews included, so posting there would announce crafts that never happen. The machine's `onRecipeFinish` is a true "made" moment, but one way for both routes is easier to document than two. So both call **`Qualia.carry`**, which runs the same function as the listener and posts nothing; the docs show the notice for a script that does want other listeners to hear. The test world covers all three ways in: the crafting callback, the machine's script, and the notice (through `/qualia carry run`, which posts it).

## 3. Additions to `dev.acemagex.qualia.api`

Kept small: two calls on `QualiaApi` for carry rules, two for the lines, and nothing else public **(choice: no public `CarryRule` type; a mod needs to run a rule and draw values, not to read a rule's parts, and a type added now would be a promise)**.

| Member | Signature | Promise |
|---|---|---|
| `QualiaApi.carry` | `static int carry(ResourceLocation target, List<ItemStack> inputItems, List<FluidStack> inputFluids, Outputs outputs, RuleContext ctx)` | Runs the target's carry rule (section 1) on `outputs`, in place; returns how many output stacks it wrote a value on (0: no rule, or none matched). Server side; reads the inputs through `ctx`. The same function the made-notice listener calls. `Outputs` is Heddle's, which every suite mod already names |
| `QualiaApi.hasCarry` | `static boolean hasCarry(ResourceLocation target)` | Whether a carry rule for this target is loaded on the server |
| `QualiaApi.lines` | `static List<Component> lines(RuleContext ctx, Carrier carrier)` | The formatter (section 4): one line per value on the context's carrier of that kind, declared ones in quale ID order, then those `values` leaves out (section 4, "Unknown values"). Empty for a carrier at every default. On the client it reads the synced definitions, on the server the loaded ones, by `ctx.level().isClientSide()` as every read does |
| `QualiaApi.line` | `static Component line(QualeValue value)` | One declared value's line, for a mod that draws one quale by itself. A value at the default gets its line too (the caller asked for it); `lines` never includes one |

`QualiaApi.Services` gains the four. Nothing changes in the 0.2.0 signatures.

## 4. The formatter

**One function**, `QualiaApi.lines(ctx, carrier)`, inside built on an internal `lines(ctx, carrier, Map<ResourceLocation, Integer> stored)` that takes the stored map directly; the tooltip, Jade, `/qualia lines` and the binding's `Qualia.lines` all reach the same function, so they cannot disagree. The internal form is what a Heddle-routed formatter will call later (question 5), so registering it with Heddle changes no caller.

**A line** is an unstyled root (`Component.empty()`) with coloured children, as the Jade note requires: Jade strips the colour of a line's root and keeps its children's.

| Part | Text | Colour |
|---|---|---|
| name | `quale.name()` (the file's `name`, or `quale.<namespace>.<path>`) | the quale's own `colour`, or `LineStyle.NAME` (grey) when the file gives none (revision 4) |
| separator | `qualia.line.separator`, ": " in English | grey (`ChatFormatting.GRAY`, #AAAAAA) |
| value | `shape.display(id, stored)`: exactly what is stored | its band's colour: bad red (`ChatFormatting.RED`, #FF5555), middle yellow (`YELLOW`, #FFFF55), good green (`GREEN`, #55FF55); grey when the quale has no `bands` or the value sits in no range |
| mark | " ▲" (U+25B2) beside a good value, " ▼" (U+25BC) beside a bad one, nothing beside a middle one or an unbanded one | the band's colour |

**Colours in one place** (change 4): every colour above (a name with no colour, revision 4; separator, plain value, the three bands, unknown) and both triangle characters are named constants in one internal class, `dev.acemagex.qualia.display.LineStyle`, so the author's judgment at the play stop is a one-line change.

**(choice)** for the separator and plain value in grey: vanilla's tooltip draws an unstyled line white, while Jade draws unstyled text in its theme's grey (#A0A0A0), so an explicit grey makes the two look alike. **(check, at the play stop)** the two triangles: they are not in Minecraft's bitmap fonts as far as the assets were read, so the font's Unifont fallback draws them, at Unifont's look; if the author dislikes it, `^` and `v` or a pack-made glyph are one constant away.

**Example lines,** with the H3 test quales (`h3_purity`: a percentage, bands red to 19, yellow 20 to 79, green from 80; `h3_cut`: levels rough, fair, clean, no bands; `h3_marks`: labels) and one number quale this segment adds (`h4_grit`, section 9). Exact text in English, colour in brackets:

| Stored | Line |
|---|---|
| purity 90 | `Purity` [#E0C060] `: ` [grey] `90%` [green] ` ▲` [green] |
| purity 50 | `Purity` [#E0C060] `: ` [grey] `50%` [yellow] |
| purity 10 | `Purity` [#E0C060] `: ` [grey] `10%` [red] ` ▼` [red] |
| purity 0 (the default) | no line: never stored |
| cut fair | `Cut` [#B08D57] `: ` [grey] `fair` [grey] |
| grit 2.5 | `Grit` [the quale's colour] `: ` [grey] `2.5` [its band's colour, with its mark] |
| marks a and strong | `Marks` [#9FB0C8] `: ` [grey] `a, strong` [grey] |
| marks, the empty set, on a quale whose default is not empty | `Marks` [#9FB0C8] `: ` [grey] `none` [grey] |
| `faetouched:h4_gone` 3, no longer declared | `faetouched:h4_gone: 3` [dark grey, one child] |

(The H3 quale files gain literal names, `"name": {"text": "Purity"}` and so on (change 2); steps and labels show as their IDs, which is fine for a test. The translation-key path and its fallback are JUnit's.)

**Unknown values** (no quale is hidden, [author]): every stored entry that `QualiaApi.values` leaves out (an undeclared quale, or a declared one whose file no longer lists this kind) gets a line after the declared ones, in ID order: the ID, ": ", the raw stored number, all in dark grey (`ChatFormatting.DARK_GRAY`, #555555), from the translation `qualia.line.unknown` ("%s: %s") **(choice)**. A client that has no definitions at all (before the first sync, or a client whose Qualia is older than the server's) shows every value this way rather than none.

**Order:** declared lines in quale ID order (the order `values` gives), unknown lines after **(choice: ID order is stable across reloads and languages; a `sort` setting can be added later without a format change)**.

**Width.** Jade cuts a dropped item's tooltip line wider than 250 pixels to plain text. A name and a value of up to about 40 characters fit; the one line that can pass it is a labels value holding many labels, which the formatter does not shorten (it cannot measure text in common code). The docs say so; a quale with long label names or many labels at once is the pack maker's to keep short.

## 5. The item tooltip

- **One listener on NeoForge's `ItemTooltipEvent`, registered in common code** **(choice; (check) that the event class and its post in `ItemStack.getTooltipLines` are common, which the Jade note read in bytecode)**. `getTooltipLines` posts it wherever it is called, so the test world's server script calls `stack.getTooltipLines(TooltipContext.of(level), null, TooltipFlag.NORMAL)` and checks the real path, with no player, exactly as Jade's dropped-item view calls it.
- **It tolerates no player:** the player is used only for the context's optional actor.
- **Which level** (revision 3, the first review's finding 1). Every read takes a context, which needs a level (the brief's first question, section 11). NeoForge 21.1.265 patches `Item.TooltipContext` with `default Level level()`, and `TooltipContext.of(level)` returns the level it was given (read with `javap` in NeoForge's client jar by the reviewer; vanilla's own class has no such method, which is what revision 1 read); the game's screens and Jade (`TooltipContext.of(accessor.getLevel())`) pass one. So the listener reads `event.getContext().level()` first; a context with none (built from registries alone) falls back to the server's overworld on a server thread and to nothing on the client's thread. **No level, no lines.** No client class is named anywhere, so **no client entry class is needed** (section 7).
- **Where in the tooltip:** right under the item's name (index 1) **(choice: the lines read first, and Jade, which skips the name line, shows them first)**. **(check, at the play stop)** that Tooltip Overhaul keeps them there and keeps their colours (the spike's C2 left its colour handling unread).
- **The line on where qualia are lost** (question 4): one dark grey line after the qualia lines, only when advanced tooltips are on (F3+H) and the stack stores at least one value: "Kept only by the pack's own recipes" (`qualia.tooltip.kept`) **(choice; (author))**.
- **Fluid stacks** have no tooltip event of their own; their qualia show in Jade (section 6) and wherever a mod builds a fluid's tooltip and calls `QualiaApi.lines`.

## 6. Jade (optional)

- **A dropped item needs no plugin** (the Jade note): Jade's `ItemTooltipProvider` calls `getTooltipLines(..., null, NORMAL)`, so the tooltip listener's lines appear there, and the H4 row on the tooltip path is the server-side proof of the call Jade makes. **(check, at the play stop)** that they show.
- **A block's tanks: lines of their own, under Jade's tank bars** (question 2): for each tank of the looked-at block whose fluid stores qualia, the formatter's lines for that fluid; when more than one tank has qualia, each group starts with the fluid's name in plain text. **(choice, departing from the contract's proposal to replace each tank's line: reasons in section 11)**.
- **Classes,** all in `dev.acemagex.qualia.compat.jade`:
  - `QualiaJadePlugin`, `@WailaPlugin` (no `value`: Jade loads it only when Jade itself is present) implementing `IWailaPlugin`. `register(IWailaCommonRegistration)`: `registerBlockDataProvider(TankData.INSTANCE, BlockEntity.class)`. `registerClient(IWailaClientRegistration)`: `registerBlockComponent(TankLines.INSTANCE, Block.class)`.
  - `TankData`, an `IServerDataProvider<BlockAccessor>`, uid `qualia:tank_qualia` (its on/off switch in Jade's plugin settings): reads the block's `Capabilities.FluidHandler.BLOCK` with no side, and for each tank whose fluid stores `qualia:values` writes the fluid stack (NeoForge's `FluidStack.OPTIONAL_CODEC` through the accessor's registry-aware ops) into a list under the tag key `qualia:tanks`. Nothing is written for a block with no fluid handler or no graded fluid, so the tag costs nothing elsewhere. `shouldRequestData`: the accessor has a block entity.
  - `TankLines`, an `IComponentProvider<BlockAccessor>`, same uid, priority `TooltipPosition.BODY + 1001` (after Jade's fluid block at `BODY + 1000`, the note's reading): reads `qualia:tanks`, builds a `RuleContext` in the accessor's level with each fluid, and adds `QualiaApi.lines(ctx, Carrier.FLUID)`.
  - The tank-reading half lives in common Qualia code (`dev.acemagex.qualia.display.Tanks`), so `/qualia lines block <pos>` gives the same lines on a server with no Jade and no client, and the test world checks it there.
- **Optional, as KubeJS:** `tools/suite.js` gains `jade: ['snownee/jade/']` in Qualia's `optional` and `'jade'` in `compileAgainst`; `build.gradle` compiles against the installed Jade jar (`compileOnly`, as for KubeJS); `neoforge.mods.toml` declares `jade` optional. No class outside `compat/jade/` names one inside it; Jade finds the plugin by its annotation (the note: `CommonProxy.loadComplete` scans for `@WailaPlugin`). `server --bare` shows Qualia loading without Jade, and `suite.js check` rule 4 enforces the package. **(check)** that the jar's classes match the clone's names before compiling.
- **What the pack's config gains:** Jade writes the new uid into `minecraft/config/jade/plugins.json` the first time it runs with Qualia 0.3.0; that file is tracked, so the change shows in `git status` after the play stop, for the plan's session to commit with the results.

## 7. Where client code lives, and the build's rule

- **No client package in 0.3.0** (revision 3): the tooltip's level comes from NeoForge's patched `TooltipContext` (section 5), Jade hands its providers their level, and the lines are ordinary `Component`s, so nothing names `Minecraft` or any client class. When client code comes, it goes under `dev.acemagex.qualia.client`, reached only on the client, as the build's rule 4 requires.
- **Common code** (the formatter, the tooltip listener, the tank reader, the carry rules, the commands) names no client class, which `suite.js check` rule 4 enforces; `server --bare` loads it.
- **`compat/jade/`** names Jade's API and no client class: the Jade providers are given Jade's own types, and the lines are ordinary `Component`s.
- **`compat/kubejs/`** gains `Qualia.carry` and `Qualia.lines` (section 8).

## 8. The script-facing calls

| Call | Gives | Notes |
|---|---|---|
| `Qualia.carry(target, inputs, outputs)` | `outputs`, changed in place | Runs the target's carry rule. `inputs`: a crafting grid (`event.grid`: each non-empty slot one unit), a list of item and fluid stacks (each with its own count or amount), or one stack. `outputs`: one item or fluid stack, or a list of them. With no rule for the target, nothing changes. An optional last argument is the level (the overworld by default), which the inputs are read in |
| `Qualia.hasCarry(target)` | `true` or `false` | |
| `Qualia.lines(carrier)` | a list of text components, one per line | The formatter's lines; `.getString()` gives the plain text. Optional last argument: a level |

In the author's words: **"carry this recipe's qualia from these inputs to these outputs"**, `Qualia.carry('mypack:refine_ore', event.grid, event.item)`. It returns what it was given, so a crafting callback ends `event.success(Qualia.carry(...))`.

## 9. Commands

All under `/qualia`, operator level 2, each returning a number read through Brigadier, as in 0.2.0.

| Command | Answer | Returns |
|---|---|---|
| `/qualia carry list` | each loaded carry rule: its ID, target and entries | how many |
| `/qualia carry refused` | each carry file refused at the last load, with its reason | how many |
| `/qualia carry check <name> <json>` | runs the loader's checks on a carry rule given as text, naming `<name>` as its file; loads nothing | 1 accepted, 0 refused |
| `/qualia carry run <target> <input carrier> to <output carrier> read <quale>` | **posts a made notice** (process `<target>`, the input consumed, the output as its one output) and shows the output after the listeners | the quale's stored number on the output after it; -1 on error |
| `/qualia lines <carrier>` | the formatter's lines for the carrier, as text | how many lines |
| `/qualia lines block <pos>` | the lines Jade's tank provider would draw for the block's tanks | how many lines (fluid name lines included) |

## 10. Tests

**JUnit** (no game, with every build): a carry file's loading, every refusal above naming its file (each through the loader's own function), the late-sorting duplicate target; the run function on hand-built portions: each aggregate over three or more inputs (`weighted` rounding once, `lowest`, `highest`, `mean` ignoring amounts, `union` and `shared` on labels, a `min_share`), an input that stores none taking part at the default, no input matched writing nothing, an input matching two selectors counted once, `through` offset and points (between points, beyond each end, rounding down, landing at the bounds), `value` writing a fixed value and its default clearing the entry, an output no entry names left as it was, a value written onto two matching outputs; the formatter's lines as text and style for each shape, each band, both triangles, an unbanded quale, a value in no range, an empty label set, an unknown value and a declared value on a kind its quale no longer lists, the ordering, and a carrier at every default giving no lines; that each line's root has no style and its children carry the colours.

**The test world, module H**, a new test **H4**, one fact per row, through `/qualia` and the binding (H3's rows are not repeated):

| Row | One fact |
|---|---|
| carry loads | the H4 carry rules load (`/qualia carry list` 2 or more) |
| carry refused | an item-only quale read with no aggregate is refused (`/qualia carry check`: 0) |
| notice | a made notice for a target carries the value (`/qualia carry run`: purity 80 in, 75 out) |
| crafting | the crafting route's result carries the rule's value: the recipe's own `assemble` call on two raw iron at 80 and 40 gives an ingot at 35 (the spike's B1 call, through the recipe manager, with its control that no other recipe wins) |
| machine | the Multiblocked2 route's ingot carries the rule's value: one raw iron at 80 in, an ingot at 80 out |
| machine plain | the output the rule does not name, the run's water, is plain |
| lines | `Qualia.lines` gives `Cut: fair`, `Purity: 90% ▲`, `faetouched:h4_gone: 3` as text, in that order (quale ID order, the unknown last), for one stack holding all three |
| tooltip | `getTooltipLines` with no player puts `Purity: 90% ▲` right under the name of a stack holding purity alone: the listener runs on the path Jade's dropped-item view takes |
| tank | a Create fluid tank holding water at purity 90 gives one line (`/qualia lines block`: 1) |

A default showing no line, the colours and the triangles' place in a line are JUnit's (rule 2: not repeated in game).

**The test files** (the pack's side, never the mod, `faetouched:h4_...`): `minecraft/kubejs/data/faetouched/qualia/quale/h4_grit.json` (a number from 0 to 10 in tenths, item and fluid, `weighted`, with bands, for the display's number case); `minecraft/kubejs/data/faetouched/qualia/carry/h4_refine.json` and `h4_machine.json`; a literal `name` added to each H3 quale file (change 2); `tests/h4_qualia_carry_display.js` and `tests/h5_qualia_display_look.js`; the server half `server_scripts/test_world/h4_suite_test.js` (the crafting recipe `faetouched:h4_refine`, the machine's recipe `faetouched:h4_run_ore` and its script); the startup half `startup_scripts/suite_test.js` (the recipe type `faetouched:h4_run`); the machine spec `mbd2/machines/h4_machine.json` (one item input, one item output, one fluid output, as the spike's). `faetouched:h4_gone` (a quale ID that is never declared, written raw on a stack) goes into `tools/headless-test.json`'s `ignoreIds`, with its line.

**A gate for the startup content** **(choice; departs from the brief's "test files" in one way, so it is named here for your check)**: the recipe type and the machine exist in every world once registered, so, as the spike's tier B did, the startup script, the generator (the spec's `gate` key) and the server half register nothing unless `minecraft/local/suite-test.json` exists (git-ignored). The test reads whether the machine and recipes are registered itself (no runner change: `twGateOpen` knows only `spike-b` and `spike-c`) and records the crafting and machine rows as `skipped`, naming the gate, when they are not. The other rows need no gate. **Headless,** the machine rows run with `--overlay <dir>` holding `local/suite-test.json` and the generated `ldlib2/assets/mbd2/machine/h4_machine.sm` (the tool copies only `create_machine/` for a test world, and the `.sm` is git-ignored like the spike's). The crafting recipe could sit outside the gate, but a raw-iron-to-ingot recipe in every world is content, so it waits behind the same file. **Closed by default** (change 3): no session creates `minecraft/local/suite-test.json` in the author's instance; it exists only inside a headless run's `--overlay`. The play stop does not need it: in single-player the crafting and machine rows say `skipped` with the reason, and they are the headless run's. The test's docs note that with the gate open a new recipe type needs `/emiacc reload --force` before EMI shows it (the pack's EmiAccelerator lesson).

**What only eyes can judge** goes into a second new test, **H5**, the play stop's setup: it places, on its plot, a chest holding the case stacks, the same stacks as dropped items that never despawn or get picked up (`PickupDelay` 32767, `Age` -32768, no gravity) in a row, each under a floating label (a text display), and a Create fluid tank of graded water, then ends with `t.judgment(...)` asking whether the lines read right. `/test watch start H5` takes the author there. The cases, in the fewest stacks: purity 90, 50 and 10 (each band and both triangles), cut fair (levels, no bands), grit 2.5 (a number, with its band), marks `a, strong` (labels), one stack holding purity, cut and the undeclared `h4_gone` together (several lines and an unknown value), and a plain raw iron (the default: no line). The report gives the script, case by case. Nothing in H5 needs the gate.

## 11. The brief's questions, answered

| Question | Recommendation | Why |
|---|---|---|
| **A tooltip drawn with no level** | **Within the shape:** the tooltip reads through a context built on the level NeoForge's `TooltipContext` carries (revision 3); where there is none (a menu outside any world), the tooltip draws no qualia lines. No change to shape 2 is asked for | With no level on the client there are also **no definitions**: they come only from a server's sync, and Heddle clears them on logout. So a tooltip with no level could show nothing but unknown raw numbers anyway. Inside a world (inventories, recipe viewers, Jade) the client's level always exists. If the author ever wants lines in a menu outside a world, the ask would be a read with no context for display only, which reverses shape 2, so it stays the author's; nothing seen so far needs it |
| **A tank's Jade line** | **A separate block of lines, under Jade's tank bars**, one per quale, the same lines as the tooltip; a fluid name line first when more than one tank carries qualia **(choice)** | The pack's Jade config draws a tank as a progress bar (`fluid_storage.style: PROGRESS_BAR`), and a replaced line is drawn inside the bar, so the name, the amount and two qualia would not fit, and the contract's proposal already falls back to separate lines past the width. Separate lines look exactly like the tooltip's, use the one formatter unchanged, and need no wrapping of Jade's own fluid provider or reading of its tag layout, which would follow Jade's internals across versions |
| **Labels** | **The joined list** (`a, strong`), in grey, as the shape's display gives it; **no colour or band per label now** | A band per label (`cursed` bad, `blessed` good) is a real wish for some packs, but it needs a per-label display (a shape handing back its parts) and a new `bands` form for unordered shapes: a file format change and a `Shape` member, both additive later. **(author)**: build it now, or when a pack needs it |
| **"Where qualia are lost" on a graded thing's tooltip** | The line: **"Kept only by the pack's own recipes"**, in dark grey, **shown only with advanced tooltips (F3+H)**, and only on a stack that stores a value **(choice; (author))** | On every graded stack it is a row of the same words under every grade, which the author's "lines stay short" works against; under F3+H a player who asks finds it. The full list (buckets, placed blocks, machines with no rule) goes in the pack maker's docs and, later, the pack's guide book. Alternatives for the author: always shown, or never |
| **Other mods drawing these lines** | **What Heddle would need: a "describer" per component type,** the same pattern as its mergers: `RegisterHeddleEvent.describer(DataComponentType<T> type, Describer<T> d)` with `interface Describer<T> { List<Component> describe(RuleContext ctx, T value); }`, and `HeddleApi.describers().describe(RuleContext ctx, DataComponentPatch patch)` giving every registered component's lines. Qualia registers one for `qualia:values` that calls the formatter's internal `lines(ctx, carrier, stored)`; Stint's vein, Effluvia's gas cell and Hand and Hearth's vessel ask Heddle for their patch's lines | Mergers already work this way and every suite mod names Heddle's `api`. Built as section 4 says, registering it later changes no caller. Nothing is built in Heddle now (not mine to change); for the plan's session to put in Heddle's contract before phase 2b |
| **The carry rule's written form** | Section 1, in full: one file per target; entries with `quale`, `from` or `value`, `aggregate`, `through` (`offset` or `points`), `to`; inputs and outputs named by item or fluid, ID or tag; the target is the recipe ID for a crafting recipe and the MBD2 recipe ID for a machine | Naming by what a stack is works the same for a shapeless grid, a shaped one and a machine's own slots; positions would differ per route and break when a recipe changes shape |
| **What a script calls** | **"Carry this recipe's qualia from these inputs to these outputs":** `Qualia.carry(target, inputs, outputs)`; section 8 | One call for both routes, the same function a made notice reaches |

## 12. Choices

Every decision above that the contract or the brief left open, in order:

1. Carry files in `data/<namespace>/qualia/carry/`, format 1 (`qualia:carry`), refused in `minecraft` and `qualia`.
2. One rule per target; a second file with the same target is refused (the later ID).
3. The target: the poster's process ID; for crafting the recipe ID (named by the script), for MBD2 the machine recipe's ID.
4. Inputs and outputs named by selectors (`item` or `fluid`, ID, tag or `*`), a bare string meaning an item; an input matching two selectors counts once.
5. An entry may `value` instead of `from`: a fixed value (the contract's "or set").
6. A portion per input stack, amount its count or millibuckets; `mean` gives each stack amount 1.
7. No input matched: nothing written, one WARN per rule and entry per load.
8. `through` as `{offset}` or `{points}` on the reading as a number, landed with `fromNumber`; refused on shapes with no way back.
9. The contract's "several units with no combine and no aggregate" checked as "an entry with `from` on a quale with no `combine` must name an `aggregate`".
10. Writes replace the quale's value on matching outputs and leave other qualia there as they were.
11. The added load refusals (section 1).
12. The two routes call `Qualia.carry` and post no made notice; the listener and the direct call share one function; `/qualia carry run` posts the notice.
13. No public `CarryRule` type; `QualiaApi.carry`, `hasCarry`, `lines`, `line`.
14. Line layout: unstyled root; name in the quale's colour, grey when it has none (revision 4); separator and plain values grey; bands red, yellow, green (`ChatFormatting`'s); ▲ good, ▼ bad, after the value, in the band's colour.
15. Unknown values: ID and raw number in dark grey, after the declared lines; declared lines in quale ID order.
16. The tooltip listener in common code, the level from NeoForge's patched `TooltipContext` (else the overworld on a server thread), no level no lines; the lines right under the name (revision 3).
17. The "kept only by the pack's own recipes" line under advanced tooltips only.
18. Jade's tank qualia as separate lines under the tank bars, through a server data provider on `BlockEntity.class` and a component provider on `Block.class`; the tank reader in common code.
19. No client code in 0.3.0 (revision 3: the agreed `dist = Dist.CLIENT` entry class is not needed); later client code under `dev.acemagex.qualia.client`.
20. The binding's `Qualia.carry` returns what it was given; inputs as a grid, a list or a stack.
21. A gate file, `minecraft/local/suite-test.json`, for the test machine and recipes; headless machine rows with `--overlay`.
22. Test quale names as literal text in their own files (revision 2); a new number quale `h4_grit`; the play stop's setup as test H5 ending in a judgment.
23. The run's inputs of a machine kept in its own `customData` by the script (revision 2); a run with none recorded gives a plain output.
24. Every formatter colour and both triangles as constants in `LineStyle` (revision 2).

The pack maker's page also says why `mean` is refused on a labels quale: `mean` is `weighted` with every amount 1, and a set of labels has no average, so a labels quale accepts only `union` and `shared` (with or without a share).

## Departures from the brief

Named for the plan's check before any build:

1. **"The formatter's lines for a stack, read as text through a command"**: a command returns only a number through Brigadier, so the test reads the text through the binding's `Qualia.lines` (the same function), and `/qualia lines` prints the same lines for a person and returns their count.
2. **A file beyond "the test world's files and one test machine spec"**: the machine needs its recipe type registered at startup, so a startup script (`startup_scripts/suite_test.js`) comes with the spec, behind the gate file. A test file to take out before a release. (The lang file is left alone: change 2.)
3. **A gate the runner does not know**: the test checks the registrations itself rather than through `requires`, so `runner.js` is untouched.

## Revision 3: the first review's findings

The reviewer of revision 1 (commit `7a7e9c19`, FAIL) found five things; each is answered here or in place above.

1. **`Item.TooltipContext` carries a level in NeoForge.** Folded into sections 5, 7 and 11 and choices 16 and 19: the tooltip reads that level, and the client entry class is gone. A change from the agreed sketch, reported to the plan's session.
2. **The lines rows' English text on a dedicated server.** A pack's KubeJS `assets/` never load on a dedicated server, so a translation key in the test data would read as the key there. Revision 2's change 2 already answers it: the test quales carry literal names (`"name": {"text": "Purity"}`), which a server draws as written; steps and labels fall back to their IDs (`fair`), and Qualia's own separator and unknown-line texts are translated with fallbacks equal to their English, so the text is the same headless and in single-player.
3. **The machine example's guard and its run state.** Revision 2 keeps the run's inputs in the machine's own `customData` and returns on the client side (`isClientSide`), so a single-player client-thread call neither records nor carries. `copyWithCount(1)` stands for "the units this recipe takes": the example's recipe takes one raw iron; a recipe that takes more records that many (the docs say so).
4. **The machine route's output slots (the spike's B6 and B7).** The script stamps the slot's whole stack and the whole tank after a run. So a machine whose outputs carry qualia **needs its output slots and tanks emptied before each run** (a pipe or a hopper pulling every output), as the spike's B2 test and H4 do: a graded output left behind refuses the next run's plain one (the machine stalls, B6), and plain outputs left from earlier runs would take this run's value. The pack maker's page states the rule; grading only this run's share of a merged slot would need the machine to keep outputs apart, which Multiblocked2's slot does not.
5. **`through`'s two gaps.** The loader tells a shape with no way back from a number by a probe, `shape.fromNumber(shape.read(shape.min()))` being empty, so no `Shape` member is added and the 0.2.0 signatures stand. `points` needs two or more where Heddle's `curve` takes one, because one point is a constant: an entry that wants a constant writes `value`, which says so plainly.

## Revision 4: the author's calls on colours and the kept line

Relayed by the plan's session on 2026-12-02.

- **A quale's `colour` is optional.** The author: "every quale gets the option for it's own color for it's name, be it a "label" type, or a percentage, or a tier, for differentiation. This color does not apply to the coloring of the values, those are always colored separately (good/average/bad)." So `colour` colours the name only, for every shape; left out, the name is drawn in `LineStyle.NAME` (grey). The value keeps its band's colour and triangle, or plain. A file valid before stays valid, so the quale file's format stays 1. **`Quale.colour()` now returns `Optional<TextColor>`** (and the constructor takes one), matching how `combine()` reports an absent value: a mod can tell "no colour" from grey. It is the one change to a 0.2.0 signature, recorded in the README's change list. No colour per label inside a labels quale: not built.
- **The value's colour sits on a wrapper** around `Shape.display(...)`, never on the text it returns, so a part a shape colours itself keeps its colour; a JUnit row holds it with a test shape. It costs nothing and is not promised in the docs.
- **The "kept only by the pack's own recipes" line:** "We can implement the tooltip as f3+h only." Settled as built (`LineStyle.KEPT_LINE`).

## Where the build differs from this page

Recorded for the second review; each is internal, so no promise changes.

- **Jade's half is one class,** `compat/jade/TankQualia`, both the server data provider and the component provider (as Jade's own `LecternProvider` is), instead of section 6's `TankData` and `TankLines`: one uid, one switch in Jade's settings, nothing to keep in step.
- **The tooltip's level** comes from `display/DisplayLevel.of(context, threadIsClient)`, which reads the `TooltipContext`'s level (revision 3) and names no client class.
- **The carry run** is `carry/CarryRule.run` over a small `Units` interface, so the plain Java tests run it on stand-in stacks; `carry/Carrying` gives it real item and fluid stacks, and is what `QualiaApi.carry`, the made notice's listener and `Qualia.carry` all reach.

## Left out on purpose

Recipe viewer text for a carry rule (the contract's "a rule describes itself"); Jade on veins, gas and hand-worked blocks (later phases, other mods' plugins); gas values; a band per label (question 3); a fluid stack's own tooltip (no event exists for one); Heddle's describer (question 5).
