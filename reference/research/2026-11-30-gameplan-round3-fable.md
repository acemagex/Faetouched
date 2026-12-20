# Gameplan, third round: Claude Fable 5.2 reviews the plan as the author changed it (2026-11-30)

A research note, not a decision.

Marks: **[checked]** means read in a jar or file during this review (section 5 says which); **[unverified]** means reasoned or remembered, not read. Nothing was run in game. "The plan" is `knowledge/proposals/systems-suite-gameplan.md` as it stood at commit `d07dbd9`.

## Verdict

**Ready to start phase 0 with the named changes (section 7).** The author's calls hold together. What they left undrawn is contract work that belongs in phase 0 anyway; none of it needs a call reversed, and none of it should be discovered in phase 1 code.

## The five findings that matter most

1. **"No rounding" cannot mean "no stored precision", and the plan currently says it does.** A percentage or a number must be stored as something. Stored as a raw fraction, two ingots that both read "71%" can differ in a far decimal and never stack, and a weighted-average combine produces such values on every merge. That is not the stall the author accepted (71 against 72); it is two things that look identical and are not. Each shape must declare its stored form (whole percent, tenths, so many decimals, as whole numbers underneath), and every score and combine must land on it by one stated rule. This is the shape's definition, which the author asked for, and it is the tool a pack maker uses to "design around" the stall. The session's reading 5 went further than the author did.
2. **A value equal to its quale's default must never be stored.** "Missing means the default" makes a stack with no value and a stack carrying the default identical in meaning and different to every slot, belt, tank and filter. Qualia must strip a value equal to the default and drop the component when it is empty, on items and fluids alike. Without this, the builder's floor ("the full count at the lowest level") hands a new player ore that will not stack with ordinary ore.
3. **Nothing says what a shape must supply, and five parts of the plan depend on it.** Heddle's numbers registry returns a quantity; a score "sets a value"; quests and the market ask "this or better"; a combine averages; a tooltip shows. Each needs the shape to give: a stored form, an order, a reading as a number, a way back from a number, a default, the combine rules it allows, and a display. That contract is Qualia's public interface. Write it on paper in phase 0.
4. **A held chunk does not run a process that does not tick, and a non-ticking hold does not run the gas.** Hand and Hearth's blocks are settled on load by design, so holding a gas site's chunks changes nothing unless the site is also stepped in real time while held. A gas-coupled process needs three modes (settled, live, frozen) and one owner for the hold. Separately **[checked]**: random ticks reach a forced chunk only when the ticket is the *ticking* kind, and the script gas engine rebuilds its queue from random ticks and treats a chunk that does not tick as solid.
5. **"KubeJS stays optional" is true for loading and false for use** in Hand and Hearth and Haft and Helm: with no blocks or items in the mods and a datapack unable to add any, a pack without KubeJS can declare nothing for them. Say so per mod, and keep the block-kind classes free of KubeJS types so a second front end (a startup folder of definitions, the way Multiblocked2 reads its machines) can be added without changing them. The same honesty is owed to "every mod depends on Heddle and no other suite mod": one Create compatibility mod carrying Effluvia's Create half and Qualia's hooks breaks it.

Close behind: a stint with optional steps has no stated ending (section 2); a knack slot has no rule for two sources (section 2); "lowest" and "highest" are degenerate combine rules for a gas (section 2); buckets and the world strip a fluid's qualia **[checked]**; and a grade has somewhere to go before phase 4, because Multiblocked2 is one of "our own places" and exists today (section 2).

The plan's central claim of fact is **true [checked]**: an ordinary ingredient ignores item data, and so does an ordinary fluid ingredient, in vanilla, Create 6.0.10 and Multiblocked2 21.1.3.

## 1. Consistency

Lines that still assume something reversed, or that now contradict each other. Line numbers are the gameplan's.

