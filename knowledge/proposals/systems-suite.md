---
type: Proposal
title: The systems suite: enchanting, metal qualia, repair and lining, alchemy, the Carpenter, equipment building
description: The author's request of 2026-11-30 merged from two independent research proposals (Gemini Neon XHigh, Claude Fable 5.2). Vanilla enchanting goes; a tool gets one function for its kind under a vow the game watches. Metal carries a few qualities the way cloth does. Equipment is an assembly whose parts wear and are mended separately, with the Tailor's cloth as lining. Alchemy, a new Carpenter profession and in-world equipment building are held to the textile design's density. Where the two agree, where they differ, what was checked in the jars, and the recommended picks. Phase 2, a run from each model on data-driven libraries and functionality systems only, recommended one content-free engine jar with a Minecraft-free core, no patches into Create, and a first slice of two to three weeks with textiles as its client, with a nine-step build sequence. The author's calls since (2026-11-30): the geis-style enchanting is not the direction (skill in tool use comes first: five abilities for scale mining, ore veins mined whole through a graded minigame), and the shape is one mod per system with a shared library mod, not one engine. Nothing is built.
tags: [enchanting, metals, repair, textiles, alchemy, carpenter, equipment, professions, java, library]
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-14T09:30:22Z }
mods: { create: "6.0.10", kubejs: "2101.7.2-build.381", bettercombat: "2.4.0+1.21.1", dynamictrees: "1.7.2" }
sources:
  - id: gemini
    resource: ../../reference/research/2026-11-30-systems-suite-gemini.md
    title: Systems suite proposal, Gemini Neon XHigh (2026-11-30), the unedited reply
  - id: fable
    resource: ../../reference/research/2026-11-30-systems-suite-fable.md
    title: Systems suite proposal, Claude Fable 5.2 at max (2026-11-30), with its list of jar checks
  - id: gemini2
    resource: ../../reference/research/2026-11-30-data-driven-mods-gemini.md
    title: Data-driven mods, libraries and functionality systems, Gemini Neon XHigh, phase 2 (2026-11-30)
  - id: fable2
    resource: ../../reference/research/2026-11-30-data-driven-mods-fable.md
    title: Data-driven mods, libraries and functionality systems, Claude Fable 5.2 at max, phase 2 (2026-11-30)
---

# The systems suite

Two researchers wrote separate proposals from one brief and did not see each other's work.[^gemini][^fable] This page merges them: what both reached on their own, where they part, what the installed jars say, and a recommended pick for each system. It is a menu for the author to cut from. Both research notes stay as written; read them for the full designs, sources in literature and worked examples.

# The author's request (2026-11-30)

1. **Enchanting:** remove standard enchanting; different tools have different functions; systems from literature that games haven't used; nothing that is number-go-up or an elemental effect. A custom mod is likely.
2. **Metals:** variability in the style of textiles. Purity and infusion are the author's examples; what other qualities?
3. **Repair, degradation and lining:** anvil repair is too shallow; fabric quality should have a tangible function; armour has lining and padding; marry the two systems; repair should be more than a button.
4. **The baseline:** the textile design's complexity is the baseline for every branch of processing, alchemy above all.
5. **A Carpenter profession** is added.
6. **Equipment building** should feel as novel as early Tinkers' Construct did, without mirroring it.
7. **The pack's own mods:** a data-driven library, and mods that give unique experiences across combat, automation, exploration and the rest.

Two calls made the same day:

- The vision's "custom Java mods only as a last resort" is relaxed for these systems (the author: "we will likely be making a custom mod").
- **Phase 2** (the author, after reading the first results): the researchers were meant for point 7; the design of points 1 to 6 the author keeps for the main session. A second run from each model explores only custom data-driven mods, libraries and functionality systems, not content. See "Phase 2" below.

# The author's response on enchanting (2026-11-30)

After reading the merged proposals: "the enchanting systems are not what I'm hunting for." The geis designs below answer what an enchantment *is*; the author's problem sits one step earlier. Tool use in the game has almost no skill expression, so there is nothing for an enchantment to bolster. The author wants first a way of using tools that a player can get better at, such that player A, who is better at one thing, picks an enchantment that bolsters that style, and player B picks another. That is the seed an enchanting system should grow from. The enchanting rows on this page stay as research, not as the direction; the skill question is open and is the main session's to work on with the author.

