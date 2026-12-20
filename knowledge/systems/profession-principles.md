---
type: Pack System
title: Profession principles
description: The reusable work of the professions design of 2026-11-17 to 21, kept to be cited after the author set it aside as a plan (2026-11-21): its rules (shared cores, prior-tier tech across professions, techniques as unique chains, reused materials), the nine professions, the five tiers with their cores, locked paths and milestones, pair and trio chains and their rewards, signature processes and modulators, the gases it proposed, how it serves the pillars, its build plan, and the generators and data behind the Profession palette, questlines and crossings pages; theorycraft, nothing built.
tags: [quests, progression, professions, npc, design]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T21:18:31Z }
files: [../../prototypes/professions/palette.json, ../../prototypes/professions/palette.js, ../../prototypes/professions/v2/structure.json, ../../prototypes/professions/v2/check2.js, ../../prototypes/professions/questlines.json, ../../prototypes/professions/check.js, ../../prototypes/professions/gas-dossier.js, ../../prototypes/professions/gas-dossier.md]
sources:
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (stages, pillars, the builder and engineer tracks)
  - id: factories
    resource: /systems/factories.md
    title: Factories (frames, filler tiers, schematics as items)
  - id: techniques
    resource: /systems/processing-techniques.md
    title: Processing techniques (the author's 44, 2026-11-18)
  - id: contracts
    resource: /systems/contracts.md
    title: Contracts (what FTB Quests, AStages and the addon support; AStages recipe locks cover vanilla types only)
  - id: choices
    resource: /proposals/exclusive-choices.md
    title: How exclusive choices would work (the three stage stores, mechanics M1 to M7)
  - id: gating
    resource: /proposals/progression-gating.md
    title: How the player moves between stages (the hybrid gate, recommended, no verdict yet)
  - id: easynpc
    resource: /mods/easy_npc.md
    title: Easy NPC Core (dialog buttons, conditions, presets including a fairy)
  - id: compat
    resource: /archive/mods-legacy/easynpc_ftbq_compat.md
    title: EasyNPC x FTB Quests Compat (talk-to-NPC task, dialogs chosen by quest state)
  - id: agricraft
    resource: /mods/agricraft.md
    title: AgriCraft ReReloaded (ore-rooted crops, soils, deployer fertilizers, mutation triggers)
  - id: coe
    resource: /mods/createoreexcavation.md
    title: Create Ore Excavation (veins by biome, drilling fluid drained each cycle)
  - id: checks
    resource: ../../reference/research/2026-11-18-hook-checks.md
    title: Hook checks from the bytecode (section 2, Create Heat JS's functional heat)
---

# What this is

The professions design the author directed from 2026-11-17 to 2026-11-21. The author set it aside as a plan on 2026-11-21 (too large to build as written); this concept keeps its reusable work so later designs can cite it ("see Profession principles"). It is not a plan to build: its stages and plans describe the design as it was written. The current design, a smaller questline built quest by quest, is in [Professions](/systems/professions.md).

# Goal

The author's direction (2026-11-17 and 2026-11-18): NPCs and their questlines separate the kinds of process a player engages with. Each profession has its own focused questline, and the questlines interlace at the level of requirements and processing. Names come later; the roles are fixed.

The author's rules of 2026-11-18: shared cores, prior-tier tech across professions, techniques as unique chains, reused materials. The structure and the rules are on this page; the content is generated from data files in `prototypes/professions/` (see "The generators and checks" below), written in stages:

- **Stage 0:** [Profession palette](/systems/profession-palette.md), the 45 shared cores and the materials list (`palette.json`).
- **Stage 1, written and reviewed** (still waiting on the author's read when the design was set aside): [Profession questlines](/archive/professions/profession-questlines.md), the 90 paths, the milestones and the signature processes (`v2/`, checked by `v2/check2.js`).
- **Stage 2, written and reviewed:** [Profession crossings](/archive/professions/profession-crossings.md), the 144 pair chains (`v2/pairs-1.json` to `pairs-4.json`). Each chain's last step makes its reward; chain materials (intermediates only one chain makes) are capped at 12 per file against clutter; every profession gets 8 of each reward type.
- **Stage 3, written and reviewed:** the 84 trio chains, in [Profession crossings](/archive/professions/profession-crossings.md) (`v2/trios-2.json` to `trios-5.json`, one file per tier). Each has 4 to 6 steps by all three professions; chain materials are capped at 10 per file; every profession gets each reward type at least once in each tier. It took four review rounds (35, 9 and 1 blocking findings). The old trios in `trios.json` were the idea bank and stay as the schedule `check2.js` reads.

# The nine professions

| Code | Role | Domain |
|---|---|---|
| MET | Metallurgist | Metal processing: smelting, refining, alloying, heat |
| SMI | Smith | Metal shaping and machining: parts and tools |
| ART | Artificer | Parts and materials into tools, machines and structures |
| CUL | Cultivator | Plants and fungi, forestry included (the author's call) |
| ALC | Alchemist | Reactions: mixing, distilling, dissolving, transforming |
| ENC | Enchanter | Making and changing things by magic |
| PRO | Prospector | Locating and harvesting raw ores |
| TAI | Tailor | Textiles and leather |
| MAS | Mason | Stone, glass and other architectural materials |

Rejected by the author (2026-11-17): a rancher, a cook, an engineer for power and logistics, a merchant, a wayfinder, a warden and an envoy.

# Structure

**Five tiers**, matched to the vision's stages:[^vision]

| Tier | Name | Story stage | Factories |
|---|---|---|---|
| 1 | Foothold | Survival | Standalone machines and hand routes |
| 2 | Bargain | The merchant | The earliest factory blocks and first frames |
| 3 | Court | The nobility | Modules |
| 4 | Market | The nobility, after the market opens | Bigger frames, higher filler tiers |
| 5 | Muster | The war | The largest frames |

**Shared core.** Every primary tier opens with a core: the machine every player builds and, in 38 of the 45, the technique every player learns, whichever path they take (the [palette](/systems/profession-palette.md) lists all 45). Cores teach 38 of the 44 techniques; the other six live on paths.

**What a tier may use** (the author's rule, 2026-11-18). A tier-n path may use any profession's cores and products from tiers below n; the milestones guarantee those exist, since each needs every profession's tier. It may also use the merchant's goods from tier 2, raw materials, and its own tier's core. It never uses another path's own machines, which a player who took the other path won't have. **What a core reserves** (the author's call, 2026-11-18): only what it adds, meaning its new block, its named heat and its MMR frame. Techniques aren't reserved: any path may use any technique. No path may use a later core's new part, or another profession's same-tier core's new part, early. Generic machines from installed mods (Create's millstone, mixer, crushing wheels, saw, fans, deployer and spout; Diesel Generators' fermenting and tower) are open to every path from tier 1.

**Forks.** The author's call (2026-11-18): after the core, the profession's NPC asks a question, and the answer sends the player down path A or path B for that tier; the other path stays locked until the pack is complete (M5). That makes 45 forks and 90 paths. Both paths make **the same products** (every material the palette sources to that profession and tier) by **contrasting processing**: heat against cold, machine against living, fast and wasteful against slow and clean, day against night, salvage against growth. Each path names its own complication. Every step names its machine, inputs and outputs, and its technique where it uses one, and the checker confirms each input exists by that tier. Because the products are the same, milestones, pair chains and trio chains work whichever path was taken.

**Milestones.** Five of them, M1 to M5. Each needs every profession's primary tier, by either path, then one deliverable built from a part by each of the nine. That is where the professions depend on each other. M1 calls the merchant, M2 brings the first noble, M3 builds the market engine, M4 is the gift that brings the rulers' offer, and M5 is the gate home. **No milestone ever needs a pair or trio chain.**

**Pair chains.** Every pairing of two professions (36 pairings) has **four** processing chains that use functions from both, **one in each of tiers 2 to 5**: 144 chains (tier 1 is primary only). The author doubled them from two (2026-11-18).

**Trio chains.** One chain for every set of three professions (84 sets), the author's call (2026-11-18): set pieces only all three crafts can run together, with grander rewards.

Each pair or trio chain's steps use all of its professions, and each chain gives one reward:

| Reward | What it is | How it's gated |
|---|---|---|
| **Filler** | A better filler block for one factory category | Made by the chain's last step: the chain is its only recipe |
| **Frame** | A new factory frame | Made by the chain's last step as a schematic (whether a pack-made schematic works in Create 6.0.10 is to check)[^factories] |
| **Gear** | Thematic equipment | Made by the chain's last step |
| **Modulator** | An alternative route to an end product, as a change to one of the pair's signature processes (below) | The chain's last step makes the modulator, or the material, tool or vessel it adds |

**The schedule is balanced.**

- **Pairs:** with one chain per pairing per tier, every profession has exactly **eight pair chains in each of tiers 2 to 5** (32 in all), and each tier has 36.
- **Trios:** the 84 sets are spread by a search so that every profession is in exactly **seven trios in each of tiers 2 to 5** (28 in all), and each tier has 21. The search leans trios of the earthy crafts (Prospector, Metallurgist, Mason, Cultivator) early and those with the Enchanter or Artificer late.

So in each tier from 2 on, a profession has its primary path, 8 pair chains and 7 trio chains.

# Signature processes and modulators

The author's principle (2026-11-18): *start by making x with y. Later, unlock z. Adding z makes x produce y differently, with new complications to solve.* z can be anything that changes the possibility space: a material, a structure, an insertable module, an adjacent process, a biome restriction.

Each profession owns one to three **signature processes** (20 in all), each founded by a shared core and kept for the whole game. Each process has a ladder of **modulators**: so far the ones that come with later cores, so every player gets them; pair and trio chains add theirs. Each modulator has three parts:

- **a kind:** material, structure, module, process, place, condition or tool;
- **what changes:** a new output, a better ratio, a different form;
- **a new complication:** a byproduct to route, a vessel used up, a timing window, a condition, a supply to keep up.

Because a chain's modulator always attaches to a signature process, **a chain's modulator always reshapes a process the player already runs**. For example, the Metallurgist's Bloom (bog ore into a bloom, hammered to bog iron) gains a cementation chest with the tier 3 core (blister steel, after a long sealed soak) and a tatara with the tier 5 core (graded tatara steel, from a furnace rebuilt every run).

Every one of the author's 44 [processing techniques](/systems/processing-techniques.md) is taught somewhere: by a core or on a path.[^techniques] The table at the end of [Profession questlines](/archive/professions/profession-questlines.md) shows where each technique is taught. Phytomining with AgriCraft's ore-rooted crops[^agricraft] and drilling fluids[^coe] come from the metal-processing brainstorm of 2026-11-18, as do the tatara and glamour stripping in running water.

# Gases

The author's request (2026-11-18): add [gases](/systems/gases.md) where they make a process more interesting, fictional ones included, in an appropriate number. A survey of every path and pair chain found 66 candidates; about 40 are applied, where a gas gives the player a problem to solve (vent it, catch it, scrub it, keep it from a fire, let it pool where it is useful), not decoration. The trio chains were written with the same rule: 24 of the 84 use a gas, in 37 steps, reek and firedamp most.

Five gases were **proposed** by this design; the [gas engine](/systems/gases.md) has carried them since 2026-11-19, and its concept holds their current numbers and reactions (this table is the design's first proposal):

| Gas | Direction | Inside | Reactions | Where it comes from |
|---|---|---|---|---|
| reek | sinks | blindness, hunger | a full cell over water becomes vitriol; sours glimmermist into reek | roasting and smelting (it fills Ore Roasting's missing fumes), cupellation, the rubber-curing cauldron and cinnabar sublimation |
| argent | sinks, very heavy | mining fatigue, nausea | a full cell beside ice or rime condenses back into quicksilver | retorts, heated or patio amalgam mixing, cinnabar sublimation and flaking amalgam |
| rime | sinks | slowness | fire or lava turns it to steam; with steam it makes condensate | packed ice in frozen hollows (a script; no machine makes it); pooled under a basin it runs the cold and chill heats |
| firedamp | rises | none | flashes weakly beside fire (not torches) and leaves carbon dioxide | seeps at deep drills and extractors, rock-oil wells, coke ovens, pitch coking and cooking, the sea-fire mix, the Gasworks (scrubbed bog miasma) and the Prospector's bloom seed |
| zephyr | rises fast | slow falling | inert to fire; lava turns it to steam | a captured fae wind, from the Enchanter's tier 3 |

What the quests ask of the gas engine (several are built; [gases](/systems/gases.md) says which):
- **Reactions**, all of the existing kinds (gas beside a block, fluid or gas, with a gas or fluid result): reek over water becomes vitriol; glimmermist beside reek becomes reek; argent beside ice or rime condenses into quicksilver; glimmermist beside ice or rime condenses into moonwater (the "Dew at Dawn" chain); rime beside fire or lava becomes steam, and with steam makes condensate; firedamp beside fire flashes and leaves carbon dioxide (whether a rule can explode and leave a gas at once is to check); zephyr beside lava becomes steam.
- **Scripted emissions** where a machine can't output a gas: a seep on a drilled vein (firedamp, carbon dioxide), rime breathed by packed ice in frozen hollows, flues and hoods over kilns and boiling cauldrons, fire-setting at a rock face, the salvage cupola's argent, nitre walls (and the saltpetre-wall filler) breathing bog miasma and carbon dioxide, the breathing vault giving off glimmermist once primed,  and frames that leak a layer of their gas at the hatches each run until a felted or oilcloth seal is fitted.
- **Blocks that read the gas beside them**: the cold and chill heats, which read rime pooled in the cell under the basin; ice moulds kept from melting in rime; annealing beds and the Arbor Dianae jar under a carbon dioxide blanket; the steam hood and the curing yard, which work while their cells hold steam; vapour chambers that need glimmermist (or chlorine, in The Purity Threshold); the baghouse's fume bags, which catch reek; the knotted net, which flies only in a column of zephyr; the casting pit, which takes a pour only while no reek lies against it; the white-lead stack, which converts only while carbon dioxide lies against it; brimstone sacks, which take in reek lying against them and drop brimstone when beaten out; placed loam moulds, whose wax pattern melts near heat or light unless rime lies against them; the wind-loft bench, hung under the roof, and the swan loom (an MMR function), which work only while zephyr fills the cells around them. A placed block fills its own cell, so a block reads the gas in the cells beside it.
- **Script blocks that burn a piped gas** (the gas reaches them as a fluid, so they ask nothing of the clouds): the spinning pontil's hydrogen blowpipe and the japanning stove; a broken pipe that ends open vents the gas as a cloud.
- **Checks at the player**: the Sapper's gauze lamp, which gutters in carbon dioxide and burns blue in firedamp; the Beaked Mask, whose soaked pads let the wearer breathe in bog miasma and chlorine (the engine must skip a cloud's effects for a player wearing it).

In the data a gas is a byproduct: any step may vent one, and a step takes one as an input only once it is available by tier. Fans, vanilla cooking, the press, the saw and the hammer can't output a gas; a gas there comes from a placed script block (a kiln, bed or hut). The additions avoid engine pieces the gas system doesn't have: gases that deposit items, gas fans and blaze burners as ignition partners.

# How it was to be built

The in-game build plan of the design set aside on 2026-11-21; nothing of it is built. The shape, from what the jars showed for contracts and exclusive choices:[^contracts][^choices]

- **NPCs:** one Easy NPC per profession (the jar ships a fairy preset). Dialogs are picked by quest state through the compat mod, so each NPC has a dialog set for each tier: opening, working, done, waiting on the milestone, and introductions to a partner for a pair chain.[^easynpc][^compat]
- **Quest book:** FTB Quests.
  - **The Nine Crafts:** a chapter group with one chapter per profession, laid out in five tier bands; the primary branch is the spine.
  - **The Convergence:** a chapter for the five milestones.
  - **Pair and trio chains:** one chapter per tier (Crossings II to V), each chain shown in its professions' chapters if FTB Quests can link quests across chapters (to check).
- **Talking:** the compat mod's task completes when a player opens a named dialog. That opens each chapter, each tier, and each pair or trio chain ("take this to the Smith").[^compat]
- **Forks:** the mechanics of [exclusive choices](/proposals/exclusive-choices.md).[^choices]
  - The NPC asks through two dialog buttons (M6).
  - The tier's opening quest has `max_completable_dependents` 1, so completing path A's first quest excludes path B's (M1).
  - Each path's Create and MMR recipes need a path token only that path's quests give or make (M4), since AStages can't lock those recipe types; its crafting-table recipes can also carry an AStages lock (M3).
  - The tier's closing quest needs either path ("one completed"), so milestones read it the same way.
  - M5's reward grants every path stage and token (M7), which unlocks all 45 other paths at the end.
  - Choices belong to the quest team.
- **Gating:** the recipe graph does the locking, as the hybrid gate recommends.[^gating] Primary tiers open through the materials the earlier tier makes. A pair or trio reward is made by its chain's last step, so the chain is its only recipe and the quest is the guide; the chains are optional, so no hard lock is planned (the author's call, 2026-11-18). AStages can't lock Create or MMR recipes per player, so it isn't the lock here.[^contracts] Milestones set an AStages stage as the signal for the merchant, nobles and market (the bridge is still to test).[^choices]
- **Size, roughly:** about 5 quests per primary path (450 for 90 paths), 4 per pair chain (about 575), 5 per trio chain (420) and 15 for the milestones: **about 1,460 quests**. That is an estimate only, and large: a player sees about 225 primary quests, since they take one path per tier.

# The quest visualizer tab

The data files are laid out for a visualizer tab, and the tab exists: the pack visualizer's Professions tab (B-040, [decision 0010](/decisions/0010-pack-visualizer.md), "The professions tab") reads `prototypes/professions/` and shows:

- a 9-by-9 pair matrix, with a chain per tier in each cell, and the trios as triangles;
- tier lanes, with each primary spine split into its two paths, and the pair and trio chains as edges between professions;
- each signature process as a ladder of its modulators;
- the milestones' dependencies.

The same files could later generate FTB Quests' SNBT, or be checked against the quest files once they are written in game.

## The generators and checks

The method of the design set aside on 2026-11-21, kept with its data:

- `node prototypes/professions/v2/check2.js` checks stages 1 to 3, and `--write` regenerates [Profession questlines](/archive/professions/profession-questlines.md) and [Profession crossings](/archive/professions/profession-crossings.md); `palette.js --write` regenerates the [palette](/systems/profession-palette.md). The old `check.js` only checks the old data; its write mode is retired.
- **What `check2.js` checks.** Once all 45 tiers are written, it fails if a technique isn't taught, if a new material is never used as an input, or if a made material has no maker.[^techniques] For pair chains it checks availability by tier, a step by each profession, a technique, the reward made by the last step, modulator targets, chain materials (made by one chain, used later in it, at most 12 per file) and the reward balance. Trio chains get the same checks, plus each set of three in the tier the schedule gives it, written once, at most 10 chain materials per file, and every profession given each reward type at least 4 times across its 28 trios. For every pair and trio chain it also checks that a crafting table or mechanical crafter gets no fluid (a spout, sequenced assembly or hatch takes it), that every item or fluid a step before the last makes is taken by a later step (gases are exempt, since a gas runs as a fluid in machines or stands in the world on its own, so a step may make only gases: the author's call, 2026-11-19), and that the last step uses something the chain made (added 2026-11-19, after reviews kept finding these by hand; it caught 58 faults in the pairs). It also checks steps on ten kinds of machine against their input and output limits, read from the jars (the saw, press, spout, Diesel Generators hammer and wire cutter, the fans, vanilla cooking, kilns, the Ore Excavation drill and the Diesel Generators distillation tower), but not whether a step uses its technique as the catalogue defines it; reviews do that.
- **A known limit:** the palette lumps clay, sand, gravel and flint into one material, so a step that crushes gravel into flint turns a material into itself and changes nothing, and `check2.js` doesn't catch a step whose output is its own input material (found 2026-11-19).
- **The gas dossier:** `node prototypes/professions/gas-dossier.js` writes [gas-dossier.md](../../prototypes/professions/gas-dossier.md): for each of the 12 quest gases, every quest step that makes, takes or mentions it. Rerun it whenever the chains change. Condensate appears in no step (the dossier generated 2026-11-21T02:56Z).

# How it serves the pillars

1. **Two tracks:** professions run the technical processes. Decoration stays free of them, so the Mason's questline is about refractory, fillers and optical glass, not decorative blocks.
2. **Factorio scale:** pair rewards are mostly fillers, frames and modulators, which is the factory growth the vision asks for: more modules, bigger frames, better fillers.
3. **One backbone:** the machines that carry volume are Create, its addons and MMR; the rest come from vanilla or installed mods (the campfire, Modest Magic's altar, AgriCraft's crop sticks), apart from those marked "(new)".
4. **A living economy:** M3 opens the market.
5. **Discoverable:** modulators are recipes and items, so EMI shows them; the few scripted ones (moon phase, random-tick blocks) need an EMI info page.

# Questions kept for reuse

The author's questions from when the design was live, kept for any later design that reuses its parts:

1. Are the five tiers matched to the vision's stages right, with the market opening between tiers 3 and 4?
2. Should every pair chain stay optional, or should some pair rewards be needed later (a frame a tier-5 primary uses)? The author's call on gating (2026-11-18): a pair reward is gated only by its chain being the sole recipe and the quest being the guide, with no hard lock (see "How it was to be built").
3. Who are the nine in the story: fae masters of the realm's crafts, or something else? Where are they met, and do all nine arrive in tier 1?
4. Do friends split the professions in one shared quest team? That fits nine crafts and group milestones, and it matches [exclusive choices](/proposals/exclusive-choices.md), which recommends per-team choices with the group as one party from the start. [Contracts](/systems/contracts.md) proposed party size 1 against merging opposite paths; that would split the professions per player. To raise again when the smaller questline is planned.
5. Which signature processes should be built first as a vertical slice? The Bloom and Parting the Silver use metals already in the pack.
6. Forks in tier 1 ask a new player to choose before they know the realm. Keep them, or let tier 1's choice wait until its second quest?
7. The [branching plotline](/proposals/branching-plotline.md) has its own patron choices. Should some profession forks line up with those (a noble favouring path B), or stay separate? To ask again only if a later questline keeps forks.
8. About 1,460 quests is a lot to author and test. Build all of it, or the primaries and milestones first, with pair and trio chains added tier by tier?
9. With the Prospector's tier 1 smoke hood cut, the quests' first glimmermist is the dew cloths of Dew at Dawn (tier 2); the rest comes from glamour in tier 5 (boiled in a heated mixer, or the Enchanter's cold spring). Should the gas the Enchanter's vapour work leans on come that early, and should its early source stay thin and slow?

# Open questions

- Several modulators need new blocks (a bloomery, a tatara, flaking beds, a bloom seed) and KubeJS random ticks; their cost at factory scale is open (the techniques concept asks the same).
- The tier contents are first drafts; once the materials exist in the pack, the recipe graph tool (`tools/recipe-graph.js`) should confirm the recipes `check2.js` can only check by name.
- Grafting is not in Dynamic Trees (no match for "graft" in its 1.7.2 jar, 2026-11-18), so the grafting bench is a new block.
- The five gases this design proposed (reek, argent, rime, firedamp, zephyr) are in the [gas engine](/systems/gases.md) since 2026-11-19; the gas session is giving every gas at least three reactions from the quests' contexts (the author's request, 2026-11-19), after which quest texts may need to follow. Pooled rime running the cold and chill heats should work: Create Heat JS tests the block under the basin whenever it isn't air, and gas layers are blocks;[^checks] it still needs an in-game test. Firedamp from scrubbed bog miasma (the Gasworks) is a stretch of the chemistry, kept for play.
- Trio chains lean on mod behaviour nobody has checked: the Ore Excavation extractor pumping a KubeJS gas fluid from a pocket (The Hot Blast), a spout handler laying reek on a cold block (The Poison Flue), and an MMR function reading the gas in a hall's cells (The Swan Shirts).
- The merchant's goods are the palette's: coal, cold iron, steel, rubber, crude oil, salvaged scrap and ground lenses. Kept for reuse: is that enough, and should several paths lean on the scrap? To revisit when a smaller questline needs the merchant.

[^vision]: The vision: "Stages" and "Known pillars".
[^factories]: Factories: "Getting schematics" and "Schematics" under the current implementation.
[^techniques]: Processing techniques: the 44 entries (bullets with a *Chain:* line), read by `v2/check2.js` from the concept itself.
[^contracts]: Contracts: "What the mods support" and "Limits that shape the design".
[^choices]: Exclusive choices: "The three stage stores", "Asking the question (Easy NPC)" and the mechanics table.
[^gating]: Progression gating: option 3 and its recommendation.
[^easynpc]: Easy NPC Core: dialog buttons, conditions and default presets.
[^compat]: EasyNPC x FTB Quests Compat: "What it adds".
[^agricraft]: AgriCraft ReReloaded: block conditions under the soil, soils as blocks, fertilizers a deployer can apply, and the fertilizer-locked crop.
[^coe]: Create Ore Excavation: veins by biome; drilling and extracting take a fluid drained each cycle.
[^checks]: Hook checks, section 2: a functional heat source is tested on the block directly under the basin whenever that block isn't air. Gas layers are blocks with no collision (the gas startup script).