| # | Where | Quote | Problem |
|---|---|---|---|
| 1 | 116, 168 | "One class, about ten registered items by verb"; "one class and about ten items by verb" | Against decision 9, "no blocks or items are defined inside the mods". Either the pack's script registers them with the mod's class, or decision 9 has an exception. Say which. |
| 2 | 172, 258 | "a stint can always be finished with no skill for the full count at the lowest level" | "Level" is one shape among several now. It should read "at each quale's default", which with finding 2 means plain, stackable ore. |
| 3 | 141 | "any recipe without a variant makes a fresh stack"; "plain, good, fine" | Variant wording survives the removal of variants; the reason still holds if "variant" becomes "carry rule". "A missing quality" should be "a missing quale". |
| 4 | 88, 91 | Numbers: "A quantity ... a quale on a stack"; "An unknown type is false, zero or nothing" | A levels quale is not a quantity until the shape says how to read it as one (finding 3). And a known quale missing from a stack must read as its default, not zero; the line only covers unknown types but will be read as covering both. |
| 5 | 177 against 193 | "A stint completes when its required steps are resolved" against "the yield goes to whoever completes the last stage" | With an optional step after the last required one these name two different moments and two different players. See section 2, stint steps. |
| 6 | 179 against 185, 195 | "a stint can always be finished with no skill" against "whatever consequences a failure is designed to cause" | Both are the author's. They agree only if, on ore, a failure may lower values and never the count or the vein. That is a rule for the pack's stint data, and the plan should state it beside the floor. |
| 7 | 102 against 240, 250 | "an emission carries its qualia and a reading of a cell returns them" against the port arriving in phase 3 | From phase 1 until the port, the script engine answers the interface and stores nothing. The interface must say what a reading returns then: the default, flagged "not stored". |
| 8 | 79 against 118 | "Every mod depends on Heddle and on no other suite mod" against "Its Create half ... belongs with Create compatibility" | A single Create compatibility mod that holds Effluvia's Create half and Qualia's hooks depends on two suite mods. See section 4. |
| 9 | 136 | "our own places (Hand and Hearth, a stint, a Multiblocked2 script, a KubeJS callback)" beside "the crafting grid ... give plain results" | "A KubeJS callback" has no host named. If it may hang on a crafting recipe of the pack's own, the grid is not always plain. Question 1 in section 8. |
| 10 | 132 | "values that vary with time" kept | Undefined against the new calls: how two time-varying values combine in a tank, and that two stacks differing only in start time never stack. Restrict to kinds that do not merge, or define combine as "evaluate both now, combine, restart". |
| 11 | 99 | "five friends, no anti-cheat" | Against decision 10. A published mod needs the bound on client timing as a setting, with this pack's loose value as its choice. |
| 12 | 143, 286 against 115, 136, 220 | "until a metal process of the pack's own exists (phase 4), a grade on ore pays only where something takes the ore itself" | Overstated: a Multiblocked2 machine is one of "our own places" and can exist in phase 2b. See section 2, a grade with nowhere to go. |
| 13 | 166 | "there is a plain item that puts a knack on a tool" | Fine only as the pack's item, declared in its script and calling Knack's outcome. Worth four words, since phase 2a lists it under Knack. |
| 14 | 236 | Phase 1: "on items and fluids" | No fluid process of the pack's own exists before phase 3, so phase 1 can prove the component and the combine on a fluid stack and nothing more. Say so, or phase 1 looks unfinished when it is done. |
| 15 | 4, 38 | The description and "Third version, converged ... no third round is needed" | Accurate history, but the first thing read. After the merge the opening should say what the plan is now. |

Not contradictions, checked and consistent: props (109 against 194); phase 1's play stop against the spike's first row; the Better Combat switch; decision 16's ledger.

## 2. Consequences

### A grade with nowhere to go

It has somewhere to go, and the order does not change. Three places can pay in phase 2b, none of them new:

- **The market and quests**, the pack's own scripts, paying by "this or better". This needs the order from finding 3 and the condition "a quale at least X on this stack" in Heddle.
- **A Multiblocked2 machine with a carry rule in its script.** It is named as one of "our own places", it exists now, and decision 0013 makes it the home of anything recipe-shaped. A crude smelter that carries purity from ore to ingot is a pack recipe and an afternoon, *if* the spike row "does a Multiblocked2 script write qualia on an output" passes. Its matching of inputs is ordinary **[checked]**; its outputs are copies of the recipe's own stacks **[checked]**, so writing a value needs a script hook on the finished recipe **[unverified]**.
- **The ore itself as a stint's or a knack's input** later.

So: move that Multiblocked2 spike row to the top, beside the first row, and name the phase 2b payer as "the market, and a Multiblocked2 smelter if the row passes". If the row fails, the fallback is not phase 4; it is Hand and Hearth's simplest block kind (the vessel) pulled to the front of phase 3. "Release 1: graded ore" is then honest either way.

What does change: the player-facing rule. "A furnace gives plain metal, the bloomery keeps the grade" must be taught, and the tooltip line in the plan is the right place.

### Free shapes with no rounding

Beyond storage and the stalled slot:

