---
type: Proposal
title: The systems suite, part by part: library or separate mod
description: Every feature proposed for the systems suite broken into its implementation parts, with each contested part argued for the shared library and for a feature mod. Rewritten on 2026-11-30 around Gemini Neon XHigh's critique, at the author's instruction. Four homes (library, feature mods, pack data, build-time tools) and eight jars, one library with version-gated compatibility packages and seven feature mods (abilities, mining with veins, textiles, metals, carpentry, alchemy, equipment), in a suite folder beside the fixes mod. Mods talk through three tiers (shared values, data rules keyed by those values, a few narrow Java interfaces). A throwaway spike comes before any build. Ten decisions for the author. Nothing is built or decided.
tags: [java, library, architecture, mining, enchanting, metals, textiles, carpenter, alchemy, equipment, repair]
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-01T00:46:46Z }
mods: { create: "6.0.10", kubejs: "2101.7.2-build.381", createoreexcavation: "1.6.8", dynamictrees: "1.7.2", bettercombat: "2.4.0+1.21.1", easyanvils: "21.1.0" }
sources:
  - id: suite
    resource: /proposals/systems-suite.md
    title: The systems suite (the merged proposal and the author's calls of 2026-11-30)
  - id: critique
    resource: ../../reference/research/2026-11-30-components-critique-gemini.md
    title: Gemini Neon XHigh's critique of this page's first version (2026-11-30), the unedited reply
  - id: fable2
    resource: ../../reference/research/2026-11-30-data-driven-mods-fable.md
    title: Data-driven mods, libraries and functionality systems, Claude Fable 5.2, phase 2 (its closing tables list the classes read)
  - id: gemini2
    resource: ../../reference/research/2026-11-30-data-driven-mods-gemini.md
    title: Data-driven mods, libraries and functionality systems, Gemini Neon XHigh, phase 2
  - id: fable1
    resource: ../../reference/research/2026-11-30-systems-suite-fable.md
    title: Systems suite proposal, Claude Fable 5.2, phase 1 (its closing table lists the classes read)
  - id: plan
    resource: ../../prototypes/textiles/plan.md
    title: Textiles, the KubeJS-only implementation plan (2026-11-29), with its feasibility codes
  - id: neoforge
    resource: ../../../../libraries/net/neoforged/neoforge/21.1.265/neoforge-21.1.265-universal.jar
    title: NeoForge 21.1.265 universal jar, file list (event classes named in this page)
  - id: create
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Create 6.0.10 (BlockBreakingKineticBlockEntity.canBreak; no EmiPlugin, CreateJEI present; FanProcessingTypeRegistry)
  - id: kubejs
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS 2101.7.2 (BlockModificationKubeEvent$BlockModifications.setDestroySpeed; KubeJSPlugin.registerBuilderTypes)
  - id: easyanvils
    resource: ../../minecraft/mods/EasyAnvils-v21.1.0-1.21.1-NeoForge.jar
    title: Easy Anvils 21.1.0 (ModAnvilMenu; no AnvilUpdateEvent)
  - id: metals
    resource: ../../minecraft/kubejs/startup_scripts/faetouched_metals.js
    title: The pack's ore blocks as KubeJS blocks (hardness 3 and 4.5)
  - id: coe
    resource: /mods/createoreexcavation.md
    title: Create Ore Excavation (hidden infinite veins mined by drilling machines)
---

# The systems suite, part by part

The author's call (2026-11-30): each system is its own mod, with cross-compatibility built in; engine-level functionality they share can be a library mod, but not the features.[^suite] This page takes every proposed feature apart into the pieces someone would write and says where each piece lives. Where the placement is a real contest, both sides are argued.

**Superseded in its list of mods (the author, 2026-11-30, after reading this page).** The author settled a different structure: mechanism mods, with every profession a datapack or KubeJS script on top of them, not seven feature mods named after crafts. "The settled structure" below is current and maps every part of this page onto it. Everything after that section is the earlier analysis: its part-level detail, the three tiers of integration, the block-action guard, the spike and the checked facts still hold; its jars table, its textiles, metals, carpentry and alchemy mods, its "compatibility packages", and its decisions 2, 6 and 10 do not.

# The settled structure (2026-11-30)

The author's calls, in [The systems suite](/proposals/systems-suite.md), "The author's present direction".

| Mod | What it holds | Depends on |
|---|---|---|
| **Library** | Engine-level things several mods must reach: the condition registry, its simple types and the unknown-type rule; rooms and fields; definition sync and save evolution; debug and test commands; the block-action guard | NeoForge |
| **Qualia** | Qualities on stacks (and fluids, pending the spike): the component, definitions, the variant budget, tooltips, values unknown until assayed; carry arithmetic and the range ingredient | Library |
| **Abilities** (to be renamed) | What a tool, a piece of equipment or a player can do: ability data, input and hold state, running state, how an ability is acquired, and **all world-affecting effect code with its visuals**, scriptable by the pack | Library |
| **Machines** | Interactive and world-process blocks: process state settled from elapsed time, doses and windows; blocks with several parts and a hitbox per part; parts placed in the world; data-declared block types | Library, Qualia |
| **Minigames** | World-affecting sequences that yield a resource: sessions, steps, scoring, what a quit costs, locks, the harvest; links to Qualia both ways (a value sets the difficulty; the score sets a value) | Library, Qualia |
| **Equipment** | Assembly, per-stack tool behaviour, the composite drawing, wear, the mending bench, the rule vocabulary for linings and joints | Library, Qualia |
| **Gas** | The gas engine moved out of KubeJS: definitions as data, the "gas in a cell" condition registered into the library, an interface for anything that emits or reads gas | Library |
| **A compatibility mod per outside mod** | Everything that must talk to that mod. Named so far: Dynamic Trees; AgriCraft (maybe) | The outside mod, and whichever suite mods it serves |
| **Multiblocked2** (not ours) | Big factory frames only, as pack data | |
| **Each profession** | A datapack or KubeJS script: its qualities, processes, machines, minigames, abilities and recipes, declared on the mods above | |

## Where this page's parts go

| Part, as analysed below | Now in |
|---|---|
| Qualities, carry arithmetic, the range ingredient, deferred values | **Qualia** |
| Generated recipe variants; the validator; headless test rigs | Build-time tools, unchanged |
| Conditions, spatial, sync, saves, debug | **Library** |
| Process state, doses, the unloaded rule | **Machines** |
| Host blocks (layered stacks, frames with visible contents, vessels), which this page gave to craft mods | **Machines**, as generic block types a profession declares in data. This is the largest new piece of work: with no textiles mod, a frame with sixteen visible worms has to be expressible as data |
| Ability data, input, state, acquisition | **Abilities** |
| The five mining behaviours | **Abilities** holds the effect code (a break-speed multiplier, an area break, an instant break inside a window, a designated-next-block sequence, a detached tool that works alone); the Prospector's data declares Momentum, Surge and the rest from them |
| Veins, sessions, minigames, scoring, the harvest | **Minigames**, generalised: a "resource node" is any block or group of blocks a profession's data names, not only ore |
| Hot workpieces, stations, instruments (metals); vessels, stills, pans (alchemy); the scribe, seasoning, charcoal (carpentry); layer blocks, vats, cloth (textiles) | Profession data on **Machines**, **Qualia** and **Minigames**. Anything those cannot express is a gap in a mechanism mod, to be closed there, never a new craft mod |
| Assembly, wear, repair, lining | **Equipment** |
| Compatibility packages inside the library; Dynamic Trees inside carpentry; Better Combat inside equipment | **One compatibility mod per outside mod.** The dependency points the right way: the compatibility mod depends on the outside mod and on the suite mods it serves, and nothing depends on it |
| The gas engine staying in KubeJS, read through a tag | **Gas**, its own mod |

## What the settled structure changes in the analysis

- **Overlays and action capture now have two users** (Abilities and Minigames both draw on block faces and both read where and when a player struck), so by this page's own second-user test they move to the **Library**.
- **The guard matters more.** Abilities break blocks on a player's behalf and Minigames own blocks that must not be broken; they meet only through the library's block-action guard.
- **Compatibility as separate mods** reverses this page's "compatibility packages", which followed Gemini's critique. Gemini's objection was to feature mods depending on a bridge; a compatibility mod that depends on both sides and is depended on by nobody does not have that fault. Its cost is the count of jars: seven suite mods plus one per outside mod.
- **Equipment and Abilities meet on the same stacks.** Abilities must not depend on Equipment or the reverse; an assembled tool carries its abilities as data either mod can read.

## Open after the author's answers

- **Items placed into or on blocks** (a wedge set in a slab) are needed by Minigames and are what Machines is for. Which owns them, and whether they are parts of a block, or small entities sitting on any block, is undecided.
- **Whether the rule "one compatibility mod per outside mod" covers Create, KubeJS, EMI or JEI, Jade and Better Combat**, as it reads, or only mods like Dynamic Trees. The pack's professions are KubeJS scripts, so the KubeJS one would be required in practice.
- **Cultivation.** If crops, trees and breeding are rebuilt for the Cultivator, that is another mechanism mod, and it decides whether Dynamic Trees and AgriCraft compatibility are needed at all.
- **Where IDs and art live** (decision 2 below) matters more now: professions declare their blocks in data, so the builder-type route, or Machines' own data-declared block types, is the default and needs its spike.
- **A name** for Abilities.

**This is the second version.** The first proposed six homes and fifteen jars. The author had Gemini Neon XHigh attack it; its verdict was to rethink the structure and fix several false claims.[^critique] The author then asked for a rewrite on Gemini's recommendations (2026-11-30). The first version is in git history (`9f65c90`, corrected in `a6dd058`).

How to read the marks: **[checked]** means the main session read a jar or pack file on 2026-11-30; **[critique]** means Gemini's critique read it and the main session did not; **[notes]** means one of the research notes read it;[^fable1][^fable2][^gemini2] **[unverified]** means nobody has. Nothing was run in game.

What the main session read: the NeoForge events for break speed, block clicks, overlays, key mappings and payloads exist;[^neoforge] Create's block-breaking machines refuse hardness -1, Create ships a JEI plugin and no EMI plugin, and its fan type registry orders types by priority;[^create] KubeJS's block modification event sets destroy speed on any block, and its plugin interface has a hook for builder types;[^kubejs] Easy Anvils registers its own anvil menu and never names the anvil update event;[^easyanvils] the pack's ores are KubeJS blocks with hardness 3 and 4.5;[^metals] and neither a claims mod nor a vein-mining mod is in `reference/modlist.csv` under its usual IDs.

# What changed from the first version

| First version | Now | Why |
|---|---|---|
| Six homes: library, feature mod, framework mod, bridge mod, build-time tool, pack data | **Four:** library, feature mods, pack data, build-time tools | The two dropped homes were not real categories (next two rows) |
| Five bridge mods (Create, EMI, Jade, Dynamic Trees, Better Combat) | **Compatibility packages** inside the library, or inside the one feature mod that needs them, each checked against the other mod's version | A bridge jar that feature mods add cards "through" makes every feature mod depend on it. EMI, Jade and KubeJS load a plugin only when present **[critique]**, so a gated package gives the same safety with no extra jar |
| Two framework mods (Abilities, Place) | **Abilities is a feature mod with a public interface; rooms and fields go in the library** | Place had no feature of its own. Abilities is no different in kind from Equipment, which other mods also plug into |
| Latent fields in the library, raised fields elsewhere | **One spatial package:** rooms and both kinds of field together | A field is one thing to everyone who reads it |
| Mining and Veins as two mods | **One mining mod** | Same tools, same clicks, same overlay; every ability must yield to a vein on every hit |
| "Alchemy just writes a quality" | **Three tiers of integration**, including data rules that say what a value does | A stored value does nothing until some mod acts on it |
| Fifteen new jars, built out of `fixes/` | **Eight, in a `suite/` folder beside `fixes/`** | Faetouched Fixes' release stamp is the git tree of `fixes/` **[critique]** |
| No spike | **A throwaway spike first** | Several placements rest on claims nobody has run |
| Qualities on items only | **Fluids are a decision**, with a spike | Dyes, liquors and molten metal are fluids; the first version dropped them |

# Four homes

| Home | What it is | What it never holds |
|---|---|---|
| **Library** (one jar) | Engine-level code that two or more feature mods call, or that they must agree on. No items, no blocks, no player-facing feature | Anything with one user that needs no agreement |
| **Feature mods** (seven jars) | A system a player would name. Each owns its data formats, its blocks' behaviour, and any hook into another mod that only it needs | Another feature mod's internals |
| **Pack data** | Datapack files, KubeJS scripts, Multiblocked2 specs: recipes, tags, worldgen, every number, the gas engine | Behaviour that needs Java |
| **Build-time tools** | Scripts under `tools/` that run before the game: the recipe generator, the validator, headless tests, the suite's build and install | Anything that ships in a jar |

# The bar: modular, tested together

The first version treated "each mod works alone" as a product requirement and built defences around it. For a pack five people play, that buys nothing.[^critique] The bar this version designs to, **pending the author's answer (decision 1)**:

- Every feature mod can be **removed without a crash**: nothing else fails to load, and data that names its conditions or values degrades with one log line.
- The suite is **tested with everything installed**, as the pack runs it.
- No mod is designed to give a complete game by itself.

# The tests

Applied to every part, and this time applied the same way to all of them:

1. **Agreement.** Must two mods agree on a format or the game misbehaves? Then it is shared, whatever the count of users. (Only the library may write the quality component, so anything that writes it lives there.)
2. **Second user.** Without an agreement need, code enters the library only when a second feature mod calls it. Until then it lives in the first mod, written in a package that names nothing of that mod, so it can move.
3. **Direction.** A dependency must never point from one feature mod to another's internals. Feature mods depend on the library, on each other's **data vocabularies**, or on a narrow interface the library holds.
4. **Fragility.** A hook into another mod's internals goes in a compatibility package that checks that mod's version and switches itself off with one log line on a mismatch, as Faetouched Fixes does.
5. **Ownership.** Who registers a block or item is decided once for the whole suite (see "Where content lives").

# How the mods talk to each other

The author asked for cross-compatibility built in. Seven feature mods pair twenty-one ways; this is how most pairs cost nothing.[^critique]

| Tier | What it is | Example | Lives in |
|---|---|---|---|
| **1. Shared values** | Qualities on stacks, conditions, fields, process state. One mod writes, any mod reads | Metals writes purity; equipment reads it | Library |
| **2. Data rules** | Each feature mod reads rules, keyed by shared values, that say what a value *does* in its domain. Another mod, or the pack, ships the rule as data | Alchemy ships "cloth carrying the rot-proof soak does not rot in a lining": a JSON rule in equipment's wear vocabulary. Alchemy has no code against equipment, and equipment does not know alchemy exists | Each feature mod defines its vocabulary |
| **3. Narrow interfaces** | A few Java interfaces, only where code must run | An ability handler (mining registers five into abilities); a block-action guard (below) | Abilities owns its own; the library holds any that two mods implement |

**The block-action guard.** One library interface asked before any code breaks a block on a player's behalf: "may this action break this block?" The mining mod's veins answer no; wards answer no for protected ground; equipment may answer for tool tier. Every ability that breaks blocks calls it, so no ability needs to know veins or wards exist.

# The jars

| Jar | Depends on | Holds | Built when |
|---|---|---|---|
| **Library** | NeoForge; optionally Create, KubeJS, EMI or JEI, Jade | Qualities, carry, conditions, processes, spatial, sync and debug, compatibility packages | First, in slices as features need them |
| **Abilities** | Library | The enchanting replacement: ability data on tools, input, state, acquisition | With mining |
| **Mining** | Library, Abilities | The five scale-mining abilities; veins, minigames, prospecting | With abilities |
| **Textiles** | Library | Layer blocks, vats, frames, cloth blocks | When textiles is scheduled |
| **Metals** | Library | Stations, hot workpieces, instruments | After a first quality chain exists |
| **Carpentry** | Library; optionally Dynamic Trees | Tree reading, the scribe, seasoning, charcoal | After processes and spatial |
| **Alchemy** | Library | Vessels, stills, pans, preparations | After processes; can run beside others |
| **Equipment** | Library; optionally Better Combat | Assembly, wear, repair, lining, the composite drawing | Last and longest |

Faetouched Fixes stays as it is, in `fixes/`, under decision 0017.

# The library

## Qualities

| Part | Built as | Unverified |
|---|---|---|
| The component | One data component type holding a small sorted map. Only the library writes it: sorted keys, defaults never stored, one integer width, so equal things stack | Whether it stays identical through belts, vaults, packages, Multiblocked2 buffers, Sophisticated Backpacks, Terrastorage and Supplementaries **[unverified]**: the spike's first question |
| Definitions | Reload-listener data files (ranges, defaults, what blending does, which items may carry each), synced to clients. Not a datapack registry, which does not reload **[notes]** | |
| The variant budget | A check at load, and in the build-time validator, that no item can have more distinct stacks than a ceiling | The ceiling is the author's taste |
| Tooltip lines | One client renderer, with a hook so a feature mod can draw a value its own way | Tooltip Overhaul redraws every tooltip **[critique]**; how custom tooltip parts sit under it |
| Values unknown until assayed | A value rolled the first time a station reads the stack, seeded from what the stack carries | |
| Placed blocks | A block entity's own components where there is one; otherwise a sparse chunk attachment written on placement and read on drops **[notes]** | A piston or contraption moving such a block |

**Contested: values unknown until assayed.** Only mining needs it at first, which by the second-user test keeps it in the mining mod. It is in the library because of the agreement test: it writes the component, and only the library may. The same reasoning does not cover a hot workpiece (metals) or a minigame session (mining), which write nothing shared and stay with their one user.

**Contested: qualities on fluids.** NeoForge's fluid stack holds components the way an item stack does **[notes]**.

| | For | Against |
|---|---|---|
| **Fluids carry qualities** | Dyes, alchemical liquors and molten metal are fluids in this pack; clarity or purity that vanishes whenever something is poured is a hole in every chain | Whether Create's pipes, tanks and basins and Multiblocked2's tanks keep a fluid's components is **[unverified]**; if any drops them, the value is silently lost |
| **Items and vessels only** | Nothing to verify; a bottled or bucketed liquid carries the value | Bulk fluid handling becomes quality-blind, so graded liquids must be distinct fluids (a few real fluids per grade) or travel in vessels |

Placed: **undecided** (decision 4); the spike tests it.

## Carry

How a value gets from a recipe's input to its output. There are five routes, and which are used is the suite's largest open technical choice.

| Route | How | Limits |
|---|---|---|
| **Generated variants** | One authored template becomes one strict-match recipe per value, written ahead of time as datapack files with stable IDs. Create accepts these with no patch **[notes]** | One quality-carrying input per Create step. Water washing needs them too (below). The recipe pipeline that would write them is an unapproved draft that has never run in game and has no recipe kind for components yet **[critique]** |
| **Range ingredient** | A custom ingredient "this item where purity is at least 2" **[notes]**. A step that sets or resets a value needs one recipe | Inputs only |
| **A fan type of the pack's own** | Create's fan processing registry is public: the real input stack in, computed outputs back **[notes]** | Create picks one type per block by priority, and its own splashing type owns water **[critique]**, so this serves a catalyst of the pack's own (a gas cloud, a new block), not washing. It gets no recipe card for free: Create's JEI plugin has four hard-coded fan categories **[critique]** |
| **Computed on the pack's own machines** | Multiblocked2 machines, feature-mod blocks, the crafting grid: code reads the inputs and writes the output | None; this is where two graded inputs meet (alloying, weaving) |
| **A patch into Create** | Mixins on Create's result code, so one recipe handles every value and two-input steps work on Create | Nine or more Create classes **[notes]**, re-checked at every Create update |

**Contested: generated variants or a patch into Create.**

| | Generated variants (no patch) | One gated patch into Create |
|---|---|---|
| Recipes | Values times steps times materials; washing included | One per step |
| Two graded inputs on a Create step | Not possible; such steps move to the pack's own machines | Possible |
| The viewer | Variants must be hidden or grouped. Create has no EMI plugin **[checked]**: its recipes reach EMI through JEI, so hiding them means hiding EMI's wrapped JEI recipes **[unverified]** | One card, decorated |
| Upkeep | The generator and the recipe pipeline's adoption | A patch across nine or more classes of the mod the pack updates most |
| When it fails | Recipe count hurts load time, lookups or Polymorph **[unverified]** | A Create update switches the patch off and every graded Create step stops carrying until it is re-tested |

Placed: **undecided** (decision 3). Gemini asks that the spike measure both. The main session's view: test both, and treat the patch as the fallback, because its cost recurs.

Parts with one home: the carry arithmetic (one function for "what does the output carry", callable from Java, scripts and Multiblocked2 events) and the range ingredient are library, by agreement. The generator is a build-time tool.

## Conditions

| Part | Built as |
|---|---|
| The registry and contract | Condition types on vanilla's predicate format. Each must give a reason in words when it fails, and declare whether it is static (place and time only), slow (readable from saved indexes) or dynamic (needs loaded chunks) **[notes]** |
| Simple types | Clock phase, open sky, biome, height, a neighbouring block by tag |
| Gas in a cell | Reads any block in a tag the pack fills that has a layers property, so the gas engine stays pack script |
| Types owned by a feature | Registered into the library's registry by the mod that owns the state ("an ability is active", "this vein is locked") |
| Unknown types | A condition naming a type from a mod that is not installed is false, with one log line and the reason "needs <mod>". This is what makes removing a mod safe for data |

**Contested: vanilla's predicate format or a format of the suite's own.** Vanilla's reloads with `/reload`, and loot tables and other mods already read it **[notes]**; but vanilla conditions are built for loot contexts and which work with only a position is **[unverified]** one by one. A format of the suite's own explains itself natively and has no such limits; nothing else in the game can read it. Placed: **vanilla's format with the suite's types**, falling back to its own tree only if the position-only limit bites.

## Processes

Retting, seasoning, digestion: things that advance while the player is elsewhere.

| Part | Built as | Unverified |
|---|---|---|
| State store | Per-site state in a chunk attachment; a queue per level of when each site next matters | Attachments under C2ME: it patches chunk serialisation and has no code for attachments **[critique]**. Fallback: per-dimension saved data keyed by chunk. A spike item |
| Settling | From elapsed game time when a chunk loads or a site is looked at; never a ticking block entity **[notes]** | |
| Doses and windows | A process accumulates named doses from conditions and resolves by which windows they fall in (too little, right, too much), so it can fail by excess and gives automation something to hold steady **[notes]** | |
| The unloaded rule | Each dose whose condition is not static declares what happens when the chunk is away: frozen, or continuing at the last seen rate up to a cap | |
| Emitting gas | An event the pack's gas script answers | |

**Contested: host blocks.** The layered stack, the moth frame, the vessel.

| | In the library | In the feature mods |
|---|---|---|
| For | A generic "layers" host and a generic "slots" host cover textiles, carpentry and alchemy; one place gets shapes per layer and drawing right | A registered block belongs to someone. A moth frame is textiles' and nobody else's, and a generic host tends to grow an option per client until it serves none well |
| Against | It is content-shaped code in the library before a second user exists | Three mods each write layer logic |

Placed: **feature mods own their hosts.** A layered-stack base class moves to the library when carpentry needs the same shape logic textiles wrote.

## Spatial: rooms and fields

One package. Everyone who asks "is this roofed", "how much iron is near", "how loud is this hall" reads one thing.

| Part | Built as | Unverified |
|---|---|---|
| Latent fields | A datapack noise sampled through the level's seeded noise state: no storage, exact in unloaded chunks **[notes]** | That a noise no dimension uses is created on request |
| Raised fields | Sources declared per block in a NeoForge data map (reloads); an index per chunk section; a saved summary so unloaded areas can be read **[notes]** | |
| Rooms | A capped flood fill from an anchor through passable cells, cached with its bounding box; a tally of traits from a data map (what a block counts for in a room) **[notes]** | What counts as passable is a long list; it should be a tag |
| Knowing when to drop a cache | **Events first:** block place and break, explosions, and a timed re-check of rooms that are actually being queried. No patch into vanilla | Changes that fire no event (pistons, Create contraptions, mods that set blocks directly). Lithium already patches the same vanilla method a patch would use **[critique]** |

**Contested: where spatial lives.**

| | In the library | A mod of its own |
|---|---|---|
| For | It has no player-facing loop; textiles, carpentry, metals, alchemy, mining and the builder's comfort all read it; a field split across two jars needs two interfaces | It is large, with its own tuning, and if it ever needs a patch into vanilla, a patch in the library touches everything |
| Against | A library with a mixin is a risk to every mod | Every feature's data that says "roofed" breaks when it is absent, or needs a fallback condition |

Placed: **library**, starting with no patch. If events prove too coarse, the patch goes in a gated package that can switch off and fall back to events.

## Sync, saves and debug

The first version had none of this.[^critique]

| Part | Built as |
|---|---|
| Definition sync | One payload that sends every reloadable definition to clients on login and after `/reload`, registered once; feature mods add their own definition kinds to it |
| Saved-data evolution | A value outside a definition's new range is clamped when next written, never silently on read. A renamed quality or part gets an alias table in its definition file. A site whose process definition vanished parks itself and says so on Jade |
| Debug commands | "Why": every condition of the site looked at, with its answer and reason. "Inspect": the exact stored qualities and state of the held stack. "Advance": move one site's clock. Overlays for rooms and fields |
| Headless tests | A test command the headless runner calls: builds a small rig, runs it, writes pass or fail to a file. Pure rules are unit-tested with no game |

Placed: **library** for the payload, the commands and the test command (every mod needs them and they must behave alike); the test rigs themselves are **build-time tools** beside each mod.

## Compatibility packages

Each is a package inside the library that references another mod's classes, loads only when that mod is present at a tested version, and logs one line when it is skipped.

| Package | Does | Note |
|---|---|---|
| **Create** | Registers a filter attribute so Create's filters sort by quality **[notes]**; the pack's own fan types; reading a package's contents | The attribute and fan interfaces sit outside Create's `api` package **[notes]** |
| **KubeJS** | The script binding for qualities, conditions, processes and fields; block and item classes offered to startup scripts (see "Where content lives") | KubeJS finds plugins through a list file **[critique]** |
| **EMI and JEI** | Generic cards for world processes and conditions; hiding or decorating generated variants | Create's recipes arrive through JEI **[checked]**, so this package must deal with EMI's JEI layer |
| **Jade** | "Waiting for": the first unmet reason on any site; stored qualities on placed blocks | |

**Contested: KubeJS inside the library.** It is the most volatile of the four; the first version kept it inside while giving stabler mods their own jars, which was backwards.[^critique] Inside a gated package it is isolated like the others, and the pack is built in KubeJS, so the binding is not optional in practice. Placed: **a gated package in the library.**

A hook that only one feature mod needs lives in that mod: **Dynamic Trees in carpentry, Better Combat in equipment.** Each feature mod also adds its own EMI and Jade entries directly, through those mods' own plugin discovery, with no dependency on the library's packages.

## What stays out of the library

By the second-user test: block overlays (mining is the only user), hot workpieces (metals), minigame sessions (mining), the composite item and armour drawing (equipment), instruments that read a value by sound and spark (metals, then mining). Each is written so it can move.

**Correction to the first version:** it called cloth drawing and equipment drawing one shared utility. They are different pipelines: a placed cloth block is a multipart block model with a tint function, and an assembled tool or worn armour is a custom item model and an armour layer.[^critique] Nothing is shared but the idea.

# The feature mods

## Abilities: what replaces enchanting

The author's direction: abilities that reward a way of using a tool, so different players pick different ones.[^suite] This mod is the runtime and the acquisition loop; other mods supply the abilities.

| Part | Built as | Unverified or open |
|---|---|---|
| What a tool has | A component on the stack listing ability ids and their settings; a read interface for equipment and tooltips | |
| Definitions | Data files: cooldown, duration, cost, parameters, which tool kinds may hold it | |
| Handlers | A Java interface a feature mod implements per ability and registers | |
| Input | Key mappings; an explicit hold-state message from the client, since the server is not told plainly when a mouse button is released and vanilla aborts a break whenever aim drifts off a block **[critique, unverified in vanilla's code]** | |
| Running state | Per player: active ability, charge, combo, cooldowns; synced to that player | |
| The guard | Every handler that breaks blocks asks the library's block-action guard first | |
| Acquisition | **Not designed.** The station, cost and choice by which a tool gets an ability: what "enchanting" becomes as a loop | The author's design |
| Removing vanilla enchanting | Emptying five enchantment tags and a loot modifier as backstop **[notes]**; disabling Easy Anvils, Mending Rework, Mending + Infinity, Enchantment Descriptions and EMI Enchanting; removing Modest Magic's enchanting recipes; a new home for plain renaming | Easy Anvils replaces the anvil's menu with its own **[checked]**, so patches to vanilla's anvil do not reach it. Disabling mods needs the author's go-ahead (decision 5) |

**Contested: the ability runtime in the library, or in a feature mod.**

| | In the library | A feature mod (Abilities) |
|---|---|---|
| For | Mining, and later axe, scythe and weapon abilities from other mods, all plug into it; a mod others depend on behaves like a library | It has keys, a HUD, a station and a place in the player's head. The library is meant to have no player-facing surface |
| Against | Puts input and a HUD in the engine | Other mods depend on a feature mod, so its handler interface must be kept as stable as the library's |

Placed: **feature mod.** The caution stands: its interface is a contract.

## Mining: scale-mining abilities and ore veins

One mod, because the two halves share the tool, the click, the overlay and the player's loop, and an ability must give way the moment its target is a vein.[^critique]

### The five abilities

| Ability | Server | Client | The hard part |
|---|---|---|---|
| **Momentum** | A multiplier on break speed, applied in the break-speed event **[checked: the event exists]**, that rises while the hold-state says "mining" and resets on release | A meter | Vanilla puts a five-tick pause between broken blocks and aborts on aim drift **[critique, unverified]**. The multiplier must survive a grace window of six to eight ticks or it resets between every block. Break speed is computed on both sides, so the value must be synced |
| **Surge** | The same multiplier, flat, for a duration, with a cooldown | A timer | Little |
| **Tempo striking** | On a strike message inside the window, ask the guard, then break the block; refuse strikes faster than the rhythm | The fade from blue to gold on the looked-at block; the window judged locally | Ordinary mining must be suppressed while it is active. Timing is judged on the client, which a modified client could exploit. Whether the rhythm is one steady beat (sweepable along a wall) or restarts on each block is a design choice |
| **Sequenced mining** | Picks the next block beside the mined area; tracks the combo; widens the area per hit; asks the guard for every block in the area | The highlight | Area breaks must refuse veins, unbreakable blocks and blocks with block entities, and fire the events other mods listen for. No claims mod is installed **[checked]**; wards are the only protection and are an unmerged script |
| **Astral mining** | The tool's real stack is held in the **player's saved data**; a floating entity is only its picture and its position. The entity mines an area on a schedule as the player, sends drops to the owner, and one may exist per player | The floating tool, drawn from the stack | Every way it can end must return the tool: recall, logout, death, dimension change (Waystones is installed **[critique]**), the entity being killed or unloaded, a full inventory (the tool waits in the saved data and is handed back on login or when there is room). Where drops go when the inventory is full |

Open for all five: whether abilities add to equipment's wear, what happens on a tool that is also a Better Combat weapon (its left click), and break-speed penalties while flying or under water.[^critique]

### Veins

| Part | Built as | Unverified or open |
|---|---|---|
| Unbreakable ore | Hardness -1 and high blast resistance, set from pack data. KubeJS's block modification event sets both on **any** block **[checked]**, so vanilla's and other mods' ores can be veins with no new blocks. Create's drills and saws refuse hardness -1 **[checked]** | Pistons; Create contraptions, the roller and schematic tools; Zombies Break & Build; building mods. Each reads hardness **[critique]** but whether each refuses -1 is **[unverified]** |
| What a vein is | A flood fill from the clicked block through blocks in a vein tag | Ore features place scattered blobs that touch diagonally **[critique]**: whether the fill uses six neighbours or twenty-six, its cap, chunk borders, and whether two ore types that touch are one vein |
| Vein state | A sparse record per vein in a chunk attachment or saved data: locked by whom, attempts, any damage from a failed attempt | Depends on the answer to "what does quitting cost" |
| Locks | One player (or one party) holds a vein while a minigame runs; others see it as busy | Whether two players can work one vein together |
| The tool gate | Data: this vein tag needs this tool tag | |
| Sessions | A server-side state machine per player: started, phases, score, timeout, abandoned, done | |
| Minigames | Java, with every number (window widths, counts, speeds) in data | The first version suggested writing minigames in KubeJS. Timing windows, hit positions and prediction are client work; scripts can tune a minigame, not be one **[critique]** |
| Score to quality | The mod maps a score to a quality value and asks the library to write it on the drops | |
| The harvest | Removes every block of the vein; gives graded drops; fires what other mods expect | |
| Prospecting | Instruments that read a latent field or search a bounded area and answer in sound and particles | |
| Where veins generate | Worldgen data in the pack | EMI Ores is installed and shows ore generation **[critique]**; what it shows for veins |

**Contested: quitting a minigame.**

| | A logout or walk-away ends it at no cost | The vein remembers |
|---|---|---|
| For | Simple; no saved state; no punishment for a dropped connection | A player cannot quit and retry until the score is perfect; a vein has stakes |
| Against | Every vein can be retried to the top quality, so the score means patience, not skill | Needs vein state saved; a crash at the wrong moment costs the player something |

Placed: **undecided** (decision 7). The parts table above assumes the vein remembers.

**Contested: in the world or in a screen.** In the world (targets on the rock face) keeps the pack's physical style and needs the overlay work and client prediction. A screen is far cheaper to build and test and can be more precise; it takes the player out of the cave. **Undecided** (decision 7).

**Contested: scored on the client or the server.** Client scoring is smooth under lag and trusts the client. Server scoring is honest and feels worse on a bad connection. For a server of friends: **client scoring with a server check that the result was possible**, unless the author says otherwise.

**The relation to other ore sources** is unsettled (decision 7): Create Ore Excavation's hidden, infinite, machine-drilled veins,[^coe] the Ore Growth plan, bog ore (a soft block dug with a shovel **[critique]**), and what a builder who never plays a minigame does for ore. Gemini's warning, said once: a minigame on every vein risks fatigue unless it is short and later superseded by automation.

## Textiles

The author's design exists, with a plan that uses no Java.[^plan] This is what changes if a textiles mod and the library exist.

| Part of the plan | In the KubeJS-only plan | With the library and a textiles mod |
|---|---|---|
| Product data | Untyped custom data written by one script helper, with a type trap that splits stacks | The library's qualities |
| Layer blocks | No collision and one fixed outline, because KubeJS has no shape per layer | A mod block with a real shape per layer |
| Machine-to-layer delivery | A script helper with a buffer and a stall check on every machine | A mod block that is an item handler, so machines insert into it directly; the stall logic disappears |
| Retting vat | A ticking script block that emits gas every N ticks | A library process with a dose for gas that had nowhere to go; no ticker |
| Moth frame | Sixteen slots, drawn as one of five aggregate fill levels | A mod block with a renderer: sixteen visible worms, each on its own timer in a process |
| Thistle | A script crop that scans for a fan on each random tick | A process whose condition is "in a fan's current" (Create package) |
| Clams and sea silk | A script block reading a gas cell | The same, as a process; the block still pack-registered |
| Placed cloth | 2,048 block states per material, a generated multipart model | A mod block with a block entity and model data: a handful of states. Drawing under Sodium is **[unverified]** |
| Create steps (washing, mixing, weaving) | Nine recipes per step, written by a script loop | Whatever "Carry" decides; washing needs generated variants either way |
| Looms, mills, the woad vat | Multiblocked2 machines with scripts | Unchanged: pack data, calling the library's carry function |
| Dye effects on equipment | A script reading custom data each tick | A data rule in equipment's vocabulary (tier 2) |

**Contested: build textiles in KubeJS now, or on the library.**

| | KubeJS now | On the library |
|---|---|---|
| For | The plan exists and nothing blocks it but the author's answers; it proves the design in play soonest | No throwaway work; real layer shapes and visible worms; typed data from the first day |
| Against | Written twice; the data format changes under existing worlds when it moves | Waits for the spike and the library's first slice |

Placed: **undecided** (decision 6).

## Metals

| Part | Built as | Open |
|---|---|---|
| The qualities | Definition files: which values, on stock or on parts | The author's design of the axes |
| A hot workpiece | A timestamp on the stack compared with game time when read; nothing ticks | |
| Stations (tempering bed, quench trough, grindstone) | Blocks with their own interaction; those on Create rotation are either Multiblocked2 kinetic machines (the route the gas vent uses) or mod blocks in a gated Create package | The first version put kinetic stations in the mod with no gate, against its own rule **[critique]** |
| Instruments (ring, spark, streak) | Server reads the stack; client plays a sound and particles chosen by the value; a text line for accessibility | |
| Iron shadow | A field source entry on cold-iron blocks: data | |
| Chains | Datapack and Multiblocked2 | |

**Contested: stations as Multiblocked2 machines or as mod blocks.** Multiblocked2 keeps them in pack data, reloadable and consistent with the factory decision; its machines are recipe-shaped and awkward for "pull it off when the colour is right". Mod blocks can do any interaction and cost Java per station. Placed: **mod blocks for hand stations, Multiblocked2 for anything that runs unattended.**

## Carpentry

| Part | Built as | Unverified |
|---|---|---|
| Reading a standing tree | In a gated Dynamic Trees package inside this mod: each branch block answers its radius; walk the branches for a straight run, a turn, a fork **[notes]** | |
| Taking a shaped piece | Dynamic Trees returns the felled shape and wood volume but posts no felling event **[notes]** | Whether a piece can be withheld from a falling tree. The route with no patch: a tool takes the piece from the standing tree first |
| Species to classes | Tags generated from the pack's tree inventory, then corrected by hand, across the installed Dynamic Trees addons | |
| The scribe and timber items | An item that previews a cut; timber carrying shape, length and class as qualities | |
| The seasoning stack | A library process with doses for air and wet; a host block in this mod | |
| Charcoal by class | A process or a multiblock; recipes in pack data | |
| Joints | Data in equipment's vocabulary (tier 2), supplied by this mod | |

**Contested: felled-tree harvest or standing-tree harvest.** Taking the piece as the tree falls is what a forester would expect and likely needs a patch into Dynamic Trees. Marking and taking it from the standing tree needs none and may be the better design: the player chooses before the cut. Placed: **standing tree first**; the falling-tree version only if the author wants it after playing.

## Alchemy

| Part | Built as | Open |
|---|---|---|
| The vessel | A library process (doses for heat, air, light) with a host block in this mod that draws its colour | |
| Stills and receivers | Blocks or Multiblocked2 machines; spirits leave as gases through the library's emit event | |
| Salt pans | A layered host like textiles' | Second user of layer logic: this is when the base class moves to the library |
| Living cultures | A process counter that starves or blights | |
| A preparation | One item carrying its values as qualities | Fluids (decision 4) |
| What a preparation does | **Data rules** in the other mods' vocabularies: equipment's wear rules, the process engine's dose-rate modifiers, textiles' cloth rules. Alchemy ships the rules, not code | Each receiving mod must have a rule vocabulary rich enough; this is the suite's real integration work |

**Contested: effects as data rules, or as direct calls.** Data rules keep alchemy free of every other mod and let the pack add effects without Java; they can only express what the receiving vocabulary anticipated. Direct calls can do anything and tie alchemy to three mods. Placed: **data rules**, with a narrow interface added only when a specific effect cannot be expressed.

## Equipment: assembly, wear, repair, lining

One mod: wear and the assembly share one component, and splitting them gives two mods that cannot run apart.

| Part | Built as | Unverified |
|---|---|---|
| The assembly | A component listing parts, each with its qualities and state; a read interface | |
| Per-stack behaviour | Mining rules from the stack's tool component; tool actions per stack; a durability the item carries and never spends **[notes]** | |
| Passing for a tool | One assembled-tool item class. Dynamic Trees tests tool abilities, not tool classes, and Create has almost no references to tool classes **[critique]** | A Create deployer holding one, in game |
| Movesets | A gated Better Combat package in this mod sets its per-stack preset component, which is in Better Combat's `api` package **[critique]** | |
| Drawing an item | A custom item model assembled from part models and tinted from data, cached by part combination | The largest single cost in the suite; nothing about it is verified |
| Drawing armour | A layer on the player model built from the garment and its plates | Sits beside Cosmetic Armours, Create: Trimmed and Iris **[critique]** |
| Wear | Events (a block broken, a blow landed) routed to a part by data rules; named states; symptoms | |
| Rule vocabulary | Wear, lining and joint rules keyed by qualities: the tier-2 surface other mods write to | |
| The bench | A block that lays an item open; data for which fix cures which state | |

**Contested: one item class, or one registered item per tool family.** One class is simpler and lets any arrangement be a tool. A registered item per family (an axe item, a pick item) passes every `instanceof` check any mod makes. The jar reads favour one class; the deployer test decides.

# Where content lives

The first version leaned "split by kind" without noticing that every feature mod has custom blocks, so that still makes seven namespaces and seven art folders.[^critique] There are four options.

| Option | IDs and art | Behaviour | For | Against |
|---|---|---|---|---|
| **Each mod registers its content** | One namespace and one asset folder per mod | In the mod | A mod is a complete thing | Seven namespaces for the pack's ID rules, recipe IDs and visualizer; the author's art in seven source trees; rebalancing needs a rebuild |
| **Mods are mechanism only** | All `faetouched:`, in the pack | In the mod, but only generic | One namespace; reloadable | Blocks needing special behaviour cannot exist at all |
| **Split by kind** | Blocks with a class in the mod; plain items in the pack | In the mod | Clear rule | Still seven namespaces and art folders |
| **Builder types** | **All `faetouched:`, all art in the pack's one asset folder** | The mod supplies block and item *classes* to KubeJS; the pack's startup script declares each block and picks its class | One namespace and one art folder with full Java behaviour; content is still declared in script | KubeJS has the registration hook **[checked: `KubeJSPlugin.registerBuilderTypes`]**; using it from another mod's plugin is **[unverified]**. A block exists only if the script declares it, so a mod removed leaves the script's line failing |

Placed: **undecided** (decision 2). Builder types fit a single pack best; they are a spike item.

# Systems not built yet

Proposed by the research, with no user under the direction decided so far.

| System | Why not now | If built later |
|---|---|---|
| A record of what happened to a thing | It was the base of the vow-based enchanting, which is not the direction | Library |
| Standing rules with breach and atonement | Same | A feature mod |
| Kin by batch | No user | Library; a lot id is a quality |
| Judgement with reasons in words | The market, commissions and a repair diagnosis would use it; none is scheduled | A small feature mod |
| Pacing what arrives | Claim raids are to be built in KubeJS | A feature mod |
| Seeming and truth | Client-heavy and risky under Sodium and Iris | A feature mod, last |
| Checked ladders for "add z, x changes" | The author's standing principle; worth building once processes exist | Library, on top of processes |

# The spike before anything is built

Two to three days of throwaway code.[^critique] Each item is a yes or no in game.

| Question | Decides |
|---|---|
| Does a stack with the quality component still merge after a belt, a vault, a package, a funnel, a Multiblocked2 buffer, a Sophisticated backpack and Terrastorage? | Whether qualities can ride at all |
| Do chunk attachments save and load under C2ME? | Where process and vein state live |
| Can generated variants be hidden or grouped in EMI when they arrive through JEI? Does a patch into Create's result code work on a press, a fan and a basin? | Carry (decision 3) |
| Do a fluid's components survive Create's pipes, tanks and basins, and Multiblocked2's tanks? | Fluids (decision 4) |
| Does hardness -1 set by KubeJS stop pistons, contraptions, the roller, Zombies Break & Build and the building mods? | Whether veins are safe as plain blocks |
| Can a Java mod's block class be used from a KubeJS startup script? | Where content lives (decision 2) |
| Does a deployer accept an assembled tool that is not a vanilla tool class? | Equipment's item model |
| Does the recipe pipeline pass its own in-game round trip? | Whether generated variants have a generator |

# Build and release

- A new **`suite/`** folder holds one multi-project Gradle build: the library and each feature mod as a project, each keeping its rules in a package with no Minecraft in it so they are unit-tested without the game.
- A **`tools/suite.js`** mirrors `tools/fixes.js`: build, check, install, with a source stamp per jar.
- **`fixes/` is untouched.** Its release stamp is the git tree of that folder, and the tester-pack tool refuses a release when a local jar is not the fixes jar **[critique]**; that tool needs a general path for the suite's jars.
- **One version number** for the whole suite unless a mod is ever released alone.
- The build-time **validator** runs the mods' own decoders over the pack's definition files and the registry dumps, so a bad file fails before the game starts.

# What the shape costs

- **Seven feature mods are seven places to look**, and a change to a shared format rebuilds several jars.
- **The library's gravity.** Every hard problem will be argued into it. The second-user test is the guard, and this version applies it to itself: overlays, hot workpieces, minigame sessions and both kinds of drawing are out.
- **Abilities is a contract.** Other mods depend on it.
- **Tier 2 is where the work is.** "Cross-compatibility built in" is only as good as each feature mod's rule vocabulary. An effect nobody anticipated needs a vocabulary change in the receiving mod.
- **Gemini's disagreement with the author's call**, recorded once: separate jars per feature buy standalone release that five players will not use, and the same separation could be had as modules in fewer jars at lower cost.[^critique] This page is written inside the author's call.

# Where the main session and Gemini differ

- **The patch into Create.** Gemini proposed it in phase 2 and asks the spike to test it beside generated variants. Testing both is right. The main session still ranks it second: its cost returns at every Create update, and the variant route's costs are paid once.
- **"Framework mod" as a label.** Gemini is right that it is not a home. The warning it carried is kept under "What the shape costs".
- **Minigames in KubeJS.** The first version floated it; Gemini calls it unrealistic. Agreed for the game itself; the numbers still belong in data.

# Decisions for the author

Gemini's seven, in its order, with three it left out.

1. **The bar.** "Cleanly modular per feature, tested together, each removable without a crash", as this page assumes; or independence across subsets?
2. **Where IDs and art live.** Builder types, so everything stays `faetouched:` with one art folder; or a namespace per mod?
3. **Carry through Create.** No patch (one graded input per Create step, generated variants, washing included); or a gated patch so Create keeps two-input graded steps and single recipes? The spike can measure both.
4. **Qualities on fluids.** On fluid stacks, pending the spike; or on items and vessels only?
5. **Retiring the enchanting and anvil mods.** Easy Anvils, Mending Rework, Mending + Infinity, Enchantment Descriptions, EMI Enchanting, and Modest Magic's enchanting recipes; and where plain renaming goes.
6. **The first slice after the spike.** Abilities and mining (the new mining loop in friends' hands soonest, textiles waiting); or the library spine and textiles (qualities, carry and processes proved on a chain already designed)?
7. **How mining and veins feel**, before that mod is coded:
   - Tempo striking on one steady beat, or restarting on each block?
   - Vein minigames in the world or in a screen?
   - Does a vein remember a quit or a failure, or allow free retries?
   - How do hand-mined veins, Create Ore Excavation's drills, Ore Growth and a builder's basic ore supply divide the ore?
8. **One version number** for the whole suite, or one per mod?
9. **The variant budget.** How many distinct stacks may one item have?
10. **Hand stations as mod blocks and unattended ones as Multiblocked2 machines**, as placed above, or everything on Multiblocked2?

# Open questions

- Every item in the spike table.
- How a tool gets an ability is not designed; it is the heart of what replaces enchanting.
- Whether abilities add to equipment's wear, and how they meet Better Combat's left click.
- Drawing: placed cloth with model data under Sodium; the assembled item model; armour layers beside the cosmetic mods and Iris. None is verified.
- Gemini could not read method bodies in its run, so what other mods do with hardness -1 is unread by anyone.
- The build sequence in [The systems suite](/proposals/systems-suite.md) predates all of this and is to be redrawn once the decisions above are made.

[^suite]: The systems suite: "The author's response on enchanting", "The author's direction for mining", "The author's call on the shape of the mods".
[^critique]: Gemini's critique: its "Problems" under false assumptions, structure and improvements; its four-home alternative; its seven questions. The main session re-read six of its factual claims on 2026-11-30 (KubeJS's block modification, Create's missing EMI plugin, the fan type registry's priority, Easy Anvils' own menu, no claims mod, KubeJS's builder-type hook); all held and are marked [checked] here.
[^fable1]: Fable's phase 1 note, "Problems hit and claims not checked": Create's recipes carrying item data, Better Combat's per-stack preset, Dynamic Trees' felled-shape record, the hidden-durability requirement, the enchantment tags.
[^fable2]: Fable's phase 2 note, "Checked, and what was read": the reload path, Create's public registries, data maps, noise sampling, attachments, the custom ingredient, doses and windows, the static, slow and dynamic classes.
[^gemini2]: Gemini's phase 2 note: rooms invalidated by events with a timed re-check; the offline validator; debug and test commands.
[^plan]: The textile plan's sections 1 and 2: product data, layer blocks, delivery, placed cloth, and each mechanism's build route.
[^coe]: The Create Ore Excavation concept's description.
[^neoforge]: The universal jar's file list, searched on 2026-11-30 for `PlayerEvent$BreakSpeed`, `PlayerEvent$HarvestCheck`, `PlayerInteractEvent$LeftClickBlock`, `BlockEvent$BreakEvent`, `RenderHighlightEvent`, `RenderLevelStageEvent`, `RegisterKeyMappingsEvent`, `RegisterGuiLayersEvent`, `PayloadRegistrar`, `ExplosionEvent$Detonate`, `PistonEvent`. Presence only; no method was read.
[^create]: `node tools/jar.js` on 2026-11-30: `BlockBreakingKineticBlockEntity` passes `getDestroySpeed` to `canBreak`, which compares with -1.0; a search for `EmiPlugin` gives 0 hits in 13,009 entries while `compat/jei/CreateJEI` exists; `FanProcessingTypeRegistry` and the built-in fan types name `getPriority`.
[^kubejs]: `node tools/jar.js grep`, 2026-11-30: `BlockModificationKubeEvent$BlockModifications` names `setDestroySpeed`; `KubeJSPlugin` and `BuilderTypeRegistryHandler` name `registerBuilderTypes`. Names only; neither was run.
[^easyanvils]: `node tools/jar.js grep`, 2026-11-30: `ModAnvilMenu` in its registry class; 0 hits for `AnvilUpdateEvent` in 76 entries.
[^metals]: The startup script's ore loop: `.hardness(3)` for ores and `.hardness(4.5)` for their deepslate forms.