## The author's direction for mining (2026-11-30)

Two kinds of mining, with different skills.

**Scale mining** (bulk stone and earth). The author's five candidate abilities, as the kind of thing an enchantment would be:

- **Momentum:** mining speed builds while the mining button is held; releasing it ends the effect.
- **Surge:** a temporary burst of mining speed when activated.
- **Astral mining:** on activation the tool leaves the hand, floats and mines an area by itself, the drops coming to the player as it works; only one at a time.
- **Sequenced mining:** a combo. On activation a random block is highlighted; breaking it continues the combo and designates a new block beside the mined area; following the sequence gradually widens the area of effect.
- **Tempo striking:** an instant break, but only on the rhythm. The block looked at gets an overlay that fades in from transparent to opaque blue, then turns gold during the window.

**Ore veins** are not breakable by normal means. A vein needs the appropriate tool (the tier of pickaxe or other tool), and mining it is a minigame that takes the whole vein at once when completed. How well the player does sets a quality on what the vein yields. Which minigames, and how prospecting leads into them, is open; a first menu of ideas was given to the author the same day.

## The author's call on the shape of the mods (2026-11-30)

**Not one engine mod.** The pack is layering discrete features, so each system is its own mod, with cross-compatibility built in. Engine-level functionality that several of them share can be a library mod; the features themselves are not part of it. This replaces the "one engine jar with toggled modules" that both phase 2 notes recommend below, and it sets aside their rule that no feature lives in Java. What it leaves open: which mechanisms count as shared (the working test: two or more feature mods need it), whether a feature mod carries its own items and blocks or takes them from pack data, and how the mods integrate (through the library's shared vocabulary, or pair by pair).

## The author's present direction: mechanism mods, professions as data (2026-11-30, later the same day)

After reading [the part-by-part page](/proposals/systems-suite-components.md), the author set the direction the pack now follows. It replaces that page's seven feature mods named after crafts.

- **Qualia** is the qualities mod. The name keeps it apart from "quality", which is itself one quale.
- **Abilities** (the author wants a better name): defined actions can trigger an ability, which affects the world in a defined way. This mod holds all the world-affecting code, the visuals, and what is needed for those to work with other mods and be scripted by the pack.
- **A machine mod of the pack's own** is expected: the pack needs multiparts, hitbox interactions and many systems that feed each other, and the author doubts the present machinery mod can carry them. (The author wrote "MMR"; the pack moved from Modular Machinery Reborn to Multiblocked2 in [decision 0013](/decisions/0013-factories-use-mbd2.md), so the question falls on Multiblocked2.) Asked as a question; not yet decided.
- **A minigame** is a series of tactile actions taken in the world to obtain a resource, and it can link to Qualia in both directions.
- **Every profession is its own datapack or KubeJS script**, which uses "these 4 mods" to build its chains and effects. There are no Java mods named after professions.
- **Each mod must interface effectively with the mods already in the pack.**
- **The gas system migrates to its own mod**, to get past KubeJS's limits and link it properly to the other systems. This reopens the gas mod parked on 2026-11-27 ([Gas logging and a gas mod](/proposals/gas-mod.md)).

**Settled the same day** (the author's answers to the three questions this call left open):

- **Machines:** "our own mod for interactive and world-process blocks, with Multiblocked2 kept for big factory frames." [Decision 0013](/decisions/0013-factories-use-mbd2.md) stands, narrowed to the big frames.
- **Equipment** (assembly, wear and repair) is its own mod.
- **Compatibility is one mod per outside mod:** one for everything that needs to talk to Dynamic Trees, one for AgriCraft, and so on. AgriCraft's is a maybe: the pack may rebuild crop and tree cultivation and breeding from the ground up to suit the Cultivator.
- **A library mod** holds the engine-level shared conditions that need a mod to be reached effectively.
- **Minigames is its own mod.** Abilities are specific to a tool, a piece of equipment or a player. Minigames are world-affecting sequences: setting wedges along a slab, hitting flaw points, prying. Some need tangible items placed into or on blocks; some need a HUD or GUI element.

**Machines and Minigames stay two mods, by three rules** (the author's call, 2026-11-30, on the main session's proposal). The test between them: does it still matter after the player walks away? A machine persists, runs unattended and can be automated; the other is a session a player's hands drive, scored once, on anything.

1. A session targets anything, a machine included, and never requires its target to be one.
2. Ownership follows lifetime: a prop that exists only during a session belongs to that mod; a part that persists and affects processing belongs to Machines.
3. The piece both need, an item shown in or on a block with its own clickable area, lives in the library, so neither mod depends on the other.

The author does not want these called "minigames"; a term and names for the mods are being chosen.

**Names chosen so far** (the author, 2026-11-30): **Heddle** for the library, **Knack** for Abilities, **Effluvia** for the gas mod and **Stint** for the mod of player-driven sequences (one such sequence is "a stint"), **Hand and Hearth** for the machine mod and **Haft and Helm** for the equipment mod, beside **Qualia**. That names all seven. **Mod IDs are fixed** (the author, 2026-11-30): `heddle`, `qualia`, `knack`, `handandhearth`, `stint`, `haftandhelm`, `effluvia`. The whole plan as it now stands is gathered in [the gameplan](/proposals/systems-suite-gameplan.md), sent on the author's instruction to a Gemini Neon XHigh and a Claude Fable 5.2 analyst before implementation. "Labours" was dropped for the sequences mod: a CurseForge mod, Manual Labour, covers hand-worked stations under nearly the same word. Each was checked against Modrinth by exact project address and title search, and against CurseForge by web search only, since CurseForge's own pages refused the lookup (403); no exact match was found for the three chosen.

So the suite is: a library, Qualia, Abilities (to be renamed), Machines, Minigames, Equipment and Gas, with a compatibility mod per outside mod, Multiblocked2 for big factory frames, and a datapack or KubeJS script per profession. The part-by-part page maps its parts onto this structure in "The settled structure".

## The author's later calls on Qualia, stints, knacks and the bar (2026-11-30)

Made after the two review rounds and recorded in full, with the author's words, in [the gameplan](/proposals/systems-suite-gameplan.md): one is a **quale**, several are **qualia**, each with its own shape; no concern for stacking; no hidden quale; no generated recipe variants; fluids and gases carry qualia; stint steps are required or optional and apply to any kind of target; how a knack is applied is the pack maker's choice; the mods are built to a bar fit for publishing. Where the research below says "a quality", three levels, or variants, the gameplan is the current word.

# What both proposals reached independently

Agreement between two models that did not see each other is the strongest signal on this page.

- **Enchanting is a promise.** Both replace enchanting with a named tool that holds one function for its kind of tool, bound under a prohibition the game watches (the Irish geis). Breaking it costs the function until a short, specific atonement, never experience points. Both bind it in the world (a threshold hour, a witness, a woven band from the Tailor), not in a screen of slots.
- **Vanilla enchanting goes whole:** the table, books in loot, anvil combining, enchanted trades and mob gear. Mending and Unbreaking go with it. Mending Rework, Mending + Infinity, Enchantment Descriptions, EMI Enchanting and Easy Anvils lose their purpose. Modest Magic keeps its altar and loses its enchanting recipes.
- **Two qualities on anything that stacks, the rest on parts.** Both cap stackable metal and wood at two axes of three values and put every further property on unstackable forged parts and finished gear.
- **Equipment is an assembly.** Working metal, a wooden haft or a cloth lining, and a binding, each wearing on its own, each mended by its own craft. An item never deletes itself at zero: it comes apart or stops working. Repairs can leave visible marks (a gold-filled crack) that add to the item.
- **Lining is the Tailor's function in armour.** The fibre decides what the lining does (wool for blunt force, sea silk never soaks, moon silk carries magic), and its quality decides how much punishment it takes before the metal suffers.
- **The Carpenter is a tenth profession, split from the Cultivator at the fall of the tree.** The Cultivator keeps living trees, the Carpenter everything felled, and charcoal moves to the Carpenter, so the coal-less overworld makes the Metallurgist depend on it from the first furnace. Its signature is reading Dynamic Trees' real branch shapes: a straight trunk, a crook, a fork, a burl are different timbers. Seasoning is a layered stack on the textile principle; steam from the gas engine bends wood; casks and vats are the other crafts' vessels.
- **Alchemy runs through the four colours** of the Great Work (black, white, yellow, red) in a vessel the player watches, with layered salt pans harvested by a tool, vapours led through the gas engine, and failure that fouls or bursts. Its products are mostly reagents the other crafts need: quench media, mordants, inks, fluxes, glues.
- **Tools are made in the world, and shape decides function.** No part builder, pattern table or stat matrix. A forged head goes on a haft at a station, and the haft's shape decides what the tool is (the same head on a short, long or curved haft is three tools). Art is a small set of greyscale layers tinted from the data.
- **One content-free library**, with textiles as its first client, Faetouched Fixes kept separate, and the gas engine left in KubeJS.
- **Also in both:** a fae calendar that gives bonuses and never blocks ordinary work, a home that matters (comfort, hospitality), trade that asks for quality and not only volume, and a rule that decorative blocks and crude tools never need any of this.

# Where they differ, and the recommended pick

| Question | Gemini | Fable | Recommended |
|---|---|---|---|
| What a tool can be taught | A charter chosen from data for its tool class, at a lectern on a real threshold, with a ribbon, an ink and a witness token | What the tool has **earned**: deeds (use, making, mending) give epithets, and a boon needs an epithet. A cord, a witness, dawn or dusk | Fable's deeds as the gate: it is the only version where two players' axes differ because the players differ. Take Gemini's alchemical ink into the rite, and its found writs as what replaces enchanted books in loot |
| A broken promise | The function falls silent until atoned | The boon **turns** (the knocking pick knocks toward nothing), a cold-iron nail silences it, kin made from the same lot share the turn | The author's taste (question 1 below). Recommended: turns, with a strain warning first |
| Stackable metal axes | Purity and temper | Purity and origin; temper only on parts, read from the oxide colour | Fable's: temper belongs to a finished part and is seen, not listed. Fallback if stacks fragment: origin leaves stock |
| Part-only metal axes | Grain, quench medium, origin | Temper, work (cast, wrought, folded), one infusion | Fable's five, each with an act, an instrument and a behaviour, plus the rule that mixing collapses to the lowest |
| A spatial problem for metal | Quench timing, annealing under a gas blanket | The **iron shadow**: cold iron stills fae processes nearby, so a factory has a hard side and a soft side | Both; the iron shadow is the stronger idea and costs one condition |
| How wear shows | Three channels, four generic states, a strip showing the worst | Named states per part with symptoms (a loose head rattles, then flies off), no bar; regrinding uses up metal | Fable's symptoms, starting with edge and haft only. Wetness and rust (both have it) come later |
| The gentle path | Field care with a rag and whetstone | The same, plus a brownie that mends one small fault a night for cream | Both |
| What a tool is, in the registry | 12 to 15 registered items, one per geometry, **because Better Combat picks movesets by item ID** | One grammar of six forms on six hafts, about nine items by verb, movesets from a per-stack component | Fable's, pending an in-game test: its jar read contradicts Gemini's premise (see "Checked"). Gemini's list is the fallback |
| Quality through Create | A mixin into Create that propagates item data | Generated strict-match recipe variants, no mixin, one quality-carrying input per Create step, collapsed in EMI | Fable's: checked in the jar, and no patch to maintain. EMI's collapse is unverified |
| Alchemy's data | Purity, stage, volatility; five mechanisms including living cultures and cold enfleurage on lanolin | Three principles: the salt decides which craft's material a virtue lands on, so alchemy moves properties between materials | Fable's model is the better hub and the largest content cost. Start with fixed preparations and the vessel; add recombination later. Keep Gemini's sublimation column and lanolin enfleurage as mechanisms |
| Reading a tree | Jade names the cut on a branch | A timber scribe previews what a cut here would yield; the piece comes out of the felled tree | The scribe. The preview is the checked half; taking a piece out of a falling tree is a spike |
| Build order | Library, metals, Carpenter, equipment and repair, charters, alchemy, experience mods; about 20 weeks by its own sums | Four spikes; library spine with textiles; processes; one metal line; wear on one fixed axe; **stop and play**; Carpenter; grammar; lining; names; alchemy on a second lane; 30 to 40 weeks, with a 12 to 16 week floor | Fable's shape (spikes first, play stops as steps, a thin naming slice pulled forward). See "Recommended build sequence" |

# Checked in the installed jars

Fable's second run read these on 2026-11-30; its closing section lists the classes.[^fable] Nothing was run in game.

- **Create 6.0.10** processing recipes take ordinary ingredients and their outputs hold a component patch, and NeoForge's component ingredient can match strictly. So one generated recipe per quality value needs no mixin. Computing an output's data from its inputs is not possible in Create.
- **Better Combat 2.4.0** reads a per-stack preset component before the item's registry name, so a moveset can follow how a tool is assembled.
- **Dynamic Trees 1.7.2** returns, for a felled tree, each branch's position, radius and connections, the trunk height and the wood volume. It posts no felling event. Each branch block answers its own radius.
- **Durability:** NeoForge only passes a damage call to the item if the stack has durability components. An assembly that shows no bar must still carry a durability it never spends.
- **Per-stack tool rules:** mining speed and "correct tool" are read from the stack's tool component, and tool actions can be answered per stack.
- NeoForge 21.1.265 has the events both designs lean on (anvil update, enchantment level, datapack registries, attachments, block drops), and EMI 1.1.24, Jade 15.10.6 and KubeJS 2101.7.2 have their plugin points.
- The pack has no linden and no rowan; no seasons mod is installed.

# Not checked

- Whether a Create deployer, and the tree-felling path, accept an assembled tool that is not a vanilla tool class.
- Whether a piece can be withheld from a falling Dynamic Tree without breaking its drops, leaves or animation.
- Whether qualities survive every mod that moves or copies stacks (Multiblocked2, storage, logistics), and how many generated variants belts, filters and EMI tolerate (the textile plan's check A2 asks the same).
- Whether EMI can collapse generated variants into one card.
- Every claim that something is new to Minecraft, and every citation of literature and history: neither Fable run used the web, and Gemini's are unverified too.
- Every cost in weeks. Gemini's total is about half of Fable's for a similar scope.

# The pillars

1. **Builder and engineer:** both proposals keep crude tools one click away and decorative blocks free of qualities. The builder gets figure in wood, linings and dyes, a hearth that matters, and the brownie as her whole repair system.
2. **Scale without lag:** qualities reach factories through fillers and parts made of better-worked metal. Wear is routed from events, world processes settle from elapsed time when a chunk loads. All of it is unmeasured.
3. **One backbone:** nothing here adds power or logistics; stations and vessels sit on Create rotation, Multiblocked2 and the gas engine.
4. **A living economy:** quality becomes something a market or a court can ask for.
5. **Discoverable:** both generate EMI pages and Jade lines from the same data files the mechanisms read. That needs a Java plugin.

# Phase 2: the pack's own engine

Both phase 1 documents answered point 7 in one section. The author asked for a run from each model exclusively on data-driven mods, libraries and functionality systems, given the whole conversation. Both are in (2026-11-30): Gemini proposes eleven systems in an engine jar,[^gemini2] Fable fourteen plus an authoring system it calls Scenarios, keeping the working name Warp.[^fable2] Each run could read both phase 1 documents but not the other's phase 2 work.

## What both reached independently

- **One engine jar beside Faetouched Fixes**, built on the same pipeline, with each system a toggled module and every hook into another mod isolated as a bridge that switches itself off at an untested version. **No content in Java, and no Java content jar.** Private, not released.
- **Textiles are the first client**, and the first slice is two to three weeks. Both would pause the KubeJS-only textile plan so it is not written twice.
- **The gas engine stays in KubeJS** and is read as blocks. Wards, Stock Demand and claim raids become clients of the engine, not rewrites.
- **One canonical component for qualities**, written only by the engine, and Create's own filters sorting by it through Create's public attribute registry.
- **World processes are state on the chunk, settled from elapsed time**, never ticking block entities.
- **Conditions explain themselves**: every "not yet" says what it is waiting for, on Jade and in EMI.
- **Place is a system.** Both invented, separately, rooms found by a capped flood fill and quantities spread over space (iron shadow, hearth warmth, loudness, a ward's reach), and both call it the builder's way into the rules.
- **Bindings are wider than tools:** the same runtime carries a geis, a contract with a noble, an oath between players, a machine's warranty and a champion who can be harmed only under conditions.
- **A bounded record of what happened** to a thing, with machines as actors, and **lots** so goods of one batch stay kin and still stack.
- **Seeming and truth per viewer** (glamoured ore, a disguised foe, a counterfeit on a belt), built last and in tiers, with the server always computing on the truth.
- **Something that paces or stages what arrives** (raids, guests, commissions).
- **Tools for an author directing agents:** an offline validator for definition files, tests on the headless server, an export for the visualizer, in-game "why" commands.
- **Composite items are the most expensive system** (four to six weeks, mostly drawing) and nothing else should wait for them.

## Where they differ, and the recommended pick

| Question | Gemini | Fable | Recommended |
|---|---|---|---|
| Quality through Create | A version-pinned patch into Create's recipe result code, so one recipe handles every value and two-input steps work | No patch. Generated variants written ahead of time by the recipe pipeline, a range ingredient, a data-defined fan processing type on Create's public registry, and computed results only on the pack's own machines | Fable's. It counted nine or more Create classes the patch would touch. Measure the recipe count in the first slice; the patch stays a fallback that needs the author's say-so |
| Where character is decided | On Create steps, by patching them | "Create is the transport and the bulk": anything computed happens on the pack's own sites | Fable's; it is what pillar 2 already says |
| Conditions | Its own condition tree | Vanilla predicate files with new types, each declaring an explanation and whether it is static, slow or dynamic | Fable's: they reload, and loot tables and other mods already read them |
| What a process is | A timed state machine on a generic rendered block with machine handoff | Doses accumulated inside windows (too little, right, too much), with a rule per dose for unloaded chunks | Doses. Gemini's point stands that hosts need real shapes, renderers and handoff |
| The market and the calendar | A ledger engine with intake blocks, a Numismatics bridge and season bridges into Dynamic Trees and AgriCraft | Stock Demand stays a script and reads verdicts and the record; a clock is twenty lines inside conditions | Fable's smaller version first |
| What arrives | An encounter director: phases, squad goals, terrain snapshot and restore | A pacing director: tension, a shared budget, cooldowns, a mandatory omen; what an incident does stays a script | Complementary. Pacing first; staging stays in KubeJS as the author called for claim raids |
| Only in Gemini | Probes (instruments that answer in sound, particles and text with accessible parity) | | Later and small: instruments are content on fields and qualities |
| Only in Fable | | Modulators (the author's "add z" principle as checked ladders), verdicts (judgement with reasons in words), scenarios (one file is a headless test, a Ponder scene and an EMI card), deferred qualities (unknown until assayed), a variant budget enforced by the validator | Adopt all five |
| Shape of the code | Modules in one jar | A Minecraft-free core holding every rule, and a thin mod binding it to the game | Fable's split: an agent, a unit test and the visualizer can then run the rules without the game |

## What phase 2 corrected in phase 1

- **Definitions in a datapack registry do not reload.** Both phase 1 libraries put quality definitions there, and one promised `/reload` rebalancing. Fable read the reload path: only loot data types reload. Definitions belong in reload-listener files or NeoForge data maps.
- **Create has public registries neither phase 1 document used:** filter attribute types, fan processing types (handed the real input stack, returning computed outputs) and display sources.
- **A component type per data-defined quality is impossible:** types are registered in code before data loads. One generic component is the only data-driven form.

## Checked and not checked

Both notes list what was read in the installed jars; Fable's closing table names each class. The claims the first slice stands on and nobody has tested: whether the one component stays identical through every mod that moves stacks; chunk attachments under C2ME; whether EMI can collapse generated variants; whether a gas cloud can be a fan catalyst; Multiblocked2's recipe events in game. No web research was done in any of the four runs.

# Recommended build sequence

The main session's synthesis of all four notes. Weeks are judgements, not measurements. Nothing here is approved. **Written before the author's calls of 2026-11-30** (above): it assumes one engine jar and the geis-style enchanting, so its steps 1 and 4 need redrawing for a library with separate feature mods and for mining abilities and vein minigames.

| Step | Build | Options considered | Why this one |
|---|---|---|---|
| 0 | **Decisions and two checks, no Java:** the author's answers to the blocking questions below; the recipe pipeline's in-game round trip; merge the ward branch (B-064) | Start coding at once | Carry and the first slice lean on the pipeline, and several answers change the data model |
| 1 | **The spine** (2 to 3 weeks): the core and mod skeleton, the quality component with Create's filter attribute, conditions with reasons, one latent field, sites and exposures, Jade and one EMI card, the scenario runner and the validator. First client: the textile plan's water retting | (a) Build textiles in KubeJS now as planned. (b) Gemini's slice, with the Create patch. (c) Fable's slice, no patch | (c). It ends in six yes-or-no questions in game, and (a) would be written twice |
| 2 | **Carry, then the textile chain** (3 to 4 weeks): generated variants through the recipe pipeline, the range ingredient, the fan type, the EMI collapse; then textiles' first stages as real content. **Play stop** | Patch Create; or keep qualities off Create entirely | Generated variants need no patch and were read in the jar; the stop measures recipe count and stack fragmentation, the two things that could force the other options |
| 3 | **One metal line and modulators** (3 to 4 weeks): bog iron from bloom to part with two qualities on stock, and one ladder on one Multiblocked2 machine. **Play stop: is a ladder better than a script?** | All metals at once; modulators later | One line proves the model; the ladder is the author's own principle and the cheapest test of whether the engine pays |
| 4 | **The small heirloom loop** (5 to 6 weeks): the record of happenings and bindings, then one fixed axe with edge and haft states, a whetstone, a re-haft, deeds counted silently, one witness, two geasa, three boons. Vanilla enchanting and the anvil screen go here. **Play stop, a week or two** | (a) Fable phase 2's order: composites late, so repair and enchanting arrive near the end. (b) Gemini's: the full equipment system before any enchanting. (c) A thin loop on one fixed tool first | (c), from Fable's phase 1 shortcut. The two biggest unknowns are taste (is upkeep a pleasure or a nag, is a geis a temptation or a nuisance), and this answers both before the most expensive system is built |
| 5 | **Place, and the Carpenter** (6 to 7 weeks): raised fields and rooms (the one vanilla patch), then the timber scribe, wood classes as tags, the seasoning stack, charcoal by class. **An evening's walk with the builder** | Carpenter before fields; forks and burls from the start | A seasoning shed needs "roofed and airy" and metal needs the iron shadow, so place comes first. Bole and crook carry the idea; forks and burls can follow |
| 6 | **Composites, the equipment grammar, lining and the mending bench** (8 to 12 weeks): the drawing proved on cloth first, then twelve grammar rows. **Play stop: discovery or a list with gaps?** Then the rest | Gemini's 12 to 15 registered items; all forty rows at once | The jar read favours per-stack movesets, but a deployer accepting an assembled tool is untested: spike it first, with Gemini's registered items as the fallback |
| 7 | **Naming in full, verdicts, ties** (4 to 6 weeks): the rest of the witnesses, geasa and boons; diagnosis and judgement in words; lots and kin | Verdicts earlier | They are cheap and could move up to step 3 if the market or commissions are wanted sooner |
| lane | **Alchemy** (4 to 6 weeks), any time after step 2, under a second agent: the vessel and its colours, spirits as gases, fixed preparations first | Recombination of the three principles from the start | The grid of effect by host is the content cost; start with the vessel |
| 8 | **What arrives:** the pacing director, then claim raids, guests and commissions as its content; war dispatches when the war stage exists | Building raids first, on their own timers | Timers collide and surprise; one budget and an omen rule cost about a week |
| 9 | **Seemings**, stacks then creatures; veiled blocks only if the rest is in play | Earlier, for the fae theme | The only system every test of which needs the author's eyes, and the riskiest under Sodium and Iris |

Steps 1 to 4 are about fourteen to seventeen weeks and give a playable loop of make, use, wear, mend and name on one tool, with textiles and one metal line under it. The whole list is most of a year. If it must shrink: drop step 9, then recombination in alchemy, then lots at factory scale, then forks and burls, then armour built on garments.

# Questions for the author

The ones both researchers raise, or that block a first step. Fable's twelve and Gemini's seven are in the notes.

1. When a geis breaks, does the function sleep (Gemini) or turn against its owner (Fable)?
2. Can a friend who borrows a named tool break its geis?
3. May a tool shrink for good as it is reground (a sword becoming a long knife with the same name)?
4. Is the Carpenter a tenth profession with its own NPC, and does it take charcoal? Both say yes.
5. Is cold iron the dead metal that cannot be named and stills fae work near it?
6. Do Fortune and Looting go with nothing in their place? Fable says yes; Gemini does not address it.
7. May machines use assembled tools? Fable: unnamed ones yes, named ones never.
8. May the calendar ever block anything? Both: never ordinary work; Fable allows it for rites.
9. Does a decorated home give real benefits (drying gear, a buff, commissions from guests who judge the hall)?
10. Where does plain renaming go once the anvil's screen is closed?

From phase 2, the ones that block step 1:

11. Do textiles pause for two to three weeks to become the engine's first client? Both recommend yes.
12. May the engine patch Create so its machines compute quality (Gemini), or never (Fable)?
13. Does "Java only as a last resort" become: relaxed for mechanisms, absolute for content (no pack material ever named in Java)?
14. Do slow processes go on while nobody is near? Fable: yes for time, sky and land; no for anything driven by a machine, a fan or a gas.
15. How many distinct stacks may one item have (the variant budget)? Fable suggests 12 for stock on belts.
16. Is the recipe pipeline adopted (its option A), after its in-game round trip?
17. Is one patch into vanilla acceptable, for noticing block changes, under the rules of a fix?
18. May the world surprise the player at all, given an omen first and nothing ever aimed at unclaimed land?
19. Which settled process is the first client? Fable suggests water retting.
20. The engine's name: Warp is only a working name.

# Open questions

- **Weapons that are not staves will deal typed damage and trigger effects (the author's note, 2026-12-14, with his enemy system for Cantrip):** "when we design the smithing/enchanting/engraving systems, non-staves will be able to deal typed damage and trigger effects as well. Make note of that." So smithing, enchanting and engraving are to be designed against [Cantrip's](/apis/suite-cantrip.md) elements, resistances, break meter and effect triggers, and Cantrip's path for a weapon's hit (B-188) is built for any element, not for Physical alone. Nothing is designed yet.
- The four in-game spikes Fable lists before anything is built: quality through Create at volume; a piece out of a falling tree; an assembled axe in a deployer; what else notices hidden durability.
- How this meets the existing designs: the 44 [processing techniques](/systems/processing-techniques.md), the [palette](/systems/profession-palette.md) and [Profession principles](/systems/profession-principles.md) were written for nine professions, and [Textiles](/proposals/textiles.md)' plan assumes KubeJS only. The frame is the author's present direction (2026-11-30): every profession becomes its own datapack or KubeJS script on the mechanism mods; how each of these designs maps onto them is still open.
- Removing or disabling mods (Mending Rework, Mending + Infinity, Enchantment Descriptions, EMI Enchanting, Easy Anvils) needs the author's go-ahead; nothing is changed.
- Whether a Gemini critic run should review the final merged proposal before the author's verdict ([0015](/archive/decisions/0015-creative-work-on-gemini.md)); not done yet.

[^gemini]: The Gemini note: eleven sections under "Work", its choices under "Direction", its problems under "Summary".
[^fable]: The Fable note: sections 1 to 11, then "Problems hit and claims not checked", whose first table lists every class read.
[^gemini2]: Gemini's phase 2 note: thesis, critique of both phase 1 library sections, eleven systems, architecture, authoring tools, ranking, what not to build, six questions.
[^fable2]: Fable's phase 2 note: the same eight parts with fourteen systems, then "Problems hit and claims not checked" with the classes read and seventeen unchecked claims in order of harm.