- **A stint's harvest must be one value per quale for the whole yield.** Twenty ore at twenty values is twenty stacks from one vein, and nothing the author said asks for it. State it: a stint resolves to one value per quale; every unit of the yield carries it.
- **Several units of one input at different values.** One slot always holds one value, so the case is several slots (three iron in a grid, two tanks). A carry rule therefore needs an **aggregate over the inputs it reads** (lowest, mean, weighted by amount) even for kinds that never merge. This is not the quale's combine rule, though it can default to it. The carry rule format lacks it.
- **Equality of fractions**: finding 1. Store whole numbers.
- **"At least" for quests, the market and filters**: needs the shape's order. FTB Quests' own matching (none, fuzzy, exact, per the plan) cannot say it, so the pack needs a script filter; Create's list filter matches data exactly or not at all **[unverified]**, so a threshold needs an attribute of the pack's own.
- **Sorting is the player's only tool against clutter, and they have none.** "Storage problems are for the player to solve" holds only if a player can split a stream by value. A Create filter attribute "this quale at least X" is the first compatibility hook that "crops up", and it crops up at phase 3's clutter play stop. Plan it there.
- **Recipe viewers**: graded stacks must not be listed as separate entries (there is no end to them). A carry rule written as data can describe itself ("purity: carried from the ore"); the plan already makes a callback say what a viewer shows. Add the same for a data rule, generated.
- **Size of the data**: a small map of whole numbers on a stack is nothing. The cost is in slots, not bytes.
- **The default on read and on write**: finding 2.
- **Rounding direction is a design fact.** When a combine lands between two stored steps, round down, so that mixing can never raise a value above what went in. One line in the shape contract.

### The registries against shapes

Keep the numbers registry returning a number. Make every shape supply:

| A shape supplies | Used by |
|---|---|
| A stored form: whole numbers underneath, with bounds | Equality, stacking, saving, sync |
| A total order | "This or better", filters, sorting |
| A reading as a number | Heddle's numbers registry; curves; rules |
| A way back from a number, landing on the stored form | "A score sets a value"; a combine's result |
| A default (per quale, checked against the shape) | Missing values; the floor |
| The combine rules it allows, each closed arithmetic | Fluids, gases, a carry rule's aggregate |
| A display: text, and a cue that is not colour | Tooltip, Jade, viewers |
| A way to read a literal from data ("fine", "70%") | Conditions and quest filters written by a pack maker |

Levels read as their position (1, 2, 3); a percentage as 0 to 100; a number as itself. A weighted average of two levels is then defined (average the positions, round down), which matters the first time a levels quale is put on a fluid.

One thing to decide, because "not ... even levels at all" invites it: **a shape with no order** (an origin, a kind). It can answer "is it X" and cannot answer "at least", a number, or an average. Allow it, marked unordered, and have Qualia refuse it on a kind that merges and refuse "at least" against it when data loads. Question 3 in section 8.

### Fluids

