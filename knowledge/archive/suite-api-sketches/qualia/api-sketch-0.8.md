# Qualia 0.8.0: qualia in recipes (segment 9), on paper

Backlog B-108 (phase 1, segment 9). This is the sketch the brief asks for before any code. It covers the author's cut of the research menu:

- an ingredient that requires a grade, for items (I1) and fluids (I2);
- the opposite tests a plain twin needs (I3);
- script helpers (I4);
- example stacks that carry a demand marker (I5);
- an EMI recipe mark for what a recipe demands (D1) and keeps (D2), with the carry rules sent to clients;
- an EMI info page per graded item (D6);
- an optional `description` in quale files.

**Status:** waiting for the plan's session (f6861012). Nothing is built.

**Sources:**

- the brief, `.claude/handoffs/2026-12-03-phase1-qualia-recipes-brief.md`;
- the research note and its addendum, `reference/research/2026-12-03-phase1-qualia-in-recipes.md` (commits `f4bd1f21`, `d34ff164` and `8ee4c654`, each reviewed);
- the author's answers, relayed by the plan's session on 2026-12-03 (below);
- [Qualia's contract](../../../knowledge/apis/suite-qualia.md);
- this folder's pages and the earlier sketches;
- Heddle 0.5.0 as built.

**Installed versions** (`reference/modlist.csv`): NeoForge 21.1.265, KubeJS 2101.7.2-build.381, Create 6.0.10, KubeJS Create 2101.3.1, Multiblocked2 21.1.3, EMI 1.1.24; Heddle 0.5.0, Qualia 0.7.0 (main).

**Marks:**

- **(choice):** a decision this sketch makes that the cut or the contract left open. Each one is listed again in section 13.
- **(check):** a fact the build confirms first, with `javap` or a first headless run, before relying on it.
- **(author):** a point for the plan's session to take to the author.
- **[note]:** cited from the research note, where its evidence is.
- **[bc]:** read in bytecode or source for this sketch.

## The author's answers this sketch builds on

Relayed by the plan's session, 2026-12-03:

- **The cut:** I1, I2, I3, I4, I5 as the demand marker, D1, D2, D6, and a quale's `description`.
- **Not taken:** I6 is a later item (a Multiblocked2 recipe condition that runs a Heddle rule, with a describer in Heddle). D3 is later, as a feature of a compatibility mod. D4 and I7 are out. I8 and I9 are notes in the docs. I10 is not now. D5 (JEI) is left.
- **The questions:**
  - An ingredient type is allowed in the mod.
  - A plain twin may refuse the high grade.
  - EMI only.
  - Network version 4.
  - **A recipe may demand a grade anywhere:** the settled call "a designed recipe runs only in our own places" is about results.
  - A quale may carry a `description`.
  - I5 is the marker, not the value.
  - I6 is later.
- **Settled with the author's yes, to be stated plainly here:**
  - The marker is a second Qualia component on a stack, temporary and never saved (section 4).
  - D6's page shows "Kept only by the pack's own recipes" openly, while the item tooltip keeps that line under F3+H (section 9).

## The shape in one paragraph

Qualia registers two ingredient types with NeoForge, which a recipe in any recipe type may use:

- **`qualia:quale`** for items, and **`qualia:fluid_quale`** for fluids.
- **Each names the items or fluids it takes, and a list of requirements.** Every requirement is a quale and one test, written exactly as `qualia:quale_is` writes it, plus two new tests: `stored` (whether a stack carries any value for the quale) and `lacks` (on labels).
- **A stack matches when it is one of the named items and passes every requirement.** The test reads only the stack and the definitions, so the server and a client agree, at any time.
- **Neither type is "simple",** so no shortcut ever looks at the item alone.
- **Example stacks for the viewers** are the named items, each carrying a new, temporary data component, `qualia:demand`. It holds the requirements as written and is never saved. The item tooltip reads it and says "Purity: 90 or more", through the one formatter.
- **Carry rules now reach clients** on a third sync channel, `qualia:carry_files`.
- **An EMI plugin** in `compat/emi/client/`, loaded only by EMI's own scan, does three things:
  - finds every recipe's demands by encoding the recipe through its own codec;
  - puts a small mark on each recipe that demands or keeps a value, whose tooltip gives the lines;
  - adds an info page to every item a demand or a carry rule names.
- **Scripts get `Qualia.ingredient`, `Qualia.fluidIngredient` and `Qualia.sizedFluid`.**
- **Quale files may carry a `description`.**
- **The network version goes to 4.**
- **Heddle is unchanged.**

## 1. The item ingredient, `qualia:quale` (I1)

### Its form

```json
{
  "type": "qualia:quale",
  "items": "minecraft:iron_ingot",
  "require": [
    { "quale": "mypack:purity", "at_least": 90 }
  ]
}
```

| Key | Meaning |
|---|---|
| `type` | `qualia:quale`, NeoForge's custom-ingredient key [note] |
| `items` | The items it takes: an ID, a `#tag`, or a list of them. Written as the game writes a holder set in JSON (vanilla tag files, NeoForge's own `neoforge:components`), and read by Qualia's own codec into IDs and tag keys (section 1, "Tags") **(choice)** |
| `require` | One or more requirements, every one of which must hold **(choice: AND only)**. Each one names a `quale` and exactly one test key, with its value written as the shape reads data, exactly as `qualia:quale_is` takes it, plus `stored` and `lacks` (section 2). An optional `carrier` is refused here, since the carrier is the item |

**Tests offered:** `at_least`, `at_most` and `exactly` on ordered shapes; `exactly` on every shape; `has` and `lacks` on labels; `stored` on every shape.

**What a stack must be to match:**

1. Not empty.
2. One of `items`.
3. For each requirement, the shape's test passes on the quale's value on the stack. A stack that stores no value reads as the quale's default, as it does everywhere.

**One OR is still possible:** "purity 90 or more, or grit fine" is two recipes, or vanilla's own list form, `[ingredient, ingredient]`, which NeoForge reads as a compound ingredient **(choice: no OR inside one ingredient)**.

### How the test is read

- **It is resolved late, as `qualia:quale_is` is.** A quale file may load after the recipes, since the recipe manager reads before Qualia's own reload listener [note]. So each requirement is resolved against the definitions of the calling side when it is first tested, and the resolved test is kept until the definitions change. Qualia's `QualiaCore` already gives the side by thread.
- **An undeclared quale** makes the requirement fail, with one log line per load. A test the shape refuses (`at_least` on labels, say) is handled the same way, as `quale_is` handles it.
- **Nothing is checked when the recipe is read.** The definitions may not be loaded yet then.
- **`/qualia ingredient check <json>`** reads an ingredient given as text against the server's definitions now and reports each requirement's verdict, for pack makers and the tests.
- **No level, no player and no position are read.** The research note says why a world-dependent test is unsound in an ingredient [note, addendum B].

### What NeoForge gets

- **`isSimple()` is false,** so vanilla's shapeless matching and Create's basin index both reach the real test [note].
- **`getItems()`** gives one example stack per item in `items`, each carrying `qualia:demand` (section 4). For a `#tag`, it gives every item in the tag at that moment.
- **The stream codec** comes from the codec (`IngredientType`'s one-argument constructor), so a client decodes the same JSON fields **(check)**.
- **`equals` and `hashCode`** compare `items` and `require`. Vanilla's `Ingredient.equals` asks the custom ingredient.

### Tags: when their members are read, and an empty tag (the plan's change 1)

- **A `#tag` is read when `getItems()` is first called, and at every `test()`, never when the recipe is read.**
  - The ingredient keeps its `items` as written: IDs and tag keys.
  - It reads a tag through the game's static item and fluid registries: `stack.is(tag)` when testing, the tag's members for the examples.
  - **Why not the game's holder-set codec:** its tag form needs registry access through the data format. KubeJS parses a script's object with plain `JavaOps` (`IngredientWrapper.java:166`, `Ingredient.CODEC.parse(JavaOps.INSTANCE, map)`) [bc], so `#tag` would fail there **(choice)**.
- **No early call meets an unbound tag.**
  - KubeJS binds the registries' tags from its cache at the start of `RecipeManager.apply`, before it posts its recipe event (`RecipeManagerMixin.customRecipesHead`) [bc, the third sketch review]. So when `IngredientComponent.isEmpty` calls `hasNoItems()` for a script's recipe, every tag already has its members.
  - A client decodes its own copies of the recipes after the tags have reached it: in the configuration phase at login, and in the tags packet before the recipe packet at `/reload` [note, addendum A1].
- **The one empty case left is a tag with no members.** **(choice:** the ingredient does what vanilla does**)**:
  - Its examples are NeoForge's own empty-tag stand-in: one `minecraft:barrier` named "Empty Tag: " followed by the tag's ID. NeoForge's `Ingredient.hasNoItems()` counts exactly that stand-in as empty [bc].
  - So KubeJS drops a Qualia recipe with an empty tag, as it drops a vanilla one. A JSON recipe file with an empty tag loads, as a vanilla one does, and matches nothing.
  - Qualia never makes a barrier with that name for any other reason.
  - An `items` list that names some IDs and an empty tag gives the IDs' examples alone **(choice:** Qualia's own; vanilla's compound ingredient would list the IDs and the empty-tag barrier**)**.
- **Fluids alike:** an empty fluid tag gives no example fluids, as an empty vanilla fluid tag does. Create's basin index then never finds the recipe, which matches nothing anyway.
- **Matching never depends on the examples.** `test()` asks the tag at the moment of the test.
- **Three H12 rows** (section 12):
  - a tag in a JSON recipe;
  - a tag through `Qualia.ingredient` in a script;
  - an empty tag in a script: KubeJS drops the recipe, as it does a vanilla one.

### What the example stacks cannot tell a recipe book

- **The examples carry no value,** so `Ingredient.getStackingIds()` lists their items alone.
- **Vanilla's recipe book places by item.** Its "craftable" check and its auto-fill count items through `StackedContents`, by item [note].
- **So the recipe book counts plain ingots towards a graded recipe.** Clicking that recipe moves plain ingots into the grid, which then shows nothing, or the twin's result.
- **EMI's craftable mark and its fill button probably behave the same way,** since EMI compares stacks without their data by default [note]. **(check:** EMI's fill path, at the play stop**)**
- **This is a limit, stated in the docs.** The real match is always the server's, through the ingredient's own test, so nothing is made that should not be.

### Where it works

Every recipe type the research note's table names [note]:

- **vanilla:** shaped and shapeless crafting, the crafter, smelting, blasting, smoking, campfire, smithing and stonecutting;
- **KubeJS:** its `shaped` and `shapeless`;
- **Create:** pressing, milling, crushing, cutting, splashing, haunting, emptying, sandpaper polishing, fan smoking and blasting, deploying and item application, filling, mixing, compacting, mechanical crafting, and the first step of sequenced assembly;
- **Multiblocked2:** its recipes.

By the author's answer, a recipe may demand a grade in any of them, and it gives its ordinary result unless a carry rule keeps a value. The docs name them all, with three limits:

- **Create's sequenced assembly** tests only the first step's ingredient.
- **Create's conversion** is unread.
- **A station that keeps a stack it refuses** still takes it in and holds it [note]: a hopper into a furnace, Create's basin and saw, a Multiblocked2 input. Create's crushing wheels delete an unmatched item.

## 2. The opposite tests, `stored` and `lacks` (I3)

- **`stored`**, `true` or `false`: whether the stack carries a value for the quale at all.
  - `false` is the plain stack.
  - A value equal to the default is never stored, so `"stored": false` is the same as "at the default". The test reads `QualiaCore.isStored`.
  - Offered on every shape **(choice)**, in the ingredient only. `qualia:quale_is` keeps its keys, since `at_most` or `exactly` already says it there for most shapes **(choice)**.
  - **`stored` joins `Shape.RESERVED`,** the names no shape may give a test or write mode (`QualeReader` refuses such a shape when a quale using it loads) [bc]. Without that, a shape a mod registers with a test named `stored` would collide with the ingredient's key **(choice)**. A shape type that already offers a test named `stored` would now be refused. None of Qualia's four does, and the docs' change list says so.
- **`lacks`**, on labels: the stack's set does not hold the label.
  - **It takes one label, never a list (choice).** A list would be ambiguous: `has` with a list means all of them (`LabelsShape`) [bc], so "lacks a list" could mean none of them or not all of them. With one label, `has x` and `lacks x` cover every stack between them. "Lacks both a and b" is two requirements; "lacks one of them" is two recipes.
  - It is added to the labels shape's own tests, so `qualia:quale_is` and an effect file's `when` gain it too.
  - It is an addition; no existing test changes meaning **(choice)**.

**A graded recipe and its plain twin,** as the docs will show them:

```json
{ "type": "qualia:quale", "items": "minecraft:iron_ingot", "require": [{ "quale": "mypack:purity", "at_least": 90 }] }
{ "type": "qualia:quale", "items": "minecraft:iron_ingot", "require": [{ "quale": "mypack:purity", "at_most": 89 }] }
```

- No stack matches both, so the order of recipes never matters, at any station.
- For a labels quale the pair is `has` and `lacks`; for "any value at all" it is `stored: true` and `stored: false`.
- **Two notes for the docs:**
  - Multiblocked2's `priority` can order such a pair instead (I8).
  - With Polymorph, a player at a crafting table, a smithing table or a furnace may pick between two recipes that both match (I9).

## 3. The fluid ingredient, `qualia:fluid_quale` (I2)

```json
{ "type": "qualia:fluid_quale", "fluids": "mypack:molten_iron", "require": [{ "quale": "mypack:purity", "at_least": 90 }] }
```

- **Recipes take it inside NeoForge's sized form.** Create writes it flat, with `amount` beside the fields [note]. Multiblocked2 uses `SizedFluidIngredient`'s flat form too.
- **The same keys as the item ingredient,** with `fluids` (fluid IDs and `#tags`, read as `items` is) in place of `items`.
- **What it gives NeoForge:**
  - It subclasses NeoForge's `FluidIngredient`.
  - `isSimple()` is false.
  - `generateStacks()` lists one `FluidStack` of 1000 mB per fluid named. Create's basin index needs the fluids [note].
  - It carries no marker, since neither viewer draws a component line on a fluid [note] **(choice)**.
  - `equals` and `hashCode` compare the fields.
- **Where it works:** Create's mixing, compacting, basin, filling and any Create recipe with a fluid input, and Multiblocked2's fluid inputs [note]. Vanilla has no fluid recipes.

## 4. The demand marker, `qualia:demand` (I5)

**A second Qualia data component on an item stack, temporary and never saved.**

- **Registered with `networkSynchronized` and no `persistent` codec,** so the game treats it as transient: it is sent in packets and never written to a save [note, addendum A3, bc].
- **Its value** is the ingredient's requirements as written: a list of quale, test and written value. It needs no definitions to build.
- **Only Qualia's ingredient puts it on, and only on the example stacks `getItems()` returns.** Qualia's contract keeps "one data component holds a stack's values", `qualia:values`. The marker holds no value; it holds what a recipe asks for. **(author)** The contract gains a line saying so; the plan's session adds it.

**The tooltip.** Qualia's tooltip listener, in common code as now, also looks for the marker. For each requirement it adds one line through the one formatter (`Lines.demand`, section 8), right under the item's name:

> Purity: 90 or more ▲

- The value is coloured by the band it falls in, with that band's triangle.
- The test reads in words:
  - "or more" (`at_least`), "or less" (`at_most`), "exactly";
  - "with silver" (`has`), "without silver" (`lacks`);
  - "any grade" and "plain" (`stored`): "Purity: any grade" or "Purity: plain".
- With no definitions on the client yet, the line shows the quale's ID and the written value.
- A stack with both the marker and values (none is made so) would show both.

**The leak, settled.** A player in creative mode, or with EMI's cheat mode on, can take an example stack out of the viewer. Such a stack:

- **in every rule,** is a plain item: it stores no qualia value, every quale reads its default, every ingredient and rule treats it as plain, and no carry rule reads the marker;
- **does not stack with plain items of its kind** until the world is next loaded, because stacking compares components, the transient one included;
- **shows its "needs" line** until then;
- **is plain after a save and a load:** leaving and rejoining the world, or a chunk reload for a dropped stack.

**Recommended and taken: leave it, with no stripping (choice).**

- Stripping on every way into an inventory needs a listener on several paths (pick-up, the creative slot packet, commands, containers), and it would still miss some.
- Only a creative or cheating player meets it, and it heals at the next load.
- The docs say so. The play stop checks it.

## 5. Carry rules on the client, `qualia:carry_files` (D2)

- **A third Heddle sync channel,** of the same shape as the other two (`DefinitionsValue`: each file's ID and JSON).
  - The server fills it from the carry rules loaded at each reload.
  - A client reads each file with the carry reader against the client's definitions, lazily, as the effect files are read.
- **Nothing on the client runs a carry rule.** The rules are there to be described.
- **Size:**
  - Heddle asks that a channel stay under 64 KiB, but refuses to send one only past 1,000,000 bytes. A refused value leaves the client with its old one (`SyncChannel`'s javadoc; `suite/heddle/docs/sync.md`) [bc].
  - A carry file is a few hundred bytes, so 64 KiB holds about 150 to 300 of them **(check** with the largest real rule**)**, and the hard limit holds thousands.
  - Past 64 KiB the channel is still sent. It only costs more at each login and `/reload`.
  - Past 1,000,000 bytes Heddle logs an error. The client keeps the rules it last had (none, on a fresh login), so the viewer says nothing new about what recipes keep **(choice:** no splitting in 0.8.0; the docs state both limits**)**.
- **The network version goes to 4** (the author's answer), so a 0.7.0 client cannot join a 0.8.0 server.
  - The ingredient types alone would refuse such a client anyway, since NeoForge syncs the ingredient registries [note].
  - The version says why in one place.

## 6. The EMI plugin (D1, D2, D6)

### Where it lives and how it loads

- **Package `dev.acemagex.qualia.compat.emi.client`:**
  - `compat/emi/` is the optional mod's package (the suite's rule 4).
  - The `client` segment marks client code. `tools/suite.js` already treats any path holding a `client` segment as client code, and a `compat/<mod>/` prefix as that mod's [bc: `checkModJar`, the `common` and `compatOf` tests].
- **EMI joins Qualia's optional mods** in `tools/suite.js` (`optional: { ..., emi: ['dev/emi/emi/'] }`, `compileAgainst: [..., 'emi']`). The build compiles against the installed EMI jar, as it does against Jade's.
  - This is the mod's own build configuration, which the suite's README sends to `tools/suite.js` ("When a rule needs to change (... an optional dependency such as KubeJS or Jade), change `tools/suite.js`").
  - It is not a tooling fix, so it goes on this branch.
  - `neoforge.mods.toml` declares EMI as optional, on the client side.
- **The entry point is one class, `QualiaEmiPlugin`, marked `@EmiEntrypoint`.** EMI finds it in the mods' scan data [note].
  - No Qualia class names it, so without EMI it is never loaded.
  - A dedicated server never loads EMI, so it never loads the plugin.
- **Every method EMI calls is guarded,** as 0.6.1 guards each client listener. A fault is logged once and leaves the recipe drawn as EMI draws it, never a broken reload.
- **A switch in `config/qualia-client.toml`: `recipe_viewer = true`.** With it false the plugin registers nothing. It is read at EMI's reload, so a change applies at the next reload. It is a plain boolean with no list validator: no `List.of` or `Set.of` (the contract's rule).

### What it registers

At each EMI reload, inside `register(EmiRegistry)`:

**1. The recipe index.** For every recipe in the client's recipe manager, Qualia finds its demands without naming any mod.

- **How:**
  - It encodes the recipe with its own serializer's codec (`recipe.getSerializer().codec()`) to JSON, with the client's registry access.
  - It walks the JSON for objects whose `type` is `qualia:quale` or `qualia:fluid_quale`.
  - It reads each one with its own codec.
- **The index:** recipe ID to its demands, each with the items or fluids it names.
- **A recipe whose codec fails to encode** gets no entry and counts toward one summary log line per reload, never one line per recipe.
- **The cost is measured, not guessed (check).** The play stop's log gives the time for the whole pack's recipes.
  - If it passes 250 ms, the walk is limited to recipes whose `getIngredients()` holds a Qualia ingredient, plus the recipe types known to hold fluid ingredients (Create's processing types, Multiblocked2's). That would name no mod's classes, only their type IDs as strings.

**2. The recipe mark (D1, D2).** One recipe decorator (`EmiRegistry.addRecipeDecorator`) [note].

- **Which recipes:** each `EmiRecipe` whose backing recipe's ID (`getBackingRecipe().id()`, the true ID even for JEMI's wrapped Create recipes [note]) has demands in the index, or is the `target` of a carry rule.
- **What it draws:** a small mark in the recipe's top-right corner: the glyph `◆` (U+25C6), drawn as text in Qualia's demand colour, so no texture is needed **(choice)**.
  - The character comes from the translation key `qualia.emi.mark`, whose default is `◆`. A resource pack can change it in its language file, with no code.
  - **The replacement is `*`.** If the play stop shows a box or a blank in the game's default font or in the pack's own font, the default becomes `*`, which every font has (the plan's change 2). Hovering it gives a tooltip:
  - the heading "Needs" and one line per demand, the same `Lines.demand` line as the tooltip, prefixed with the ingredient's item or fluid name (for example "Molten iron: Purity 90 or more ▲");
  - the heading "Keeps" and one line per carry entry, from `Lines.carry` (section 8), for example "Purity: lowest of the raw iron, less 5".
- **Which carry rules count:** only those whose `target` is the ID of a recipe in the client's recipe manager.
  - A carry rule's target may also be a Multiblocked2 machine's or a made-notice process's ID (`carry-rules.md`). Such a rule has no recipe for EMI to show, so it gets no "Keeps" line and no line on an info page **(choice)**.
  - A machine's own screen is where its rule would show, which is not this segment's.
  - The docs state the limit.
- **Why a mark and not lines under the recipe:** a decorator draws inside the recipe's own box, and text added under it would run into the next recipe. The mark adds nothing to the layout **(choice)**.
- **It shows only with EMI's `show-recipe-decorators` setting on.** The pack ships it on [note]. The docs say so for other packs.

**3. The info pages (D6).** One `EmiInfoRecipe` per item that a demand or a carry rule's output names [note]. A carry output given by `#tag` counts every item in it.

- **The text, one block per quale tied to that item** (by a demand on it, or a carry entry writing it):
  - the quale's name in its colour;
  - its `description` if the file has one (section 7);
  - its shape in words (`Lines.shapeSummary`: "a percentage, 0 to 100", "rough, fair, clean", "a number from 0 to 5", "labels: silver, gold");
  - its bands, each range in its colour with its triangle;
  - "Kept only by the pack's own recipes", then one line per recipe that keeps it, giving the result's name and the recipe ID. Only rules whose target is a recipe are listed, as above.
- **The page shows that line openly,** where the item tooltip shows it only under F3+H: a page the player opens on purpose is the place for it (settled, above).
- **A fluid with demands or carry outputs gets no page** **(choice)**. Fluids are not listed in EMI the way items are, and the mark already says everything. The docs say so.

### What it does not do

- **No JEI plugin (D5).**
- **No slot tooltips through EMI's internal widget list (D3).**
- **No separate lookup entries per grade (D4).**

## 7. A quale's `description`

- **An optional key in the quale file:** a text component, as `name` is, for example `"description": { "translate": "quale.mypack.purity.desc" }`.
- **It is shown only on D6's page,** for now **(choice)**.
- **`Quale` gains `description()`,** an `Optional<Component>`. The 0.7.0 constructors stay, each giving an empty description.
- **Format 1 stays,** since a file without the key means the same.
- **The reader refuses** a `description` that is not a text component, naming the file.

## 8. The formatter's new lines

All in `display/Lines.java`, beside the value lines, so one class still builds every qualia line:

- **`demand(Quale, test, written)`:** "Purity: 90 or more ▲". The name in the quale's colour, the separator, the written value in its band's colour with the band's triangle, and the test's words.
  - For `stored`, no value: "Purity: any grade" / "Purity: plain".
  - An undeclared quale: its ID and the written value, dim, as unknown values are drawn today.
- **`carry(CarryRule.Entry)`:** "Purity: lowest of the raw iron, less 5". The parts, in order:
  - the aggregate in words ("lowest of", "highest of", "average of", "amount-weighted average of", "one picked from");
  - the inputs named by item, fluid or tag;
  - `through` in words ("less 5", "plus 3", "through a curve");
  - a fixed value ("set to fine");
  - a `number` formula ("worked out from purity and grit", naming the qualia it reads, never the formula itself).
- **`shapeSummary(Quale)`:** the shape in words, as in section 6.
- **Every word above is a translation key with an English fallback,** as today's lines are. Arguments are only components and plain values (the suite's rule for `Component.translatable`).

## 9. Scripts (I4)

On `Qualia` in KubeJS server scripts:

- **`Qualia.ingredient(items, require)`** gives a vanilla `Ingredient` holding a `qualia:quale`.
  - `items`: an ID, a `#tag` or an array.
  - `require`: an object or an array of objects, as in JSON.
  - It works wherever KubeJS takes an ingredient. The object form `{type: 'qualia:quale', ...}` works there too [note].
- **`Qualia.fluidIngredient(fluids, require)`** gives a NeoForge `FluidIngredient`. **`Qualia.sizedFluid(fluids, require, amount)`** gives a `SizedFluidIngredient`, which KubeJS Create's fluid inputs and Multiblocked2's `inputFluids` take as an object [note].
  - KubeJS reads no plain object as a fluid ingredient [note], so these are the only way in for fluids from a script.
  - The raw-JSON route through `event.custom` (I10) stays possible, and is not documented as a way in.
- **Both check their arguments when the script runs.** A bad item, fluid or test key throws, with the script's line, and the recipe is not added. The quale itself is checked late, as above.

## 10. Worked examples

**A crafting recipe that needs an ingot of purity 90 or more, and keeps the purity on its result.** In a KubeJS server script, with the recipe ID in the pack's namespace:

```js
ServerEvents.recipes(event => {
  event.shaped('minecraft:iron_block', ['III', 'III', 'III'], {
    I: Qualia.ingredient('minecraft:iron_ingot', { quale: 'mypack:purity', at_least: 90 })
  }).id('mypack:pure_iron_block').modifyResult('mypack:pure_iron_block')
})
ServerEvents.modifyRecipeResult('mypack:pure_iron_block', event => {
  event.success(Qualia.carry('mypack:pure_iron_block', event.grid, event.item))
})
```

with the carry rule `data/mypack/qualia/carry/pure_iron_block.json`:

```json
{ "format": 1, "target": "mypack:pure_iron_block",
  "carry": [{ "quale": "mypack:purity", "from": ["minecraft:iron_ingot"], "aggregate": "lowest", "to": ["minecraft:iron_block"] }] }
```

**The same recipe beside the ordinary one, for plain ingots.** A second recipe in the same event:

```js
event.shaped('minecraft:iron_block', ['III', 'III', 'III'], {
  I: Qualia.ingredient('minecraft:iron_ingot', { quale: 'mypack:purity', at_most: 89 })
}).id('mypack:iron_block')
```

- Vanilla's own `minecraft:iron_block` recipe takes any ingot, so a pack with a graded pair removes it (`event.remove({ id: 'minecraft:iron_block' })`). Otherwise it can still win the first match for a pure ingot and give a plain block.
- Nine ingots of 95 make a block of purity 95; nine of 70 make a plain block.
- **Mixed ingots** (eight of 95 and one of 70) match neither: the graded recipe needs every slot at 90 or more, and the twin every slot at 89 or less.
- **The pack makers' page (`recipes.md`, new) carries this case, with the third recipe written out** (the plan's change 3). It is the first thing a pack maker will hit.
  - **The third recipe is shapeless:** one ingot of purity 89 or less, and eight of any grade, into a plain block.

    ```js
    event.shapeless('minecraft:iron_block', [
      Qualia.ingredient('minecraft:iron_ingot', { quale: 'mypack:purity', at_most: 89 }),
      'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot',
      'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot'
    ]).id('mypack:iron_block_mixed')
    ```

  - **It never matches together with the graded recipe.** The graded one needs every ingot at 90 or more; this one needs at least one at 89 or less.
  - **The player need not place the low ingot anywhere in particular.** The recipe is not simple, so NeoForge's matcher tries every arrangement (`ShapelessRecipe` calls `RecipeMatcher.findMatches`) [note, bc].
  - **It also covers the twin's case** (all nine at 89 or less, or plain), with the same plain block, so a pack with this recipe may drop the twin.
  - **What the page warns against:** a plain shaped recipe of nine ordinary ingots. It matches nine pure ingots too, so it and the graded recipe both match, and the station picks either.

**A fluid step that needs a fluid of a grade.** A Create mixing recipe:

```js
event.recipes.create.mixing('mypack:steel_ingot', [
  'minecraft:coal',
  Qualia.sizedFluid('mypack:molten_iron', { quale: 'mypack:purity', at_least: 80 }, 250)
]).heated().id('mypack:fine_steel')
```

and the same in a Multiblocked2 recipe, with `.inputFluids(Qualia.sizedFluid(...))`.

**What a player sees in EMI:**

- **The block recipe:**
  - The ingot slots show iron ingots whose tooltip reads "Purity: 90 or more ▲" under the name.
  - A `◆` mark in the corner; its tooltip reads "Needs: Iron ingot: Purity 90 or more ▲" and "Keeps: Purity: lowest of the iron ingots".
- **The twin:** the slots read "Purity: 89 or less". Its mark says only "Needs".
- **The mixing recipe** (drawn by Create's JEI category through JEMI):
  - The fluid slot shows molten iron, with no line, as EMI draws fluids.
  - The mark's tooltip reads "Needs: Molten iron: Purity 80 or more ▲".
  - With no carry rule there is no "Keeps": the steel comes out plain.
- **The iron ingot's info page:** Purity's name in its colour, its description, "a percentage, 0 to 100", its bands, and "Kept only by the pack's own recipes: Block of iron (`mypack:pure_iron_block`)".

## 10a. The public surface, and what stays internal

**Added to `dev.acemagex.qualia.api`:**

- **`QualiaApi.ingredient(List<String> items, List<JsonObject> require)`,** returning a vanilla `Ingredient`, and **`QualiaApi.fluidIngredient(List<String> fluids, List<JsonObject> require)`,** returning a NeoForge `FluidIngredient`.
  - The members are written as in a recipe: IDs and `#tags`. No `HolderSet` is taken, so code, scripts and data all go through the same codec.
  - A fault throws `IllegalArgumentException`, naming it.
  - Each requirement is the JSON object a recipe writes.
  - Their signatures name only game and NeoForge types, so no Qualia class reaches another mod through them.
- **`Quale.description()`**, an `Optional<Component>`, with a constructor overload taking it. The 0.7.0 constructors stay.
- **`Shape.RESERVED` gains `"stored"`.** It is a constant of the `api` package, so a change other mods' shapes can see; section 2 gives the reason.

**Internal (`dev.acemagex.qualia.recipe`, a new package), registered by Qualia and named by no other mod:**

- **`QualeIngredient` (implements `ICustomIngredient`) and `QualeFluidIngredient` (extends `FluidIngredient`).**
  - Their types are registered through NeoForge's `DeferredRegister`s for `NeoForgeRegistries.INGREDIENT_TYPES` and `FLUID_INGREDIENT_TYPES`, as `qualia:quale` and `qualia:fluid_quale`.
  - Another mod reaches them by those IDs in data, or through the two `QualiaApi` methods.
- **`Demand`,** a record of a quale ID, a test name and the value as written. **`Demands`** is a list of them: the value type of the marker.
  - The component type `qualia:demand` is registered in Qualia's existing `DataComponentType` register, beside `qualia:values`.
  - **Other mods do not read `qualia:demand`** **(choice)**. Its value type is internal, and its only reader is Qualia's tooltip. A mod that wants a demand's words gets them from the item's tooltip, as Jade does.
- **The recipe index, the decorator and the info pages:** in `compat/emi/client/`, as in section 6.
- **The carry channel's reader:** in `carry/`.

**Unchanged:** no other class of the `api` package changes signature.

## 11. Nothing in 0.7.0 changes

Every 0.7.0 file loads and means the same:

- A quale file may now also carry `description`.
- The labels shape gains a `lacks` test.
- `qualia:quale_is` and effect files' `when` accept `lacks` on labels and nothing else new.
- One thing can now be refused that loaded before: a shape type offering a test or write mode named `stored`, now a reserved name. None of Qualia's own shapes does.

Every public signature stays. The additions are:

- `Quale.description()`, with the old constructors kept;
- `QualiaApi.ingredient` and `fluidIngredient` (Java twins of the script helpers, for other mods' data generation) **(choice)**.

The stored form of values is untouched. `qualia:demand` is never saved, so no world holds it. Without Qualia, a recipe using its ingredients does not parse and is dropped with an error. A pack that may run without Qualia wraps such a recipe in `neoforge:conditions` with `neoforge:mod_loaded`; the docs show it. The network version is 4. Qualia depends on Heddle 0.5 as before, and gains EMI as an optional, client-side dependency.

## 12. Tests

### Plain Java (no game)

- **`IngredientReaderTest`:** each form is read (one ID, a tag, a list; one requirement, several). Each refusal names its fault: no `require`, a requirement with no test or with two, `carrier` given, an unknown key. Equality and hash by fields.
- **`DemandTest`:** a requirement resolved against a set of definitions:
  - `at_least`, `at_most` and `exactly` on each ordered shape;
  - `has` and `lacks` on labels;
  - `stored` both ways, with a stack at the default reading as not stored;
  - an undeclared quale failing;
  - `at_least` on labels failing, with its reason.
- **`DemandMarkerTest`:** the marker's codec round trip, and that its type has no persistent codec (transient).
- **`LinesDemandTest`, `LinesCarryTest`, `ShapeSummaryTest`:** the words for each test, aggregate, `through` and shape, with names given as translation keys (`suite/README.md`, the rule on parsing text in tests).
- **`RecipeIndexTest`:** the JSON walk finds Qualia ingredients nested at any depth (Create's flat fluid form, Multiblocked2's `inputs` map, a list), and skips everything else.
- **The first-load tests (the brief's rule):**
  - **`client/ClientConfigTest`,** 0.6.1's first-load test, extended to `recipe_viewer`: the client config builds its defaults from nothing, as at a first launch.
  - **`EmiPluginFirstLoadTest`:** loads `QualiaEmiPlugin` and calls `register` with a stand-in `EmiRegistry` made with `java.lang.reflect.Proxy`, which records the calls, and an empty recipe list. It must not throw, and it registers one decorator. With `recipe_viewer = false` it registers nothing. A fault thrown inside is caught and logged, not passed on. The test compiles against the installed EMI jar, as the main code does.
  - **The tooltip listener's demand branch,** run on a stack with the marker and no level, adds nothing and does not throw. It runs in common code on both sides.

### In the game: H12, headless

`tests/h12_qualia_recipes.js`, module H, one fact a row, through commands and scripts, read through Brigadier.

- **Test data on the pack's side:**
  - **Quale files,** `minecraft/kubejs/data/faetouched/qualia/quale/`:
    - `h12_purity.json`: a percentage, on items and fluids, default 0, with bands and a `description`. A plain stack reads 0, so it meets the twin's `at_most 89`;
    - `h12_grit.json`: levels coarse and fine, on items;
    - `h12_marks.json`: labels silver and gold, on items;
    - `h12_bad_description.json`: a `description` that is a number, to be refused.
  - **One carry rule,** `.../carry/h12_block.json`: the block keeps the lowest purity of its ingots.
  - **The recipes,** written by `server_scripts/test_world/h12_recipes.js` behind the suite test gate, as H4's are:

    | ID | What it is |
    |---|---|
    | `faetouched:h12_block` | Shaped: nine iron ingots of purity ≥ 90 into a block of iron, with the carry rule |
    | `faetouched:h12_block_plain` | Shaped: the twin, ≤ 89 |
    | `faetouched:h12_nuggets` | Shapeless: one ingot of purity ≥ 90 into iron nuggets |
    | `faetouched:h12_smelt` | Smelting: raw iron of grit `exactly` fine into an iron ingot |
    | `faetouched:h12_smith` | Smithing transform: base needs purity ≥ 90 |
    | `faetouched:h12_cut` | Stonecutting: input needs purity ≥ 90 |
    | `faetouched:h12_marked` | Shapeless, `has` silver |
    | `faetouched:h12_unmarked` | Shapeless, `lacks` silver |
    | `faetouched:h12_any` | Shapeless, `stored: true` |
    | `faetouched:h12_none` | Shapeless, `stored: false` |
    | `faetouched:h12_press` | Create pressing: an iron ingot of purity ≥ 90 |
    | `faetouched:h12_mix` | Create mixing: coal plus 250 mB of `minecraft:water` of purity ≥ 80 into charcoal |
    | `faetouched:h12_fill` | Create filling: coal and 250 mB of `minecraft:water` of purity ≥ 80 into charcoal. Coal has no fluid handler, and none of Create's own 20 filling recipes takes it [bc], so Create's generic filling cannot stand in for the recipe |
    | `faetouched:h12_machine` | H4's Multiblocked2 test machine: a graded raw iron and graded water |

  - **One JSON recipe file,** `minecraft/kubejs/data/faetouched/recipe/h12_json_smelt.json`.
  - **The item, fluid and recipe-type IDs** are confirmed in `reference/dumps` [bc]: `minecraft:iron_ingot`, `iron_block`, `iron_nugget`, `raw_iron`, `coal`, `charcoal`, `water`, `create:pressing`, `mixing` and `filling`. The ingredients' variety is in their requirements, not their items.
- **Each ID no registry holds goes into `tools/headless-test.json`'s `ignoreIds`** with its line.
- **Matches are read** with `RecipeManager.getRecipeFor(type, input, level)` from the test's script, unless a row says it runs a real station.

| Row | The fact |
|---|---|
| check | `/qualia ingredient check` reads a good ingredient (every requirement passing on a graded stack) and reports a requirement naming an undeclared quale as failing |
| shaped | a vanilla shaped recipe needing purity ≥ 90 matches a 95 ingot grid, and not a 70 or plain grid |
| shapeless | the same, shapeless (the non-simple path) |
| smelting | a smelting recipe needing grit `exactly` fine matches fine ore, not coarse; a real furnace given fine ore smelts it to a plain ingot |
| json | the JSON recipe file with a `qualia:quale` ingredient loads and matches, so the type parses outside KubeJS |
| smithing | a smithing transform whose base needs a grade matches only the graded base |
| stonecutting | a stonecutting recipe needing a grade matches only the graded input |
| twin | with the graded recipe (≥ 90) and its twin (≤ 89): 95 finds the graded recipe, 89 and a plain ingot find the twin, and 90 the graded one |
| labels | `has` and `lacks` on a labels quale each pick their own recipe; `lacks` also works in a `qualia:quale_is` rule (`/heddle` test command) |
| stored | `stored: false` matches a plain stack and one set to the default; `stored: true` matches a graded one |
| create press | a Create pressing recipe needing a grade matches only the graded input (`getRecipeFor` on `create:pressing`) |
| create mix | a real basin under a real mixer, turned by a creative motor (**check:** the layout from Create's own test structures), with coal and 250 mB of water (`faetouched:h12_mix`): water of purity 85 makes charcoal; plain water does not, within the test's wait |
| create fill | for coal and `faetouched:h12_fill`: `FillingBySpout.getRequiredAmountForItem(level, stack, fluid)`, which takes the fluid, gives 250 for water of purity 85 and none for plain water. (`canItemBeFilled` takes no fluid, so it cannot tell the two apart.) **Check:** callable from a script |
| mbd2 | H4's test machine with an `h12_` recipe needing a graded item and a graded fluid runs with both graded, and waits with either plain |
| script helpers | `Qualia.ingredient`, `fluidIngredient` and `sizedFluid` give ingredients that pass and fail as their JSON twins do (the recipes above are written with them; this row checks a bad argument throws) |
| examples | a `qualia:quale` ingredient's `getItems()` gives one stack per item, each with `qualia:demand` and no `qualia:values`; a fluid ingredient's stacks list its fluids |
| tag, json | a JSON recipe file whose ingredient names `#c:ingots/iron` (in `reference/dumps/tag-names.txt`) with purity ≥ 90 matches a graded iron ingot and not a plain one; its `getItems()`, read after the load, lists the tag's items with the marker |
| tag, script | the same through `Qualia.ingredient('#c:ingots/iron', ...)` in `h12_recipes.js`: the recipe exists after the load, matches the graded ingot, and lists the tag's items |
| tag, empty | a script recipe through `Qualia.ingredient('#faetouched:h12_empty', ...)`, a tag the test data declares with no members (`minecraft/kubejs/data/faetouched/tags/item/h12_empty.json`, `"values": []`; its ID in `tools/headless-test.json`'s `ignoreIds`): KubeJS drops it, as it drops a vanilla recipe with an empty tag, and logs its "Failed to create" error, which the run expects; the recipe does not exist after the load |
| marker not saved | a stack carrying `qualia:demand`, saved to NBT and read back (`ItemStack.save`/`parse` from the script), comes back without it |
| tooltip line | the tooltip of an example stack, asked on the server with a level (as H4's tooltip row does), holds "or more" with the quale's name |
| carry channel | the server's `qualia:carry_files` value holds the `h12_` carry file (`/qualia carry channel` gives the count; **choice:** a new command beside `/qualia carry`) |
| description | an `h12_` quale with a `description` loads; one whose `description` is a number is refused, naming its file |

**Not headless, and why:**

- Everything EMI draws: the mark, its tooltip and the info pages. EMI is client-only.
- A client's decoding of the ingredient: the row "examples" covers the server's side, and the play stop covers the client's.
- The marker's leak through creative mode.

These are the play stop's.

- H1 to H11 keep passing.
- `node tools/suite.js check`, `mutants`, `server --bare` and `server` keep passing.
- `server --bare` checks the mod list is still exactly `heddle`, `minecraft`, `neoforge` and `qualia`: EMI is optional and absent there.

### For the eye: the play stop

`/test watch start H12` in a single-player test world, then the steps below. The report gives the full script.

All on H12's recipes, which exist only while the suite test gate is open: the test world's run opens it.

1. **An item demand's slot:** in EMI, open the recipes of the block of iron and find `faetouched:h12_block` (EMI shows recipe IDs in this pack). The ingot slots read "H12 purity: 90 or more ▲" under the name, and `faetouched:h12_block_plain`'s read "89 or less".
2. **The mark:** hover the `◆`:
   - on `faetouched:h12_block` ("Needs" and "Keeps": "H12 purity: lowest of the iron ingots");
   - on the twin ("Needs" only);
   - on the Create mixing recipe `faetouched:h12_mix`, drawn by Create's category through JEMI (the water's demand).
3. **A fluid demand:** on `faetouched:h12_mix`, the water slot draws no line, and the mark gives "Water: H12 purity 80 or more ▲".
4. **The info page:** open the iron ingot's info page. H12 purity's name in its colour, its description, "a percentage, 0 to 100", its bands, and "Kept only by the pack's own recipes: Block of iron (`faetouched:h12_block`)".
5. **The marker's leak:** in creative, take an example ingot from `faetouched:h12_block`'s slot. Its tooltip shows the "needs" line, and it does not stack with a plain ingot. Leave the world and rejoin: it is a plain ingot that stacks.
6. **The recipe book's limit:** with nine plain ingots in your inventory, click `faetouched:h12_block` in the vanilla recipe book. The plain ingots move in and the result shows the twin's block, as section 1 states. Then try EMI's fill button (+) on the same recipe and note what it does (the **check** in section 1).
7. **The switch:** set `recipe_viewer = false` in `config/qualia-client.toml` and reload EMI. No marks, no pages. The slot tooltips still show the demand, since they come from the marker, not from EMI.
8. **The log:** read the plugin's one line for the recipe index's time and how many recipes it could not index, by mod.
   - The line names the mods whose recipes failed, with a count each.
   - The report states the time on the whole pack, the count, and the mods (the plan's change 4).
9. **The glyph:** the `◆` draws as a diamond, not a box or a blank, in the game's default font and with the pack's font resource pack on, if it ships one. If it draws a box, the default becomes `*` (section 6).

**Ending:** the author's judgment of the text and the mark.

**Not launched on a client** until the play stop. The report says so plainly until then.

**Test files to take out before a release:** the `h12_` quales, carry files, recipe file and recipe script, the test world's H12, and H12's lines in `tools/headless-test.json`.

## 13. Choices

1. Requirements are ANDed in one ingredient; OR is two recipes or vanilla's list form.
2. `items` and `fluids` are written as holder sets are in JSON (an ID, a `#tag` or a list), and read by Qualia's own codec into IDs and tag keys.
3. `carrier` is refused in a requirement.
4. Requirements are resolved late, on the calling side, and kept until the definitions change. An undeclared quale or a refused test fails the requirement, with one log line per load.
5. `stored` is a test of the ingredient only. `lacks` joins the labels shape's tests everywhere.
6. Fluid example stacks are 1000 mB and carry no marker.
7. The marker is left on stacks taken from the viewer: no stripping.
8. The carry channel is not split. Past 64 KiB it is still sent; past 1,000,000 bytes Heddle refuses it. The docs give both limits.
9. The EMI plugin lives in `compat/emi/client/`, behind a `recipe_viewer` switch, every call guarded.
10. The recipe index encodes every recipe through its codec, timed. The narrower walk applies if it passes 250 ms.
11. A mark with a tooltip, not lines under the recipe. The glyph `◆`, drawn as text, needs no texture.
12. Info pages for items only.
13. `description` is shown on D6's page only, for now.
14. `QualiaApi.ingredient` and `fluidIngredient` are added for other mods.
15. `/qualia ingredient check` and `/qualia carry channel` are added for pack makers and the tests.
16. Vanilla's own recipe beside a graded pair is the pack's to remove, as the docs show.
17. `lacks` takes one label, never a list.
18. `stored` joins `Shape.RESERVED`.
19. A carry rule whose target is not a recipe (a machine's or a process's ID) gets no "Keeps" line and no info-page line.
20. The recipe book and, probably, EMI's fill button count plain stacks towards a graded recipe: a stated limit, not fixed.
21. The ingredient classes and the marker's value type are internal. Other mods reach the ingredients through their IDs or `QualiaApi`, and read no `qualia:demand`.
22. A tag is read when the examples are first asked for and at every test, through the static registries, not the game's holder-set codec. An empty tag gives NeoForge's own empty-tag stand-in, so KubeJS drops the recipe as it drops a vanilla one.
23. The mark's character is a translation key, defaulting to `◆`, with `*` as the replacement the play stop decides on.

**Agreed by the plan's session** (2026-12-03) at `8ed87ec0`, with four changes, folded in above:

1. tags, and the empty-list defect;
2. the glyph and its fallback;
3. mixed grids on the pack makers' page;
4. the recipe index's measurements in the report.

Also accepted by the plan's session, which is telling the author:

- the mark in place of lines under the recipe;
- info pages for items only;
- no "Keeps" line for a carry rule aimed at a machine or a process;
- the recipe book's limit;
- `stored` reserved as a test name.

## 14. For the plan's session

- **Heddle:** nothing needed. The third channel uses `SyncChannel` as built.
- **For the contract (`knowledge/apis/suite-qualia.md`):**
  - "One data component on the stack" gains: "and a temporary one, `qualia:demand`, on the example stacks recipe viewers show, never saved".
  - "Where qualia are lost" stays as it is.
- **Two questions the build answers first:**
  - the Create mixing row's layout (**check**);
  - the recipe index's time on the whole pack (**check**, at the play stop).

## 15. As built: where the build departs from this page

Recorded as the build went; the report gives the full list with the reasons.

- **`QualiaApi.ingredient` and `fluidIngredient` take `List<String>` members** (IDs and `#tags`), as section 10a already says; no `HolderSet`.
- **The two ingredient types have explicit network codecs** (the members as written and the requirements as JSON text). The one-argument type constructor's default went through NBT, which has no booleans, so `"stored": true` came back as a byte; `Demand.read` also takes 1 and 0 for `stored` (the review of `698c9e9e`).
- **`qualia:demand` is registered in Qualia's component register,** as section 10a says; the two ingredient types in a register of their own, `recipe/QualiaRecipes`.
- **H12's data and rows differ from section 12 in these places:**
  - `h12_bad_description.json` is gone: a data file refused on purpose would add a refusal to every launch of the pack, since the data is not gated. `description refused` checks a quale given as text; `description` reads `h12_purity.json`'s through `QualiaApi.quale`.
  - `tag, empty` asks the ingredient (NeoForge's empty-tag stand-in, `hasNoItems()`), and writes no recipe. KubeJS logs a dropped recipe as an error, which fails the headless tool's "KubeJS loads without errors" check, and the tool has no list of expected errors (a tooling note in the report).
  - **Every match is read with `getRecipesFor`** (every recipe that matches), not `getRecipeFor`: the pack has nineteen other stonecutting recipes on iron ingots, and vanilla's smelting of raw iron also takes fine raw iron, so the first match depends on a hash map's order.
  - `create mix` calls Create's own `BasinRecipe.match` on a real basin, with no mixer or motor: it is the code a running mixer calls to decide, and it needs no kinetic setup. The **check** about the layout is therefore not needed.
  - `smelting` reads the match only; the real furnace run is dropped (a furnace calls the same `matches` through the recipe manager).
  - The Multiblocked2 row uses a new test machine, `faetouched:h12_machine` (an item input, a **fluid input** and an item output), since H4's machine has no fluid input.
  - `h12_press` takes raw iron, since Create already presses iron ingots into sheets.

### 0.8.1, after the play stop (2026-12-03)

- **The index reads item demands from `getIngredients()`** (NeoForge's `Ingredient.getCustomIngredient()`), and walks the encoded recipe only for fluids and anything a type keeps outside its ingredient list. Section 6's plan, encoding every recipe with its codec, fails on a client for every recipe built on a shaped pattern: vanilla's `ShapedRecipePattern` keeps its key and pattern only when read from JSON, and refuses to encode a network copy ("Cannot encode unpacked recipe"). That cost 7,506 of the play stop's 17,436 recipes, the H12 block and its twin among them. The recipe types hit are shaped kinds only (`minecraft:crafting_shaped`, `kubejs:shaped`, `create:mechanical_crafting` and a few mods' variants), all item-only, so no fluid demand is known to hide there; the log line names each type it could not encode. The index moved to the common `recipe` package, so `/qualia recipe index|demands [network]` builds it on a server, on copies passed through the network codec; four H12 rows use it. **Control:** the same H12 run with the direct route switched off fails the shaped and twin rows and finds 15 recipes with demands, the play stop's own count.
- **The mark is placed clear of slots** (section 7 put it in a fixed top-right spot, which on a smithing recipe is the output slot; the slot's tooltip wins). EMI's public API (1.1.24) has no way to learn where a recipe's slots are or to give a tooltip priority: `WidgetHolder` only adds widgets, and `RecipeScreen` shows the tooltip of the first widget in insertion order whose bounds hold the mouse, while decorators are always added after the recipe's own widgets. So the plugin reads EMI's internal `WidgetGroup.widgets` (a public field), the one exception to D3's rule against EMI's internals, accepted by the plan's session because it fails soft: any other holder or a fault leaves the mark in the top-right spot and logs once "slot bounds unavailable, mark at the default spot"; `/qualialook recipe <id>` says whether the bounds were read.
- **`/qualialook recipe <id>`** (client) says whether the client holds a recipe, its demands in the index, whether it gets a mark, and every EMI recipe backed by it with its EMI ID and category, so a recipe shown under JEMI's rewritten ID (`jei:/faetouched/h12_mix`) can be found.

### The review round (B-114, 2026-12-04)

- **The marker's leak** (section 12's play stop step): EMI gives no stack from a recipe's slots in this pack (the author, 2026-12-04), so the leak this page described cannot happen through EMI; through any other viewer or mod it stays untried. The marker is never saved.
