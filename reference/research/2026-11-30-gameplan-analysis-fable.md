# Analysis of the systems suite gameplan (Claude Fable 5.2, 2026-11-30)

Subject: `knowledge/proposals/systems-suite-gameplan.md` as it stood on 2026-11-30. Written from the gameplan, the part-by-part page's "The settled structure", its part tables and spike, the textile plan's sections 1 and 2.4, decision 0013's amendment, the vision, and `reference/modlist.csv`. The four research notes were not reread.

Marks on my own claims: **[checked]** names what I read on this machine today; **[memory]** is what I know of vanilla 1.21.1, NeoForge or a mod's code and did not re-read here, so it is unverified for this review's purposes; **[reasoning]** is argument from the documents. Nothing was run in game.

## Verdict

**Ready with named changes; not ready to start phase 1 as written.** The seven mods are a workable set and the author's calls hold together. What is not ready is the layer between them. The plan says the mods "talk in three tiers" but builds only one piece of shared machinery for it (conditions); the dependency table says Knack, Stint and Effluvia need nothing from each other, while the plan's own examples (a knack scaled by a tool's temper, a stint that grants or widens a knack, retting that fouls when the gas has no room) each need a mod to read or act through another. Heddle needs two more registries and four shared services, and a handful of decisions about the undesigned centre have to be made, before any Heddle or Qualia code is kept, or phase 4 and phase 5 will rewrite phase 1. Rule 1 also needs a stated limit and an escape hatch, because two of the three hard cases I worked through cannot be declared in data without inventing a language. With those changes the order is sound, with phase 2 split in two and phase 3 re-estimated.

No call of the author's is, in my judgement, a mistake. One comes close and I say it once: **"ore veins will not be breakable via normal means" meets pillar 1 head on.** The vision's anti-goal is gating where "even survival tools and armour take considerable grind", and one of the five players is new to Minecraft and wants to build. If every ore block in the world needs a timed sequence, she cannot get copper for a roof, or dig a tunnel through a vein, without the skill game. The call can stand if a stint can always be finished with no skill for a plain yield (section 6, decision 7, and added decision D). Without that floor it is a mistake against the author's own pillar.

## The changes, most important first

1. **Give Heddle three registries, not one: conditions, numbers and outcomes.** (Rules 5 and 6; the Heddle table; the "Depends on" column.) A condition answers yes or no from a context; a number answers a quantity from a context (a quality on a stack, gas in a cell, a field at a place, a knack's charge); an outcome does something in a context (give graded items, write a value, grant a knack, mend a part, emit gas). Each mod registers its own types; an unknown type is false, zero or a no-op with one log line, exactly as the plan already says for conditions. How I know: every cross-mod case in the plan's own text needs one of the three (section 1), and without them the "Depends on" column is false. What it changes: rule 5 gets a mechanism, the dependency table becomes true, and knack acquisition, repair and "what a preparation does" all become outcomes that any process or stint can produce.
2. **Add four shared services to Heddle and take one out.** Add: acting on the world as a player (break, place, drop, with the events other mods expect), of which the guard is only the first half; reservations by action type (break, extract, interact), which is what the guard must be for phase 4's locking; timed input (the beat, the window, the client's claim and the server's plausibility check); and one arbiter of per-player activities (a running knack, a stint session, a detached tool) that owns logout, death and dimension change. Take out "placed items": split by lifetime, as rule 3 itself says, the two cases want different mechanisms and share nothing worth a library part (section 1, Stint and Hand and Hearth).
3. **Write rule 1's limit and its escape hatch.** Structure is data, behaviour is a script callback under a stated contract, mechanism is Java in registries; JSON gets no variables, loops or functions. Decide where the irreducibly specific Java goes (the moth's goals, the tree-shape reader, a one-off renderer). And before any Java is kept, write two profession scripts on paper against the interface that does not exist yet (section 2).
4. **Decide the envelope of the two undesigned things before phase 1**, not their full design: what carries a knack and how many; parts as real item stacks nested in the assembly; one class but one registered item per verb; tool gates keyed on the stack's tool rules, never on item tags; whether a value can vary with time; and a ledger of what each vanilla enchantment does and where that function goes (section 5).
5. **Change how skill becomes quality.** A score should set the mix of a yield across at most three levels, not one value; a stint, once started, always resolves; a stint can be finished with no skill for a plain yield; "values unknown until assayed" is cut from the first version (sections 1 and 6).
6. **Reshape the order.** Phase 2 splits into 2a (three knacks on plain stone, then play) and 2b (one stint on veins, then play); a thin carry slice joins phase 1's play stop; the wear question is tested on a fixed tool before any drawing work; Hand and Hearth's own blocks keep state in block entities that do not tick; phase 3 is re-estimated; Heddle gets one owner (section 4).

## 1. Boundaries between the seven mods

### What the dependency table hides

The table gives Knack, Stint, Haft and Helm and Effluvia no dependency on each other, and Knack none on Qualia. The plan's own cases contradict it **[reasoning]**:

- A knack whose strength follows the tool's temper or its lining (the author's first ask: "fabric quality should have a tangible function") makes Knack read a quality. Reading means the component type or Qualia's read interface, which is a dependency on Qualia.
- A knack that helps in a stint (a wider window, a steadier beat: the author's "player a is better at x ... so they'll pick a specific enchantment that bolsters that tool usage style") makes Stint read "this player has knack X".
- The Enchanter is still one of the ten professions while enchanting is removed, so the Enchanter's craft is presumably conferring knacks. If professions are scripts on the mechanism mods, a knack is conferred by a process or a stint, so Stint or Hand and Hearth must be able to grant a knack.
- Retting "fouls" when the gas released does not fit (textile plan 2.1, `gasAddRoom`) **[checked: the plan's text]**. That is a call with an answer, not an event, so Hand and Hearth needs Effluvia's reply.

Each of these is solved by the same thing: Heddle defines the question, the owning mod registers the answer. That is change 1. With it the table is true as printed, except that Knack reads qualities through a Heddle number type that Qualia registers. Without it, either the table grows four arrows or each pair invents a private bridge.

### Knack and Stint

**The line is not precise enough.** Rule 4 ("knacks follow the player; stints belong to a place") does not place the author's own abilities. Sequenced mining is "a sequence of tactile actions in the world" with a designated next block and a combo, which is Stint's definition word for word. Tempo striking is "an instant break inside a timing window" under Knack and "strike in time" under Stint's steps. Two programmers would put the beat, the fade from blue to gold and the window judgement in different mods, and the plan as written builds them twice.

A test that does place them **[reasoning]**:

- **A knack changes how an ordinary action resolves.** No target is reserved, nothing is scored onto a yield, and what comes out is the ordinary result of breaking blocks, altered in speed, area or delivery. Its state is the player's.
- **A stint replaces the ordinary action on a declared target.** The target is reserved, a session has phases and a score, and the yield is written by Qualia.

In one line: **a knack turns skill into throughput; a stint turns skill into quality.** By this test all five mining abilities are knacks, and the first time someone wants "a clean Sequenced run gives better ore" the answer is that it becomes a stint's step, not a sixth thing in Knack.

**The case that still breaks it** is the shared half. Timing windows, a designated block, strike-point capture and a combo counter are needed by both, and they are the hard client work in each. The plan moved overlays and action capture to Heddle; the timing judgement and the per-player running state have the same two users and are not listed. Put them in Heddle (change 2) and Knack is left with triggers, carriers, effect composition and acquisition; Stint with targets, sessions, locks, scoring and the harvest. Both are coherent. Leave them out and the two mods are one mod cut in half, each holding a copy of the other's core.

**A second case:** a player with Momentum running and an astral tool out starts a vein stint. Nothing in the plan says who suspends what, and neither mod is supposed to know the other exists. One arbiter of per-player activities in Heddle (which are exclusive, which pause, what ends on logout, death, a dimension change or a waystone) answers it, and the long list of ways an astral tool must come home is the same list as the ways a stint is abandoned.

**"All world-affecting code" in Knack** is not true as written and should not be. Stint's harvest removes blocks and gives drops; Hand and Hearth's processes change blocks and emit gas. The author said it when there were four mods and narrowed it when Stint was split out. The precise statement: Heddle owns the primitives for acting on the world on a player's behalf (the guard, and the act itself with its events and drops); Knack owns effects that follow a player or a tool; Stint owns the harvest of a reserved target; Hand and Hearth owns changes to its own sites. If "break these blocks as this player with this tool" is written once in Knack (area break) and again in Stint (harvest), they will differ in which events fire, and Haft and Helm's wear is routed from exactly those events.

### Stint and Hand and Hearth

**The test is worded slightly wrong.** "Does it still matter after the player walks away?" fails on the plan's own option that "the vein remembers" a failed attempt: that is state on a place that matters after the player leaves, written by Stint. The test that holds: **does anything happen while nobody is there?** A vein that records an attempt is inert, so it is Stint's. A bed that keeps heating is Hand and Hearth's.

**The tempering bed breaks the line in a second way.** Hand and Hearth's windows already turn "do the right thing at the right moment" into a quality: the heat at the moment the piece is pulled falls in a window. Stint's timed steps do the same in ticks. A profession author can build "pull it when the colour is right" either way, and two authors will choose differently. Add the rule: a window a player may walk away from is a process window (seconds to hours, Hand and Hearth writes the quality); a demand for continuous attention is a stint (Stint writes it); and when both act on one piece they write different qualities, or the definition names which one wins. Without this, phase 4's "a block that is a machine and a stint's target at once" has two writers for one value.

**The guard is too narrow for phase 4.** Rule 6 answers "may this action break this block?". A stint on a hand station must also stop a hopper or funnel taking the piece mid-stint and a second player's click, and nothing can stop a piston or contraption moving the block (no event), which needs saying. Build the guard in phase 1 as reservations by action type (break, extract, insert, interact), or phase 4 changes an interface every mod already calls.

**Placed items should not be in Heddle.** Rule 3 says ownership follows lifetime, and the two lifetimes want different mechanisms **[reasoning]**:

- A prop that lives for one stint, on a block that is not ours (a wedge in a slab of world stone, a mark on a tree): a pair of vanilla display and interaction entities **[checked: `net.minecraft.world.entity.Display$ItemDisplay` and `Interaction` are in the 1.21.1 client jar, and `Interaction` has an `interact(Player, InteractionHand)` method and stored `attack` and `interaction` records; that this needs no client code and reaches nearby players through ordinary entity tracking is memory]** gives drawing, a hit area, tracking to nearby players and server-side click events with no client code at all. They must be kept out of the save or swept on load, and each prop costs two entities, which is nothing at the scale of one stint.
- A part that persists in one of our blocks (sixteen worms, a lining, a workpiece in a bed): data in the block's own block entity, drawn by the block, picked by testing the player's ray against the block's named boxes. Thirty-two entities per frame across a silk farm is the wrong cost.

They share no code beyond a ray-against-box helper. By rule 2 ("a piece with one user stays with that user") each stays in its mod. The spike item "can a small entity show an item on any block and take a click, cheaply, at scale?" then only has to be true at the scale of one stint, which is a much easier yes.

### Hand and Hearth and Multiblocked2

The line has three wordings and they do not agree **[checked: all three texts]**: the gameplan says Multiblocked2 is for "big recipe-driven frames"; decision 0013's amendment says "the large factory multiblocks"; the part-by-part page's metals section says "Multiblocked2 for anything that runs unattended". The case that falls between them is in the textile plan: the scutcher, the hackler and the reeling machine are small kinetic recipe machines that run unattended while loaded. They are not big frames, not worked by hand and not world processes. Read strictly, "big factory frames only" sends them to Hand and Hearth, which would then need a recipe engine, kinetic input and animated working states: a second Multiblocked2.

The test I would write into rule 3: **a block that is recipe-shaped and only needs to run while loaded is a Multiblocked2 machine, whatever its size. A block with parts a player clicks, a state a player reads, or time that passes while unloaded is Hand and Hearth's.** Then the scutcher stays where the textile plan already put it, Hand and Hearth never grows a recipe engine, and the cost named in the gameplan ("two machine systems for a script author to learn") is at least a clean two. Qualities on Multiblocked2 machines are then written from its script events, as the textile plan does, so Qualia's script binding is needed by phase 3 at the latest. I did not read `knowledge/apis/mbd2-machines.md` for this; it rests on the three texts above.

### Knack and Haft and Helm

"An assembled tool carries its abilities as data either mod can read" is not yet a design. Three cases decide it:

- **Where the knack lives when a part is swapped.** If a knack belongs to the stack, it survives a new head; if it belongs to a part, repair by part can remove it; if a tool "comes apart" at the end of its wear, the knack must go somewhere. This is the same question as acquisition and has to be answered before Knack's component is fixed (section 5).
- **Parts should be real item stacks nested in the assembly's component** **[reasoning; vanilla's bundle and container components hold stacks this way, memory]**. Then a part carries Qualia's component and Knack's component with no special case, a part sits in an inventory before assembly as an ordinary item, repair by part is swapping a stack, and "the knacks of a tool" is its own plus its parts', found through one small Heddle interface ("this stack contains these named stacks") that Haft and Helm implements. Neither mod names the other.
- **Wear from knacks needs no interface.** Knack should speak to tools only in vanilla terms: ask the stack's tool rules whether it can mine a block, and call the ordinary damage method when it breaks one. Haft and Helm's item answers those per stack and routes the damage to a part **[memory: NeoForge passes item damage through a method on the item that takes the stack]**. Then a knack costs wear on an assembled tool and durability on a vanilla one, and "do knacks add wear" stops being an open question.

**The deployer question is close to answered** (section 3: Create's `DeployerHandler` tests no tool class), so the item model need not wait on it.

**The case that breaks other mods:** one item class for every assembled tool, if it also means one registered item, makes every item tag useless for telling a pick from an axe. The part-by-part page's vein gate is "this vein tag needs this tool tag" and Knack's definitions say "which tool kinds may hold it" **[checked: both in the page's tables]**; both fail on a single assembled-tool item, as do recipes and quest tasks that take a tool tag. The plan runs "class" and "item" together. One class and about nine registered items by verb (the research's own figure) keeps tags working; and independently of that, gates in Stint and Knack should ask the stack's tool rules, which work for vanilla tools, assembled tools and whatever comes later.

### Qualia and everything

Sound: one component holding a sorted map that only Qualia writes; defaults never stored; definitions as reloadable data. One component per quality would give finer vanilla predicates but component types are registered in Java at startup, so professions could not declare a quality in data.

Not sound, or not decided:

- **"Rolled the first time something reads the stack" is a read that changes the stack.** If a filter's read rolls it, stacks stop merging halfway down a belt. If the roll is seeded "from what the stack carries", either the seed is a lot number, so every vein's ore is a separate stack that never merges (the opposite of a variant budget), or there is no seed, so a player splits a stack into singles and rerolls each. And stacking leaks hidden values: "does it merge with my known stack?" is a free assay. Meanwhile the vein stint writes the grade at harvest, so phase 2 has no user for an unknown value. **Cut it from the first version.** Let instruments read the vein in the world before the stint (the value on the target that sets the difficulty), which is assay play with no stack problem.
- **Skill and the variant budget pull against each other, and the plan treats the budget as taste.** If a stint's score becomes one of three grades, skill collapses to three buckets and a player who can reach the top has nothing left to play for on the tenth vein. Finer values shatter stacks. The way out: **the score sets the mix.** A harvest of twenty ore at a score of 70% gives fourteen at the higher grade and six at the lower. Expected quality is continuous, skill always pays, and an item still has at most three stacks. This belongs in Qualia as the standard way a score becomes values.
- **What an absent component means** must be fixed before any content: I recommend "plain", the middle of three, so loot, drilled ore and anything made without skill is ordinary and stacks with everything ordinary, a botched job is below it, and the builder never sees a quality unless she goes looking. Ordinary recipes then take any grade and give plain. That silent loss needs one tooltip line on graded inputs.
- **A value that varies with time** (a hot workpiece cooling; the tempering bed's colour) has no home. It cannot be a site's process state because it travels in a hand. It should be a kind of Qualia value (a base, a timestamp and a curve from the definition, computed when read), because Stint ("strike while it is hot"), Hand and Hearth (the quench) and Haft and Helm all read it. This changes the component's shape, so it is decided before phase 1 or the map is built as integers only and reopened in phase 4.
- **Who may see a value.** Reading temper by colour is a skill only if Jade, the tooltip and a Create filter do not print it. Each definition needs a visibility setting (shown, shown once assayed, never shown as a number), and the tooltip, Jade and the filter attribute must all obey it. Not in the plan.
- **Carry is framed too narrowly as "through Create".** A furnace, a crafting table, a cutting board and a Multiblocked2 recipe all give a fresh output stack, so graded ore becomes ungraded ingots in the first furnace. Generated variants are the baseline for every recipe type that is not the pack's own; the patch into Create is an optimisation of one of them.

### Heddle and everything

**Fails the plan's own rule:** placed items (above). **Passes but is early:** rooms and fields, which have Hand and Hearth as the certain user and Stint's instruments as the second; the plan already defers them. Note that the gas engine has its own notion of a room (`gasAddRoom`, `gasRoom` in the textile plan); two definitions of "enclosed" in one pack will disagree at a door, so when Heddle's rooms are built Effluvia should use them or the reverse.

**Missing, and three mods will each rebuild it:**

| Missing piece | Who rebuilds it otherwise |
|---|---|
| Numbers from a context, and curves over them ("score to quality", "quality to difficulty", "value to rate") | Every mod's rule vocabulary: Knack, Stint, Hand and Hearth, Haft and Helm |
| Outcomes (what a finished process, stint or interaction does) | Stint, Hand and Hearth, Haft and Helm's bench |
| Acting on the world as a player | Knack, Stint; Effluvia if gas ever alters blocks |
| Timed input | Knack, Stint |
| Per-player activity state, its sync and its endings | Knack, Stint |
| HUD pieces (a meter, a beat ring, a timer) | Knack, Stint |
| "This stack contains these named stacks" | Knack, Qualia's tooltips, Haft and Helm |
| Emit and read a medium at a cell, with a reply | Hand and Hearth and Effluvia; also what lets the script gas engine stand in until the switch |

For numbers and conditions, vanilla already has the two registries the plan needs: loot predicates, which the plan uses, and loot number providers **[checked: `BuiltInRegistries` in the 1.21.1 client jar has both `LOOT_CONDITION_TYPE` and `LOOT_NUMBER_PROVIDER_TYPE`; that a mod can register its own types into the second, as it can the first, is memory]**. Using both bounds the vocabulary to something already documented. The same jar shows the size such a vocabulary reaches when it is allowed to grow: vanilla 1.21's data-driven enchantments have their own registry of effect types (`ENCHANTMENT_ENTITY_EFFECT_TYPE` **[checked: the field exists]**). I do not recommend storing knacks as vanilla enchantments (that registry does not reload, the grindstone strips it, and every tooltip would say "enchantment" **[memory]**), but its list of effect types is a ready-made survey of what "effects as pieces a script composes" will be asked to cover.

**The KubeJS binding as "a compatibility mod" is the wrong shape.** A single KubeJS compatibility jar depends on all seven mods and every profession needs it, so it is the one jar that can never be removed and that changes whenever any mod does. KubeJS, Jade and EMI all find plugins through their own discovery, and a plugin class is never loaded when its host is absent **[memory]**. Each suite mod should carry its own plugin for each (section 6, decision 8).

### Effluvia and the rest

The line is in the right place: Effluvia owns gas, registers "gas in a cell", and nothing else knows how gas moves. Three things to state:

- **The emit interface belongs in Heddle and must reply** (how much was accepted). With no gas engine installed the reply must be "all of it, vented", or every retting vat fouls in a world without Effluvia.
- **A chain that passes through a gas loses its quality** (thistle to thistledown gas to fluid to spout). Say so as a rule: gas steps, and fluid steps if decision 4 is no, are quality-blind, and quality resumes from the item on the other side of the step.
- **"Settled from elapsed time" and gas do not mix.** Gas exists only in loaded chunks. A process with a gas dose is either frozen while unloaded, so it does not advance "while the player is elsewhere", or it continues at the last seen rate, so a player sets up perfect conditions, leaves, and they are never checked again. The plan allows either per dose; the Tailor's retting has to pick one, and the choice should be the author's.

## 2. Whether professions can really be data

I worked three cases from the pack's own designs.

### The moth frame with sixteen worms (textile plan 2.4)

What it needs **[checked against the plan's text]**:

1. Sixteen slots, each a small state machine (empty, egg, worm, cocoon) with timed transitions. A table: declarable.
2. A shared pool ("the leaves' share is used up as worms eat") drained at a rate that depends on how many slots are in the worm stage, with a branch when it runs out. This is arithmetic over an aggregate plus a conditional. In JSON it needs expressions.
3. **Settling.** The plan forbids ticking and settles from elapsed time. Sixteen timers that change a shared drain rate as they fire cannot be settled by one multiplication: the engine has to step from event to event (next transition, advance the pool, repeat). So Hand and Hearth's process core is a small discrete-event simulator with rates that are constant between events, not "doses accumulated inside windows". That is the mechanism the plan has not named, and it is the real size of phase 3.
4. An outside caller: a moth "seeks a leaf-lined frame with a free slot" within sixteen blocks and adds an egg. So the block needs an operation other code can call, and the mod needs an index of sites that answers "nearest site of this type where this is true".
5. **The moth itself**, an entity with custom goals. No suite mod covers entities. Today it is EntityJS script, which works, but then the profession is not "a script on these mods", and the Cultivator, the clams and anything bred will meet the same gap.
6. Sixteen separately drawn and separately clickable contents, with a model per stage. Declarable: a grid of positions, a model per stage, a box per slot. Static contents should be drawn into the chunk's mesh, with a block-entity renderer only for what moves; a renderer call for every worm in a silk farm is the expensive way **[memory]**.
7. A harvest trigger from a condition (steam below) that ejects every cocoon downward: a condition, then a list of actions.
8. Quality of the cocoon from the leaf's quality and the crowding: numbers and curves.
9. Deployers and funnels working it, which follows if every interaction goes through the block's ordinary use method.

Items 1, 6, 7, 8 and 9 are data. Items 2 and 3 are data only if the mechanism supplies event-stepped settling and a small expression vocabulary. Items 4 and 5 are code somewhere.

### The tempering bed read by colour

1. A workpiece whose heat is a function of time, on a stack in a hand: the time-varying value above. Not a site process.
2. The bed raises heat along a curve set by fuel and air; the client must draw the colour without a packet every tick, so the client evaluates the same curve from a start time and a rate. The definition must therefore be exact on both sides: a piecewise curve, declarable.
3. A colour ramp from a number: declarable. A way to read it for a player who cannot tell the colours apart: not in the plan.
4. Pulling it at the right moment: a process window judged at an interaction, not at completion. Declarable if windows can be read at any time.
5. The interaction grammar: tongs holding a piece on an empty bed places it; empty tongs on a full bed takes it; a bellows adds an air dose per pump. A table of (held item, part hit, state) to outcomes: declarable, and it is the same table a moth frame's leaf and cocoon clicks need.
6. The value must stay hidden from Jade and the tooltip (above).

**This case is almost entirely data**, provided Qualia has time-varying values and the interaction table exists. It is the best evidence that rule 1 can work.

### The Carpenter reading a tree's shape

1. Walking Dynamic Trees' branch graph and classing runs into straight, crook, fork and burl is an algorithm over a graph. It is Java. Data can hold the thresholds, not the classifier.
2. It will live in the Dynamic Trees compatibility mod. That satisfies rule 1's letter and shows what rule 1 does in practice: craft-specific Java does not vanish, it moves into whichever jar is not named after a craft.
3. Stint needs **target providers**: given a clicked block, return the group of blocks and its values. The flood fill through a tag is the default one; the tree reader is a second. This is a Java interface (tier three) the plan does not list.
4. Timber carrying shape, length and class is many values per item; it only works because timber is a part, not stock.
5. Decision 9 (rebuild cultivation) can delete the whole case. Nothing for the Carpenter should be built until it is answered.

### Where "declare it in data" turns into a language

At three points, in every case: **arithmetic over several things** (the pool, crowding, blends), **branching on state that is not one enum**, and **anything that must be settled over a long gap**. A JSON format that handles all three has variables, conditionals and iteration, and is a worse programming language than the one KubeJS already gives the pack.

### What the plan should do

1. **Three layers, stated in rule 1.**
   - *Data* (JSON, or a KubeJS builder that writes it): definitions, structure (slots, parts, boxes, models, stages), curves, windows, interaction tables, and rules of the form condition, numbers, outcomes over a closed vocabulary. **No variables, no loops, no user-defined functions.** When a profession needs one, it has left this layer.
   - *Script callbacks* (KubeJS server scripts, named from the data): behaviour the vocabulary cannot say. Under a contract: server side only; never drawing, timing windows or prediction (the part-by-part page already says a script can tune a timed step, not be one); written as "settle from this state over this many ticks", never "tick"; and each must declare what a recipe viewer should show, or pillar 5 is broken by every callback.
   - *Java in registries*: step types, effect pieces, block kinds, renderers, target providers, condition, number and outcome types.
2. **An escape hatch, named.** Rule 1 as worded ("never a reason for a craft mod") leaves one honest and one dishonest route for Java that has a single profession as its user. The dishonest route is to dress it as generic inside a mechanism mod, which is how a generic block grows an option per client (the part-by-part page argued exactly this before the structure changed). The honest route is one jar for the pack's own content code, not named after any craft, that only registers into the mechanism mods' registries, with rule 2's test deciding when a piece moves into a mechanism mod (when a second profession uses it). I recommend the honest route. It is the author's to accept, since it bends "no Java per profession" from "none" to "one shared jar, by exception" (added decision A).
3. **Split what is registered from what reloads.** A block's ID, properties and shape set are fixed at startup; stages, rates, rules and curves reload. "Block types declared in data" must mean a startup declaration (KubeJS builder types are the natural place **[checked: EntityJS's plugin in `reference/source/EntityJS` registers its own builder types through `registerBuilderTypes`, so another mod's plugin can]**) plus reloadable behaviour. The plan does not make the cut, and an author who expects `/reload` to add a block will be surprised.
4. **Design the scripting surface first, on paper.** The plan has three lines saying a scripting surface is undesigned (Knack) and no section on it, yet for a pack whose professions are scripts the surface is the product. In phase 0, write the Prospector's whole script, the Tailor's first stages and the moth frame as the profession author would want to write them. Two or three days. It is the cheapest possible test of rule 1 and it will find the vocabulary's gaps before they are code.
5. **Give entities a home or say they have none.** Either EntityJS is the declared answer for creatures (and the moth's frame-seeking goal is a script that calls Hand and Hearth's site index), or decision 9's eighth mod is "living things: growth and heredity" and covers moths and clams as well as crops.

## 3. False assumptions

### Checked by me

- **A Java mod's plugin can supply builder types to KubeJS startup scripts.** `reference/source/EntityJS/src/main/java/net/liopyu/entityjs/EntityJSPlugin.java` overrides `registerBuilderTypes(BuilderTypeRegistry)` and registers its own entity builder types (fourteen in the lines I read); `entityjs` is enabled in `reference/modlist.csv`. The plan's "[unverified from another mod]" is answered for the hook itself. Not checked: that the clone matches the installed jar's version, and block or item classes specifically (EntityJS registers entity types).
- **No claims mod and no vein-mining mod is installed.** I listed all 298 rows of `reference/modlist.csv`: FTB Library, Quests, Teams and XMod Compat are there; FTB Chunks and FTB Ultimine are not.
- **Mods in the list the plan's safety claims do not name.** Effortless Building (`effortlessbuilding`) places and breaks blocks on a player's behalf; Zombies Break & Build (`zbb`), Alex's Caves and Mowzie's Mobs destroy or move terrain; `c2me`, `lithium`, `modernfix` and `sodium` are all enabled. The gameplan's hardness spike row says "the pack's building and digging mods" and drops the names the part-by-part page had; put the names back and add Effortless Building.
- **Dynamic Trees has eight addons installed** (`dtbop`, `dtbwg`, `dtterralith`, `dtbetterend`, `dtbetternether`, `dtru`, `dttwilightforest`, `dynamictreesplus`): the cost side of decision 9.
- **The Enchanter is one of the ten professions** in the gameplan's own list while enchanting is removed. The plan never says what the Enchanter now does.
- **Vanilla 1.21.1 has a player attribute for block break speed.** `javap` on `net.minecraft.world.entity.ai.attributes.Attributes` in Prism's `client-1.21.1-20240808.144430-srg.jar` shows `BLOCK_BREAK_SPEED`, `MINING_EFFICIENCY` and `SUBMERGED_MINING_SPEED`, and `net.minecraft.world.entity.player.Player` reads all three in its code. So Momentum and Surge can be a transient modifier on that attribute. That vanilla sends attribute modifiers to the owning client is memory; if it holds, the plan's worry that "break speed is computed on both sides, so the value must be synced" goes away with no break-speed event and no payload of the pack's own. **This changes the Knack table's "a break-speed change" from effect code to one line of data.**
- **The server is told something when mining stops, but not what the plan needs.** `MultiPlayerGameMode.stopDestroyBlock()` and `startDestroyBlock(...)` both send `ABORT_DESTROY_BLOCK` (same jar, `javap -c`). When each is called (on release while breaking, and when aim moves to another block) is memory, as is that nothing is sent on a release while looking at air. So the critique's "[unverified]" claim is right in substance, the hold-state message is the right call, and it is one small payload: not a risk.
- **Hardness -1 stops vanilla pistons and Create contraptions.** `PistonBaseBlock.isPushable` compares `BlockState.getDestroySpeed` with `-1.0f` (same jar), and Create 6.0.10's `com.simibubi.create.impl.contraption.BlockMovementChecksImpl.isMovementAllowedFallback` does the same (`node tools/jar.js class create-1.21.1-6.0.10 ...`). Two caveats: Create's check is a fallback, so a registered movement check from another mod could allow the block; and this is the code, not the game. The gaps are elsewhere **[memory]**: the wither and the ender dragon are stopped by block tags, not hardness; explosions by blast resistance (the plan sets it); and a mod that sets a block directly by nothing at all.
- **A deployer does not ask what class a held item is.** Create 6.0.10's `DeployerHandler` has no `instanceof` or cast to any vanilla tool class (the only item classes it tests are `BlockItem`, `BucketItem`, `MobBucketItem`, Create's own `SandPaperItem` and `CartAssemblerBlockItem`), and it works through `ItemStack.useOn`, `ItemStack.mineBlock`, `ItemStack.onItemUseFirst` and `BlockState.getDestroyProgress`, all of which are answered per stack. I read that one class only (the deployer's block entity and its recipes were not read). The spike row "does a deployer accept an assembled tool that is not a vanilla tool class?" is very likely a yes.

### From memory, so still to be confirmed, but each changes a part of the plan
- **Unbreakable ore has side effects the plan does not list.** Hardness is a property of the block, not of a place: ore a player has placed (as decoration, or carried with a future silk tool) is as unbreakable as ore in the ground, a builder cannot tunnel through a vein, and a creative-mode cleanup is the only removal. The no-skill finish (decision 7) covers the first two.
- **A quality component survives anything that copies a stack through the game's own codecs** (chests, belts, vaults, packages, backpacks), so I expect the first spike row to pass. What it does not survive is anything that builds a new stack from an item: every recipe output, compacting upgrades in storage mods, and crafting through Polymorph. The spike row asks "does it still merge", which is the easy half; the row that matters is "where is a fresh stack made", and the answer is "everywhere a recipe runs".

### Assumptions that are not about code

- **That quality is its own reward in phase 2.** The Prospector ships before anything consumes a grade (the Metallurgist is phase 4). The play stop "is skilled mining fun?" would be run with a reward that does nothing. The mix (change 5) at least makes the reward countable; one sink should exist by the play stop, even if it is only the merchant paying more for the better grade.
- **That enchanting can be removed when knacks arrive.** Five mining knacks do not replace what vanilla enchantments do. Silk Touch is a builder's tool (glass, ice, grass, coral); Fortune and Looting are yield; Protection and Feather Falling are survival; Mending and Unbreaking are the whole durability economy, and their replacement (Haft and Helm) is phase 5, the better part of a year later. The plan does not say in which phase enchanting is switched off. A ledger of every vanilla enchantment and where its function goes (a knack, a quality's effect, a tool's shape, or gone on purpose) is missing, and so is the date (added decisions B and C).
- **That weeks of agent work are the constraint.** The author makes all art. Every data-declared block, overlay, HUD piece, part layer and worm stage needs art that only the author makes; placeholders carry the play stops but not the pack. The plan's weeks contain no art time.
- **That lanes can run side by side.** Code conflicts are not what limits a second agent here; the account's weekly usage is (this review was run with the meter at 92%). The Effluvia lane spends the same budget as the main line and adds no new play.
- **That five people will take a stint on every vein.** It depends on how many veins an hour a player needs. Factorio-scale factories (pillar 2) cannot be fed by hand whatever the stint feels like, so the drilled veins must carry volume and the hand veins quality. Said that way, the fatigue risk is bounded, because nobody is asked to hand-mine in bulk (decision 7).
- **That "most of a year" ends in a pack.** Six phases build seven mods and four of ten professions' first stages. The earlier quest design was set aside as too large at about 1,460 quests; this plan is larger in engineering and still leaves the content of ten professions to write. There is no cut line in the document (section 7).
- **That friends play on a dedicated server or a hosted world.** Client-only classes loaded on a server crash only there. Nothing in phase 0 loads the suite on a dedicated server.

## 4. The build order

### The Prospector or the Tailor first

**The Prospector, but not as phase 2 is drawn.** The reason to go first is information: whether skill on a tool is fun is the newest and least proven idea in the plan, it is cheap to find out, and everything the author said last depends on it. The Tailor's design is settled and its first playable moment sits behind the largest mod in the suite and the undecided carry question.

But phase 2 as drawn bundles five knacks (the astral tool alone has a long tail of ways to end), a whole second mod, vein grouping, in-world steps with client prediction and the harvest into five to seven weeks with one play stop at the end. Split it:

- **2a, two to three weeks: Knack with Momentum, Surge and Tempo striking, on plain stone.** No veins, no Stint, no Qualia. **Play stop: is skill on a pick fun?** This is the earliest the author's central question can be answered, about five weeks from the start.
- **2b, three to four weeks: Stint with one step type and one target provider; unbreakable veins; the harvest with the score setting the mix; a no-skill finish.** **Play stop: the tenth vein; and can the newest player get copper?**
- Sequenced mining and astral mining after 2b. Sequenced mining reuses 2b's designated-block work; astral mining is the costliest knack and the least in doubt as play.

And take the one thing the Tailor-first order would have proved, carry, into phase 1's play stop: one generated-variant recipe through a furnace and a Create press, not only "a graded item through a belt, a filter and a chest". Data-model mistakes in Qualia are the costliest to find late.

### Missing from phase 0 and the spike

1. The paper scripts (section 2).
2. The three envelope decisions (section 5) and the enchantment ledger.
3. **A feel test.** Every spike row is plumbing with a yes or no. None asks whether a timed strike judged on the client feels right on a real connection with the pack's client load. One day of throwaway code, and it is the row phase 2 stands on.
4. A dedicated-server load of every jar as part of the build's check.
5. The quality tooltip under Tooltip Overhaul (in the part-by-part page as a doubt, not in the spike).
6. The fresh-stack list: recipes in a furnace, the crafting grid, a storage mod's compacting, a Multiblocked2 recipe.
7. Named mods in the hardness row (above).
8. A cost test of a script callback called for a few hundred sites at once, since layer two of rule 1 rests on it.
9. Drop two rows: the chunk-attachment row, if Hand and Hearth's own blocks use block entities (below); and the placed-entity "at scale" clause.
10. Three rows are now confirmations of ten minutes each, not open questions, because the code was read (section 3): a Java mod's builder types from a startup script, a deployer holding a tool that is not a vanilla tool class, and hardness -1 against pistons and contraptions. Run them in game anyway; do not let a placement wait on them.

### The most underestimated phase

**Phase 3, six to nine weeks.** It contains: an event-stepped settling engine; a declarative schema for block types with a shape per layer; per-part boxes and picking; drawing of contents; hopper, funnel and belt handling; kinetic input through a Create compatibility mod; the interaction table; carry through Create, which is undecided; and the Tailor's first stages coupled to the old gas engine through an interface that does not exist yet. The plan itself calls the block types "the largest piece of work in the suite". I would plan twelve to eighteen weeks and expect the first generic block kind to be rewritten once after the second profession uses it. (These weeks are my judgement, as the plan's are its.)

Second: **phase 4** hides rooms and fields, with their cache invalidation, inside four to six weeks that also hold two professions and the first machine-and-stint block. Third: the astral tool.

**One simplification inside phase 3.** The plan keeps process state in chunk attachments "never a ticking block entity", and spends a spike row on C2ME. A block entity that does not tick is not a ticking block entity. For Hand and Hearth's own blocks, state in the block entity, settled when it loads or is touched, uses the save path every mod already depends on, and moves with a Create contraption, which attachment state does not **[memory]**. Keep attachments or saved data for state on blocks that are not ours (a vein's record), where saved data per dimension is enough at five players. That removes C2ME from the critical path.

### Running in parallel

After phase 1, with the interfaces in Heddle fixed:

| Lane | Works in | Collides with |
|---|---|---|
| Knack | `knack` | Heddle only |
| Stint | `stint` | Heddle only, **if** timed input, the activity arbiter and world actions were finished first by one agent |
| Carry: the generator, the validator, the Create compatibility mod's filter | Build tools, the compatibility mod | Qualia's definition schema |
| Effluvia | `effluvia` | Heddle's medium interface |
| Build, test rigs, the tester-pack path for suite jars | `tools/`, the root build files | Everyone, through the root build: one owner |
| Profession scripts | `minecraft/kubejs/` | Nothing in Java; they churn as interfaces move |

Two rules make it work: **Heddle has one owner**, and other lanes ask for a change instead of making it; and a change to an interface is its own task branch, merged before the lanes that use it. Knack and Stint cannot start side by side until the shared pieces are in Heddle, which is a further reason for 2a before 2b.

### Where the author must play

1. End of phase 1: a graded item through a belt, a chest, a furnace and a press. Ten minutes.
2. End of 2a: before Stint is started.
3. End of 2b: the tenth vein, and the newest player's first copper. This gates phase 4's hand stations, not phase 3.
4. After the first Hand and Hearth block worked by hand (the retting vat and one layer stack), before more block kinds are added.
5. **Wear, long before phase 5's drawing.** "Is upkeep a pleasure or a nag?" needs symptoms and a bench on one fixed tool, not assembly and not a composite model. Put that slice (two to three weeks, or a KubeJS prototype on a vanilla axe) before the ten to fourteen weeks of the costliest client work in the suite, so a "nag" verdict costs weeks and not months.

## 5. What is undesigned at the centre

The order leaves room to design both, with one condition: a handful of choices that fix data shapes are made before phase 1. Code written in phases 1 and 2 will otherwise decide them by accident. Phase 2 has to give players knacks somehow; whatever placeholder does that (a recipe, a command) becomes the design unless it is labelled a placeholder in the play stop.

### How a knack is acquired: what to fix now

1. **The carrier.** The plan says "a tool, a piece of equipment or a player". Fix one resolution order now: a player's knacks are those bound to the player, plus the held stack's, plus worn equipment's, plus those on parts nested in any of them. Decide whether a part may hold one; if it may, parts must be stacks (below).
2. **Scarcity.** The author's sentence about player a and player b only means something if a tool cannot have everything. Fix that a tool has a small number of slots (I would start with one active and one passive) and that knacks can exclude each other. The number can change; the model cannot easily gain slots later.
3. **Two sources of a knack, both supported.** Conferred (written on the stack by an outcome) and derived (a rule over the tool's qualities and parts: "a folded head with a rowan haft holds Tempo"). Derived knacks are where the author's three asks meet: qualities with a function, equipment whose build decides what it does, and skill at the forge deciding what a tool can hold. I recommend derived as the main route and conferred as the Enchanter's craft, but only the support for both has to be decided now.
4. **Cost.** If the cost of using a knack is wear, Knack needs no resource of its own and upkeep gets a reason. Decide yes or no; it settles whether Knack has a charge store.
5. **Acquisition is an outcome, not a part of Knack.** Knack should hold grant, revoke and slot rules. The loop (a station, a rite, a stint at an altar) is the Enchanter's script on Hand and Hearth and Stint, which is the author's direction applied to the one profession the plan forgot. The gameplan's Knack table lists "Acquisition" as a part of Knack; move it out.
6. **What is not mining.** The direction has five abilities for a pick. Axes, shovels, hoes, weapons, bows and armour lose enchanting on the same day. Nothing need be designed now, but the ledger (added decision B) has to exist so the removal is not a cut.

The rest (the rite, the choice, the fiction) can wait for the 2a play stop, and should.

### How equipment is built: what to fix now

1. **Parts are item stacks nested in the assembly** (section 1). This keeps Qualia's component format free of any notion of parts.
2. **One class, one registered item per verb**, and every gate in every mod asks the stack's tool rules.
3. **Vanilla tools stay** as the crude tools one click away (pillar 1; both research notes agreed). So knacks, stints and tool gates must work on a plain iron pickaxe. Phase 2 forces this, which is a point in the order's favour.
4. **The names of the ore and metal qualities, provisionally.** The stint in phase 2 writes a quality on ore; which one is the author's still-open question ("what other qualia could we apply to metals?"). The alias table in the plan makes a rename cheap, so a provisional name is enough, but the number of levels and what absence means are not cheap to change.

The building experience itself (the two researched designs) should wait until after the wear play stop.

## 6. The open decisions

| # | Decision | Recommended answer | Why | Cost |
|---|---|---|---|---|
| 1 | The bar | Removable without a crash, tested with everything installed. Add one automatic check: each mod loads on a dedicated server with only its declared dependencies | Subset independence buys nothing for one pack and five players; the load check keeps the boundaries honest | No mod can be released alone without more testing |
| 2 | Where IDs and art live | Everything `faetouched:` through KubeJS builder types the mods supply; definitions in the same namespace | One namespace for the ID rule, recipes and the visualizer; one art folder for the author. The hook is used this way by an installed mod **[checked: EntityJS]** | KubeJS is required in fact; a new block needs a restart; a removed mod leaves a failing script line |
| 3 | Carry through Create | Generated variants only. No patch | With three levels, absence as plain and a mix of grades, the count is two extra recipes per step and material. A patch across nine Create classes is paid again at every update | Two graded inputs never meet on a Create machine; the viewer needs variants hidden, which is unverified |
| 4 | Qualities on fluids | No, for now. Write Qualia's interface against "something that holds components" so fluids can join | Nothing to verify in three mods' tanks; the first three professions do not need it | Graded liquids travel in vessels or are distinct fluids; revisit before the Alchemist |
| 5 | Retiring enchanting and anvil mods | Yes, but not before the ledger exists and knacks can be earned in survival. Keep Easy Anvils (renaming, repair) until Haft and Helm's bench replaces it | Otherwise the pack spends months with no enchanting, no repair comfort and five pick abilities | Enchanting and the new system overlap for a while in the author's own instance; do the removal on a test pack first |
| 6 | The first profession | The Prospector, as 2a then 2b, with a carry slice in phase 1 | Section 4 | The Tailor's proof of processes comes later |
| 7 | How a vein stint feels | One steady beat for the whole stint, under about thirty seconds. A started stint always resolves: walking away, a timeout or a logout ends it at the score so far. A no-skill finish gives the full count at plain grade. Hand veins are finite and graded; drilled veins are endless and plain | A steady beat is where flow comes from. "Always resolves" removes saved vein state and free retries at once, which the plan treats as a trade. The floor serves pillar 1. Plain drilled ore keeps skill worth something after automation | A crash mid-stint costs part of one vein's grade |
| 8 | Reach of the compatibility rule | Separate mods only where there are mixins or hard class references into a large, changing mod: Create, Dynamic Trees, AgriCraft if kept. KubeJS, EMI or JEI and Jade as a plugin class inside each suite mod. Better Combat inside Haft and Helm | Section 1. A KubeJS compatibility jar would depend on all seven mods and be needed by every profession | Each suite mod carries optional code that must never load without its host; the dedicated-server check has to cover it |
| 9 | Cultivation as an eighth mod | Do not decide yet, and build no Dynamic Trees or AgriCraft compatibility until decided. My lean: keep Dynamic Trees (eight addons of content **[checked]**); if anything is rebuilt, make the eighth mod "living things: growth and heredity" so it also covers moths and clams | An eighth mod named for a domain breaks rule 1's spirit unless it is a mechanism; creatures have no home today | Ten weeks or more if built; the Carpenter and Cultivator wait on the answer |
| 10 | The variant budget | Three levels per quality, two qualities at most on anything that stacks, absence meaning plain; parts unlimited | Nine stacks at worst and three in practice; the mix carries fine skill | Coarse numbers on stock; all nuance lives on parts |
| 11 | How a knack is acquired | Fix the envelope now (section 5): carrier order, slots, conferred and derived, cost as wear, acquisition as an outcome. Design the loop after 2a | The envelope is what code depends on | Phase 2 runs on a labelled placeholder |
| 12 | How equipment is built | Fix the item model now (nested part stacks, one class, an item per verb). Choose the experience after the wear play stop | Same | The author's first ask stays undesigned for months, on purpose |

### Decisions the list lacks

- **A. Where Java with one profession as its user goes:** one shared content jar by exception (my recommendation), or always inside a mechanism mod.
- **B. The enchantment ledger:** for each vanilla enchantment, what replaces its function. Silk Touch first.
- **C. When enchanting is switched off**, as a phase.
- **D. The floor:** may a stint be finished without skill for a plain yield? (I recommend yes; pillar 1 depends on it.)
- **E. What absence of a quality means** (plain, as the middle level).
- **F. Who may see a value:** per quality, in tooltips, Jade and filters.
- **G. Time-varying values:** in Qualia or not.
- **H. The scripting surface's form:** JSON, a KubeJS builder that writes it, and callbacks; and the three-layer limit.
- **I. Where creatures live:** EntityJS, or an eighth mod.
- **J. Unloaded gas-coupled processes:** frozen, or continuing at the last rate.
- **K. Whether the Effluvia port is scheduled or triggered:** see section 7.
- **L. How the game is hosted** (dedicated server or a player's world), which sets what the build must test.

## 7. Everything else

### Risks not listed

- **Art is the critical path** and belongs to one person.
- **The suite becomes the project.** Seven mods can be finished and the pack still be empty.
- **Information leaks** through Jade, tooltips, filters and stacking undo any mechanic built on reading the world.
- **Create moving the pack's blocks.** A contraption carries a block entity's data; it does not carry chunk-attachment state, and a moved vein keeps its hardness and loses its record.
- **A callback language without limits** ends as a second KubeJS codebase the size of the gas engine, the thing Effluvia exists to retire.
- **Quests and trade must match graded items.** FTB Quests item tasks and the market either ignore components or match them exactly; neither is "at least grade 2". Unverified, and nobody has looked.
- **Two quality systems.** AgriCraft seeds already carry per-stack stats **[memory]**; if AgriCraft stays, the Cultivator has a second, unrelated notion of quality.

### Cheaper ways to the same result

- A vanilla attribute modifier for Momentum and Surge **[checked: the attribute exists and `Player` reads it; its sync to the client is memory]**.
- Display and interaction entities for stint props; no shared placed-item layer.
- Block entities that do not tick for Hand and Hearth's own blocks; no C2ME question.
- A stint that always resolves; no saved vein state, no retry problem.
- The score as a mix; no pressure on the variant budget.
- **A HUD-only stint first.** The author's own words allow steps that are "a hud/gui element". A stint whose first step type is a HUD beat is far cheaper than strike points on a rock face and tests the same loop (start, score, harvest, tenth-vein fatigue). In-world steps follow once the loop is known to be worth it.
- The gas engine answering Heddle's medium interface from script, which links gas to every mod with no port (below).

### Already in the mod list **[checked: the IDs are enabled in `reference/modlist.csv`; what each can do here is memory]**

- `photon` (LowDragMC's effects mod) for Knack's particles and trails, and `geckolib` and `playeranimator` for a striking animation, in place of hand-written effect code.
- `ponderjs` and `patchouli` for teaching a stint or a hand station, which pillar 5 needs and the plan does not mention.
- `ftbteams` for "one player or one party holds a vein".
- `astages` and `ftbquests` for gating which knacks a player may be granted.
- `curios` for a knack carried by the player and not by a tool.
- `item_obliterator` and `incontrol` for the removal of enchanting (the table, books, mob gear).
- `supplementaries` and `amendments` already place items on and in blocks; worth one look before Hand and Hearth's part drawing is designed, and they are a compatibility hazard for it.
- `effortlessbuilding`, `zbb`: block changers the guard and the hardness test must cover.
- `entityjs` for creatures; `kubejs_create` and `create_heat_js` for what scripts can already reach in Create.

### What to cut first if it is too large

In order: (1) rooms and fields, replaced by simple conditions and a radius scan until a profession demonstrably needs more; (2) astral mining; (3) values unknown until assayed; (4) qualities on fluids; (5) the composite drawing, starting from one fixed look per verb tinted by its metal, with armour drawing last or never; (6) the patch into Create; (7) every compatibility mod but Create and Dynamic Trees; (8) the latent-field half of prospecting.

**On Effluvia**, inside the author's call: the stated reason for the port is to "more reasonably link it to all of our proposed systems". The Heddle medium interface gives that link whether the engine behind it is script or Java, and the plan already needs it for the phase 3 handover. So the port can be **triggered** (by the first thing the script engine cannot do or cannot do fast enough) instead of **scheduled** as a lane. It is eleven to twenty-three sessions that add no play and draw on the same weekly budget as the main line. If the author wants it now for its own sake, it is still the right lane to run second, because it touches nothing else.

**A cut line for the whole plan:** Heddle, Qualia, Knack, Stint, the Prospector, then Hand and Hearth with the Tailor. That is a pack with skilled mining, graded ore and a hand-worked textile chain. Haft and Helm and the remaining professions are the second release, decided after that one has been played.

## Questions that are the author's taste

1. May a stint always be finished without skill, for a plain yield? Recommended: yes.
2. Does absence of a quality mean plain (the middle) or the lowest? Recommended: plain.
3. Should a knack come mainly from how a tool was made (derived from its parts and their qualities), with the Enchanter conferring the rest? Recommended: yes.
4. Is wear the cost of using a knack? Recommended: yes.
5. One shared jar for content code that has a single profession as its user, or none at all? Recommended: one, by exception.
6. Should a hidden value ever be shown as a number (Jade, a tooltip), or only through an instrument? Recommended: only through an instrument, per quality.
7. Is the first stint in the world or on the HUD? Recommended: HUD first, the world second.
8. Is Silk Touch's function kept for the builder, and as what? Recommended: kept, as a plain tool anyone can make.
9. Is the Effluvia port done now or when the script engine first fails a need? Recommended: when it fails a need.
10. Where is the cut line for a first release? Recommended: after the Tailor's first stages.

## Problems hit and claims not checked

### What I read

- The brief, the gameplan in full, and from the part-by-part page: "The settled structure", the library and feature tables (qualities, carry, conditions, processes, spatial, sync, compatibility packages, abilities, mining, metals, carpentry, alchemy, equipment, where content lives, systems not built yet) and the spike.
- `knowledge/proposals/systems-suite.md`: "What both proposals reached independently" through "The pillars" only.
- `prototypes/textiles/plan.md` sections 1 and 2.1 to 2.4.
- `knowledge/decisions/0013-factories-use-mbd2.md`: the amendment only. `knowledge/design/vision.md` in full.
- `reference/modlist.csv`: every row's ID and enabled state, through a small script.
- `reference/source/EntityJS/.../EntityJSPlugin.java`, lines 25 to 46.
- With `javap` from Prism's bundled JDK on `client-1.21.1-20240808.144430-srg.jar`: `Attributes`, `Player`, `BuiltInRegistries`, `Interaction`, `Display$ItemDisplay`, `MultiPlayerGameMode`, `PistonBaseBlock`.
- With `node tools/jar.js` on `create-1.21.1-6.0.10`: the entry list, `BlockMovementChecksImpl` and `DeployerHandler`.

### What I did not read, and so took from the gameplan's summary

- `knowledge/apis/mbd2-machines.md`, `knowledge/proposals/gas-mod.md`, `knowledge/proposals/textiles.md`, Gemini's critique and the four research notes. Every "[notes]" and "[critique]" mark in the plan is untested by me except where section 3 says otherwise.
- The NeoForge jars. Everything I say about NeoForge (item damage passing through the item with its stack, fluid stacks holding components, plugin classes not loading when their host is absent, registering loot number provider types) is memory.
- C2ME and chunk attachments. I recommend a design that does not depend on the answer instead of answering it.
- Better Combat's per-stack component, Create's filter attribute registry beyond seeing `ItemAttributeType.class` in the entry list, Dynamic Trees, AgriCraft, FTB Quests' matching of components, EMI's ability to hide recipes that arrive through JEI, Tooltip Overhaul.
- Whether the EntityJS source clone is the installed version.
- Every claim of mine marked **[memory]**, and every estimate in weeks, mine and the plan's.

### Problems hit

- A command check ("node-e-backslash") blocked my first command, an inline `node -e` holding a regex with backslashes. Cause: the check working as intended. Done instead: wrote the script to the scratchpad with the Write tool and ran the file.
- `node tools/jar.js class create-1.21.1-6.0.10 com.simibubi.create.content.contraptions.BlockMovementChecks` answered "class not found" (exit 1). Cause: my wrong path; in Create 6.0.10 the class is `com.simibubi.create.api.contraption.BlockMovementChecks` with the logic in `com.simibubi.create.impl.contraption.BlockMovementChecksImpl`. Done instead: found both with `jar.js list` and read the implementation.
- A first filter over `javap`'s output for `PistonBaseBlock` printed only branch lines and no method call. Cause: my `awk` range was wrong. Done instead: reran with a plain `grep`, which showed the comparison.
- A hook note asked for absolute paths in place of `cd` on one command; the later commands used absolute paths.
- The `blockbench` MCP server was reported as not connected. Not needed for this work.
- Nothing was logged to `knowledge/lessons.md` or `log.md`: this run may write only this file. The Create class path above is the one item that could repeat.