**[checked]** A fluid stack holds components (`FluidStack` implements NeoForge's component holder, with the same component types as items). An ordinary fluid ingredient tests the fluid alone (`SingleFluidIngredient.test` is one call to `FluidStack.is`). Create's basin and spout recipes and Multiblocked2's fluid recipes test through that interface, so **a graded fluid is accepted as an ordinary ingredient and reading 1's claim holds for fluids**.

Transfer is the opposite. **[checked]** NeoForge's base tank fills only when fluid and components both match; Create's pipe connection and fluid network compare with components. So two batches of one fluid at different values never share a tank or a pipe, anywhere, including Multiblocked2's tanks if they build on the base tank **[unverified]**. The author's combine rule can only run inside the pack's own vessels, or through a hook.

**[checked]** A bucket strips everything: the bucket wrapper accepts by fluid alone and gives back a bare 1000 mB. Placing a fluid in the world does the same, since a fluid block holds no data **[unverified, by construction]**. Add both to "what loses its qualia". If a graded fluid must be carried by hand, the pack needs a container item of its own, and that is content, not mechanism.

A recipe that names a fluid *with* components (Create's potion recipes do) refuses a graded one, as its item counterpart does. Rare, and correct.

### Gases

From `gases.md`: a cell is a cloud block with 1 to 8 layers of 125 mB; 17 gases; at most 64 cell updates a tick over all dimensions; a move shifts whole layers; a density swap trades two cells whole; there is no mixing step; the queue is not saved and random ticks rebuild it.

- **Where a value lives.** A block state cannot hold it and a block entity per cloud cell is out of the question. It is a side table per chunk, saved with the chunk: position to a few whole numbers, only for cells whose values differ from the defaults, only for gases whose definition declares a quale. Most of the 17 will declare none and cost nothing.
- **Work per tick.** A move is one or two table lookups and one weighted average per declared quale, on at most 64 updates a tick. A swap moves two entries. **A combine on every flow step is affordable**; the 192-cell pressure search reads no values at all.
- **What it does to the values.** Every spread, drift split and pressure move averages a layer into a cell of up to eight. A plume thins to one or two layers a cell, so values smear toward the mean of everything they met within a few dozen blocks. That is physically fair for purity. It makes two of the three named combine rules degenerate for a gas: under "lowest", one stray layer drags a whole cloud to the bottom; under "highest", the reverse, and it is a free upgrade. **For a kind that mixes continuously, only the amount-weighted average means anything.** Qualia should accept the others on a gas with a warning, or refuse them.
- **Reactions need carry rules too.** "Two steam layers to one condensate" must say what the condensate inherits. Forty reaction rules exist; each needs a default ("the product takes the defaults") so that nobody has to write forty rules.
- **Where it is lost.** A settling gas becomes a fluid block in the world: plain. The collector fills a tank: carried. The orphan case (a cloud block removed by something that is not the engine) leaves a stale entry; clear it when the cell is next read.
- **A cheaper form.** Per cloud is dearer, not cheaper: clouds split and merge on every move and would have to be tracked. Per chunk section is cheap and wrong at every border. Per cell with defaults left out *is* the cheap form.
- **The honest cost is in the port, not the tick:** a saved side table kept true against block states, carried through every one of the engine's move kinds and its reaction rules, with the stub tests extended to assert conservation of "amount times value". Section 6 puts weeks on it.

### Stint steps across targets

The step model is coherent with resumable records if four things are written down.

1. **What a kind of target must supply** (the provider's contract): a stable identity that survives unloading and a neighbour being changed; its member blocks; a check that it still exists, run when touched; an anchor for the record and for props; a size as a number, for the scaling the plan already wants; where a step may attach a cue or a prop; and the harvest (what leaves the world and what is given). A flood fill is not stable by itself: break or place one block and the fill returns a different set. Veins being unbreakable makes it stable in practice; the contract should say the identity is fixed when the record is first written, and the record names its members from then on.
2. **Each step has four states, not two:** pending, passed, failed, skipped. "Resolved stays resolved" then covers skipped.
3. **Order closes optional steps.** A sequence is ordered. Starting any step marks every earlier unplayed optional step as skipped, for good. Until then an optional step stays pending and **anyone may play it later**, which is the author's "anyone can resume" working as intended: a friend with the right tool can come and do the part you could not. Once passed over it cannot be gone back to, which is the author's "resume, never redo".
4. **The stint ends when its last required step resolves, and a sequence may not place an optional step after it.** Data that does is refused when it loads. This removes the contradiction in row 5 of section 1 and needs no "finish" button. A pack maker who wants a closing flourish makes the flourish the required last step and the plain cut an optional one before it.

Two smaller ones. A required step that only a missing tool blocks leaves the record pending for ever, which "records never expire" already accepts. And with the floor, "playable with the tool that may mine it" should be checked when the data loads, not left as a sentence: a required step on an ore target may name no condition beyond that tool.

### Knack application as the pack maker's choice

The envelope lacks three rules, all small, all data:

- **Which knacks are allowed is one gate for every route.** The per-tool-type list applies to innate, conferred and derived alike. A conferred knack not on the list is refused with a reason; a derived one is ignored with a log line.
- **Two sources, one slot.** A slot declares its order of sources, with a default of conferred over derived over innate: the most deliberate act wins, and the plan's "none ranked" stays true of the mod because the order is the pack maker's line of data. The loser is not destroyed; it shows as present and inactive, so removing the winner brings it back.
- **Removal.** Conferred: an outcome removes it. Derived: only by changing what it is derived from. Innate: never. Derived knacks are computed, never stored, so they cannot go stale when parts change.

**"Designated via enchanting" needs no bridge mod.** In 1.21.1 an enchantment is a datapack entry, and a stack's enchantments are a component. One number type, "the level of this enchantment on the stack", lets a derived rule say "Efficiency III means Momentum". That is a dozen lines in Knack, useful only to other packs, and can wait for the first person who asks **[unverified: not read, from the game's data model]**.

### Chunk loading for gas sites

**The mechanism [checked].** NeoForge 21.1 has `TicketController`, registered once per mod, with `forceChunk(level, owner position, chunk x, chunk z, add, ticking)`. Tickets are saved with the level (`ModForced` in the forced-chunks data) and put back on load; a controller may be given a validation callback that runs then; data for a controller that is no longer registered is dropped with a log line.

**Which kind [checked].** In `ServerChunkCache.tickChunks`, a chunk's block ticking (`ServerLevel.tickChunk`, which is where random ticks happen) runs when a player is near enough for spawning *or* the chunk's ticket forces ticks. So a hold with `ticking` false keeps block entities and scheduled ticks alive and gives no random ticks; with `ticking` true it gives them. The script engine needs random ticks to rebuild its queue after a restart and counts a chunk that does not tick as solid, so **the hold must be the ticking kind**, at least until the port stops depending on random ticks. A ticking hold also grows crops and runs every other random tick in those chunks: that is the mild exploit the author accepted, and it is this flag.

**What is undrawn:**

- **Live stepping.** Finding 4. While held, a gas-coupled process is stepped each tick (or each few) from a list of active sites per level, so its emissions reach the gas when they happen. This is a second way of running the same event-stepping core, not a second engine.
- **Frozen, past the cap.** A frozen site must record that it is frozen, so that when it loads later no time is settled for the frozen span. Otherwise the cap turns a gas process into a free one: unload, wait, return.
- **How far.** Gas leaves the site's chunk. The hold needs a margin (the site's chunk and its eight neighbours is the obvious first value, as data), or gas meets a wall of "solid" at the border.
- **Who owns it.** Hand and Hearth knows sites and not gas; Effluvia knows gas and not sites. So the hold is a **Heddle service** ("keep this place live while this is true", capped, with the one ticket controller), and the medium interface gains one question: "is anything simulating here?". With no gas engine the answer is no, nothing is held, and the process settles as any other.
- **A restart.** Tickets come back by themselves. The validation callback drops any whose site is no longer running. A crash between "process ended" and "ticket released" is healed the same way.
- **A paused single-player game** ticks nothing, so nothing drifts. Leaving the world ends everything; the tickets come back with it.
- **An empty dedicated server** keeps ticking held chunks in 1.21.1 **[unverified]**: a retting pit finishes overnight with nobody on. That is the intent. Each process ends, so each hold ends.

## 3. The session's readings

| # | Reading | Judgement |
|---|---|---|
| 1 | Qualia: shapes as a registry; no cap; a default; no generator. "An ordinary ingredient ignores item data" | **Right, and the claim is true [checked]** for items and fluids. Missing: a value equal to the default is never stored (finding 2); what a shape supplies (finding 3). |
| 2 | "No hidden quale": assay cut; visibility kept as a display choice, open | **Right.** Close the open half: cut the setting. A published mod can add a display option later; nothing can remove one. |
| 3 | "Only in our own places": Hand and Hearth, a stint, a Multiblocked2 script, a KubeJS callback | **Right, with one hole:** "a KubeJS callback" names no host (section 1, row 9). |
| 4 | Qualia refuses a quale without a combine rule when used on a kind that merges | **Right, and slightly more than the author said, usefully.** It needs each quale to declare the kinds it applies to. "Items blended in a vessel" is not a merging kind; it is a carry rule's aggregate. |
| 5 | No step size and no rounding anywhere in the mod | **More than the author said.** The author declined to have the mod solve the stall. They did not ask for unbounded precision, and "a variable defined shape" asks for the opposite. Finding 1. |
| 6 | A fluid stack holds components; a gas needs a value per cell; the medium interface carries qualia | **Right [checked for fluids].** Add: tanks and pipes refuse to mix, buckets and the world strip, and the script engine returns defaults until the port. |
| 7 | Steps against "a target"; required or optional; open or time-gated; needs as conditions | **Right.** Missing the four rules in section 2: the provider's contract, four states, order closing optional steps, and the ending. |
| 8 | Innate, conferred, derived; none ranked; a passive slot is data; "enchanting" is whatever the pack maker designs | **Right.** "None ranked" is true of the mod only once a slot's order of sources is data. No vanilla bridge is needed beyond one number type. |
| 9 | Fit to publish, as confirmed | **Right, with two claims that are not yet honest:** "KubeJS stays optional" and "no other suite mod". Section 4. |
| 10 | No save migration | **Right.** One caution that is not migration: a version on a data format still matters, for other packs' data, the day the mods are public. |
| 11 | Estimates not redone | A fact. Section 6. |
| 12 | Graded ore comes out of a furnace plain, so a grade waits for phase 4 | **The first half is right, the second overstated.** Multiblocked2 is one of our own places. Section 2. |

## 4. Fit to publish

What "public, with stable interfaces" asks of this architecture that it does not yet have, where deciding now is cheaper:

- **How a pack without KubeJS declares a block.** It cannot. Three honest options: (a) say Hand and Hearth and Haft and Helm need KubeJS to be of use, and list it as such; (b) have each mod read block and item definitions from a startup folder, as Multiblocked2 reads its machine files, which is still "defined by the pack, not inside the mod"; (c) ship generic blocks, which the author has ruled out. **Recommend (a) now and keep (b) possible:** the block-kind classes take a plain properties record and never a KubeJS type, and the KubeJS plugin is a thin front end over them. That costs nothing in phase 3 and a rewrite if left. Qualia, Knack and Stint are genuinely usable from a datapack alone, on other mods' items and blocks, and the documentation can say so with a straight face.
- **Compatibility mods against "Heddle and no other".** One Create compatibility mod serving Qualia, Effluvia and Hand and Hearth depends on all three. Either it is split by suite mod (`qualia_create`, `effluvia_create`), or it is one jar in which every suite mod is an optional dependency and each part is found only when its mod is present, as the plan already does for KubeJS and Jade. **Recommend the second**, with the load test of decision 10 run on it alone with Create and Heddle.
- **What a version on a data format means.** One whole number per format, written in the file. The loader accepts the current number and the one before it; an older file is refused with a line naming the file and the change. A callback's version is its argument list. A change that breaks either is a new number, a line in a `CHANGES.md`, and never silent. That is all, and it is enough.
- **Which Java surfaces are public.** Three, each in a package named `api`: Heddle's registry types and the context; Heddle's services as interfaces; each mod's own registries (shapes, step types, block kinds, target providers, effect pieces). Everything else is internal and may change. The shared jar and the compatibility mods are the first outside users of those packages, which is the test that they suffice: if either has to reach past `api`, the interface is not done.
- **Settings that are this pack's taste must be settings:** the bound on client timing, the cap on held sites, the hold's margin, the carrier order of knacks.
- **A registered name for everything a pack maker writes.** Quale IDs, shape IDs, step IDs and knack IDs are namespaced by the pack that declares them, never by the mod. The plan implies it; the fit-to-publish paragraph should say it, because it is what "nothing in a mod names `faetouched:`" rests on.
- **A licence** is already listed. Add: the name and mod ID of each mod checked against Modrinth and CurseForge before the first jar is built, since an ID cannot change after a world holds it. *(Not checked here: no web research was asked for.)*

The author's estimate that this "does not meaningfully add much time" is about right for documentation and too low for the standalone and combination load tests and the `api` discipline. Section 6 uses fifteen percent.

## 5. Facts

Everything read, and how. NeoForge and vanilla classes with `javap -c -p` from Prism's `java-runtime-delta` on `libraries/net/neoforged/neoforge/21.1.265/` (the `universal` jar for NeoForge's own classes, the `client` jar for patched vanilla classes); mod classes with `node tools/jar.js class`.

| Claim | Result | Read |
|---|---|---|
| A vanilla ingredient ignores item components | **True [checked].** With no custom ingredient, `Ingredient.test` loops its stacks and returns on `ItemStack.is(Item)` alone | `net.minecraft.world.item.crafting.Ingredient`, patched, `neoforge-21.1.265-client.jar` |
| Where a graded item is refused though a plain one is taken | **[checked]** A recipe written with NeoForge's components ingredient in strict mode: `DataComponentIngredient.test` calls `ItemStack.isSameItemSameComponents`. In non-strict mode it tests only the components it names, so a graded item passes. **[unverified]** Anything that compares whole stacks rather than testing an ingredient: merging into a slot, Create's list filter set to match data, FTB Quests' exact match, storage that compacts | `net.neoforged.neoforge.common.crafting.DataComponentIngredient` |
| Fluid stacks carry components in this NeoForge | **True [checked].** `FluidStack implements MutableDataComponentHolder`, holds a `PatchedDataComponentMap`, has `isSameFluidSameComponents` | `net.neoforged.neoforge.fluids.FluidStack` |
| An ordinary fluid ingredient ignores them | **True [checked].** `SingleFluidIngredient.test` is `FluidStack.is(Holder)` and nothing else | `net.neoforged.neoforge.fluids.crafting.SingleFluidIngredient` |
| Create 6.0.10 recipes | **[checked]** `BasinRecipe` and `FillingBySpout` test fluids through NeoForge's `SizedFluidIngredient` / `FluidIngredient.test`; Create's own class is now `FluidIngredientOld`. So a graded fluid is an ordinary ingredient in a basin and a spout | `com/simibubi/create/content/processing/basin/BasinRecipe`, `.../fluids/spout/FillingBySpout`, the `foundation/fluid/` listing |
| Create 6.0.10 transfer | **[checked]** `PipeConnection` and `FluidNetwork` call `FluidStack.isSameFluidSameComponents`. Differing values do not share a pipe. The plan's "checked by name" is now checked by call | `com/simibubi/create/content/fluids/PipeConnection`, `FluidNetwork` |
| A base fluid tank | **[checked]** `FluidTank.fill` adds to existing contents only when `isSameFluidSameComponents` holds | `net.neoforged.neoforge.fluids.capability.templates.FluidTank` |
| A bucket | **[checked]** `FluidBucketWrapper.canFillFluidType` tests the fluid alone; `getFluid` builds a new stack from fluid and amount, no components. A bucket strips a fluid's qualia in both directions | `net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper` |
| Multiblocked2 21.1.3 recipes, inputs | **[checked]** Items through `Ingredient.test`, fluids through `FluidIngredient.test`: ordinary matching, so graded inputs are accepted | `com/lowdragmc/mbd2/common/trait/item/ItemSlotCapabilityTrait$ItemRecipeHandler`, `.../fluid/FluidTankCapabilityTrait$FluidRecipeHandler` |
| Multiblocked2 21.1.3 recipes, outputs | **[checked]** Outputs are copies of the recipe content's own stacks (`SizedIngredient.getItems`, `SizedFluidIngredient.getFluids`, then `copyWithCount` / `copyWithAmount`): plain unless something changes the content. **[unverified]** whether a script event can do that per run; whether its tanks refuse differing components. The spike row stands | the same two classes |
| Which forced-chunk call still runs block ticks | **[checked]** `TicketController.forceChunk(ServerLevel, BlockPos, int, int, boolean add, boolean ticking)`. `ForcedChunkManager` has four ticket types, `BLOCK`, `BLOCK_TICKING`, `ENTITY`, `ENTITY_TICKING`, saves under `ModForced`, and reinstates on load. `ServerChunkCache.tickChunks` reaches `ServerLevel.tickChunk` (random ticks, precipitation) through `anyPlayerCloseEnoughForSpawning` or `DistanceManager.shouldForceTicks`. So: `ticking = true` for random ticks with no player near; either kind keeps block entities ticking **[the last clause unverified]** | `net.neoforged.neoforge.common.world.chunk.TicketController`, `ForcedChunkManager`; patched `net.minecraft.server.level.ServerChunkCache`, `ServerLevel` |
| The gas engine's shape | **[checked in the concept]** Cloud blocks of 1 to 8 layers; 64 updates a tick; whole-layer moves; no mixing step; queue rebuilt by random ticks; "a cell whose chunk doesn't tick ... counts as solid" | `knowledge/systems/gases.md`, "Two forms, one quantity", "The simulation", "Numbers" |
| A KubeJS callback can change a crafting result | **[unverified]**, not read | |
| A villager trade or a brewing stand refuses a graded input | **[unverified]**, not read; from the game's design both test the item | |

## 6. Build order and estimates

**The order holds.** Three adjustments inside it, none a reordering:

1. Phase 0's spike leads with two rows, not one: the carry rule from a script callback, and a Multiblocked2 script writing a value on an output. The second decides what pays for a grade in phase 2b.
2. Phase 1 proves a fluid's component and a combine on a fluid stack, and stops there. Fluid processes arrive with Hand and Hearth's vessel.
3. Phase 3 opens with the hold service and the live and frozen modes on paper, and includes one Create filter attribute for "this quale at least X" before its clutter play stop.

**Estimates**, as judgements, with the publish bar at about fifteen percent inside each:

| Phase | Was | Now | Why |
|---|---|---|---|
| 0 | 3 to 4 weeks | **4 to 5** | Four contracts on paper that did not exist: a shape, a carry rule with its aggregate, a target provider with step states, a knack slot's sources. More spike rows for fluids |
| 1 | 3 to 4 | **5 to 7** | Lost the generator and the rewriting of recipes; gained the shape registry and three shapes, the stored form and default-stripping, components on fluids, combine, carry rules as data, the `api` packages, documentation and the standalone load test |
| 2a | 2 to 3 | **3 to 4** | Three routes of application and the slot's order of sources, where there was one route |
| 2b | 3 to 4 | **5 to 6** | Steps as reusable pieces over a provider's contract, four states, ordering, load-time checks, and the payer |
| 3, Hand and Hearth and the Tailor | 12 to 18 | **13 to 19** | Lost carry through Create (one to two weeks); gained the live and frozen modes and the hold service (one to two), the filter attribute (one), documentation and tests |
| 3, Effluvia's lane | not stated apart | **add 2 to 4 weeks to whichever port plan is chosen** | The saved side table, values through every move kind and reaction, conservation tests. I did not re-read `gas-mod.md` for the port's own figure **[unverified]** |
| wear slice | 2 to 3 | **3** | The bar only |

To Release 1 that is roughly **30 to 41 weeks** against 23 to 33, with the gas lane beside it and art on top, as before. The total for everything moves by a similar fifth. The cut after the Tailor's first stages matters more than it did.

## 7. Changes

At most ten, most important first. Each is a sentence for the gameplan.

1. **Qualia, shapes:** "Every shape declares its stored form as whole numbers with bounds (a percentage in whole percent or tenths, a number to a stated count of decimals); a score and a combine always land on it, rounding down; the mod adds no step beyond what the shape declares."
2. **Qualia, defaults:** "A value equal to its quale's default is never stored, and a component left empty is removed, on items and fluids alike, so a default stack is a plain stack."
3. **Qualia, the contract:** "A shape supplies: its stored form, a total order, a reading as a number, a way back from a number, the combine rules it allows, a display with a cue that is not colour, and a way to read a literal from data; a quale supplies its shape, its default and the kinds it may sit on (items, fluids, gases). This contract is written in phase 0."
4. **Hand and Hearth, gas sites:** "A gas-coupled process has three modes: settled on load (no gas engine present), live (stepped in real time while its chunks are held) and frozen (past the cap; no time passes and none is settled later). The hold is a Heddle service using one NeoForge ticket controller with ticking tickets, over the site's chunk and a margin set in data; the medium interface answers 'is anything simulating here?'."
5. **Stints:** "A step is pending, passed, failed or skipped. A sequence is ordered; starting a step marks earlier unplayed optional steps skipped for good; until then anyone may play them. A stint ends when its last required step resolves, and a sequence with an optional step after it is refused when loaded. A stint resolves to one value per quale for its whole yield."
6. **Ore and the builder:** "On ore, a failed step may lower values and never the count or the vein, and a required step may name no condition beyond the tool that may mine the target; both are checked when the data loads."
7. **Build order, phase 2b:** "What pays for a grade is the market's 'this or better' price and a Multiblocked2 smelter with a carry rule in its script; the spike row for a Multiblocked2 script writing a value moves to the top, and if it fails, Hand and Hearth's vessel opens phase 3."
8. **Carry rules:** "A carry rule names, for each quale it writes: the inputs it reads, how several are aggregated (lowest, mean, weighted by amount), an optional curve, and the output; a data rule describes itself to recipe viewers. Gas reactions carry by the same rules, defaulting to 'the product takes the defaults'. For a gas, only the amount-weighted average is a sound combine."
9. **Fit to publish:** "Hand and Hearth and Haft and Helm need KubeJS to be of use and say so; their block and item classes take a plain properties record, so a startup folder of definitions can be added later. A compatibility mod treats every suite mod as optional. The public Java surface is each mod's `api` package; a data format carries one whole-number version and the loader reads the current and the previous."
10. **Knacks:** "The per-tool-type list gates every route. A slot's data gives its order of sources (by default conferred, then derived, then innate); a knack that loses is present and inactive. Derived knacks are computed, never stored. Also: the equipment lines 'about ten registered items' become 'about ten items the pack registers with the mod's class'."

Also worth a line each, below the ten: what loses qualia gains "a bucket, and a fluid placed in the world"; the visibility setting is cut; time-varying values are limited to kinds that do not merge.

## 8. Questions for the author

At most seven, none already in the plan.

1. **May a carry rule hang on a crafting-grid recipe that is the pack's own, through a KubeJS callback?** Recommend **yes**: it is your recipe, so it is "designed for Qualia", and it makes the grid plain by default rather than plain always. *(Whether KubeJS can do it is unverified.)*
2. **How fine is a percentage?** Recommend **whole percent** as the shipped shape, with tenths available as a second shape: a hundred kinds of ingot is already more than anyone will sort.
3. **May a quale have no order at all** (an origin, a maker's mark)? Recommend **yes, marked unordered**, refused on fluids and gases and in any "at least" test.
4. **Does a stint give one value to its whole yield?** Recommend **yes**: one vein, one stack.
5. **Is it acceptable that Hand and Hearth and Haft and Helm are useless without KubeJS when published?** Recommend **yes for now**, said plainly in their documentation, with the door left open as in change 9.
6. **Which gas, in which process you have planned, has a quale that something reads?** Recommend **naming one before the port is designed**. If none is read before the Alchemist, the port still builds the per-cell table (your call stands), and its tests need that one real case to be worth writing. This is the cheapest check on the costliest of the new calls.
7. **Past the cap, should a player be told their site is frozen?** Recommend **yes**: a line on the site's readout and in Jade, since a silent freeze looks like a bug.

**Said once, as the brief allows:** if one call is a mistake it is free numeric shapes on things that stack in bulk (ore, ingots, cloth), because the cost lands on every player every day and no later storage system fully hides it. The cheapest way to find out is phase 1's play stop with a hundred ingots at twenty values in one chest. Change 1 keeps the remedy in the pack maker's hands (a coarser shape is one line of data), so the call can stand and be tuned.

## 9. Verdict

**Ready to start phase 0 with the named changes.** Changes 1 to 6 are paper and belong to phase 0 itself; 7 reorders two spike rows; 8 to 10 are wording and contracts. No fourth round is needed: what remains uncertain is what the spike exists to answer.

## Problems hit

- **A wrong first read, caught.** I first disassembled `Ingredient` from the client `srg` jar and my `awk` range stopped at the first `ireturn`, showing only a null check. The `srg` jar is also the *unpatched* class. I reread the NeoForge-patched class from `neoforge-21.1.265-client.jar` in full; the table cites that one.
- **A command check fired** on a `cd` inside a compound Bash command ("prefer absolute paths"). I had used `cd` to reach Prism's folder; later commands used absolute paths or the repository root. Nothing failed.
- **A filter of mine hid detail.** One listing piped `grep` output through `sort -u` on the wrong key and kept one line per method name. The calls I cite were each present; I did not rerun it for line numbers.
- **`node tools/jar.js class` output for Create and Multiblocked2 was only searched, not read whole.** The claims in section 5 are about which comparison methods a class calls, not about every path through it. Multiblocked2's per-run script hook and its tanks' behaviour are marked unverified for that reason.
- **Not read, by choice of budget:** `gas-mod.md` (so the port's own estimate is not restated), `mbd2-machines.md`, the earlier rounds' notes, the villager trade and brewing classes, KubeJS's recipe callbacks. Each is marked where it matters.
- **The 5-hour usage window** stood at 84% at the start. The file was first saved before any jar reading and replaced whole once the checks were in, rather than section by section as the brief asked: two saves, not ten.
- No file other than this one was changed; nothing was staged or committed; no game, server, build or subagent was started.
