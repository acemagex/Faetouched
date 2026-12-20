---
type: Proposal
title: Gas logging and a gas mod
description: Parked (2026-11-27), then reopened by the author on 2026-11-30 (the gas system is to move to its own mod, to link with the pack's other mods). Three ways to put gas inside blocks and let gases reach AgriCraft crops, weighed after AgriCraft 4.0.30 added loggable fluids. A general block-in-block logging mod, and the gas system moved into its own Java mod with gaslogging (three independent plans, by Fable 5.2, Opus 5.5 and Gemini 4 Neon), were both judged not worth a new mod. The pack keeps the KubeJS gases, uses AgriCraft's fluid list for liquid crops, and lets gases act on crops from under the soil.
tags: [gases, agricraft, fluidlogging, java-mod]
status: draft
verdict: parked
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
mods: { agricraft: "4.0.31", kubejs: "2101.7.2-build.381", create: "6.0.10", lithium: "0.15.4+mc1.21.1", sodium: "0.8.15+mc1.21.1", c2me: "0.4.0-alpha.0.124+1.21.1", scalablelux: "0.3.0-alpha.0.8+1.21.1" }
sources:
  - id: notes
    resource: ../../reference/research/2026-11-27-gas-mod-plans/agricraft-fluidlogging-notes.md
    title: AgriCraft 4.0.30 and the gases, research notes (CropFluids, AgriGrowthConditionRegistry, CropBlock, SimpleFluidloggedBlock, OpenEndedPipeMixin; the crop block's 816 states; KubeJS gas fluids flowing as air)
  - id: blocklog
    resource: ../../reference/research/2026-11-27-gas-mod-plans/blocklogging-mod-plan.md
    title: Block-in-block logging mod, plan draft 1 (Fable 5.2 xhigh, 2026-11-26)
  - id: fable
    resource: ../../reference/research/2026-11-27-gas-mod-plans/plan-fable.md
    title: Gas mod with gaslogging, plan draft 2 (Fable 5.2 xhigh, 2026-11-26)
  - id: opus
    resource: ../../reference/research/2026-11-27-gas-mod-plans/plan-opus.md
    title: Gas mod with gaslogging, plan draft 1 (Opus 5.5 max, dated 2026-11-26 in its header, written 2026-11-27 UTC)
  - id: gemini
    resource: ../../reference/research/2026-11-27-gas-mod-plans/plan-gemini.md
    title: Gas mod with gaslogging, plan (Gemini 4 Neon XHigh, a read-only agy run, 2026-11-27)
  - id: compared
    resource: ../../reference/research/2026-11-27-gas-mod-plans/compared.md
    title: The three gas mod plans compared, with a check of AgriCraft's condition registry
  - id: agricraft-src
    resource: https://github.com/Vivoxti/AgriCraft-ReReloaded/tree/4.0.30
    title: AgriCraft ReReloaded source at tag 4.0.30 (matched against the installed jar with tools/jar.js)
---

# Reopened (2026-11-30)

The author, 2026-11-30: "We should migrate the gas system to its own mod at this point, to get around the limitations that come with KubeJS. This lets us more reasonably link it to all of our proposed systems." That reverses the parking below for option C's core (the gas system as a Java mod). The reason has changed: not gas inside blocks for crops, but linking gases to the pack's own mods ([The systems suite](/proposals/systems-suite.md), "The author's present direction"). Whether gas inside host blocks comes with it is open. The three plans compared under option C, and what they agree on, are the starting point; nothing is built.

**When** (the author, 2026-11-30, after both analysts of [the gameplan](/proposals/systems-suite-gameplan.md) recommended porting only when the script engine fails a need): "We will port the gas engine when we are at the stage where a system uses gas. I don't want to hold on to the system even if it's 'good enough' until doing so has a risk of affecting other development, but it doesn't need to be priority one." **Replaced later the same day** (the author, after a third review of the gameplan): "Effluvia port prior to Hand and Hearth. Rip the bandaid off." The port is its own phase (3a in the gameplan) before Hand and Hearth, which is then built against the Java engine. Until the port, the script engine answers the library's gas interface. New for the port's design, also the author's calls of 2026-11-30: gases carry qualia (a saved table of values per cell, carried through every move and reaction, with an amount-weighted average when gases meet), and a gas-coupled site keeps its chunks loaded while its process runs, up to a cap.

# The question

AgriCraft ReReloaded 4.0.30 lets crop sticks hold fluids from other mods (`core.fluidloggable_fluids`, the option the author asked its developer for on 2026-11-17). The author asked on 2026-11-26 whether [gases](/systems/gases.md) could use it, so a plant grows "in" a gas, and then whether gas, or any block, could be logged inside other blocks in general. Two mods were planned and both were parked; this records them for a later change of mind.[^notes]

# What AgriCraft 4.0.30 allows

- A listed fluid becomes a value of one block-state property, `agricraft_fluid`, resolved through the fluid registry, so even the gas fluids (registered with no block and no bucket) could be listed. Each listed fluid adds 816 crop states (2 x 2 x 3 x 4 x 17); a change needs a restart, and server and clients must match.[^notes]
- A plant's `fluid_condition` reads `Level.getFluidState` at the crop itself. A matching fluid is fertile; any other fluid makes the plant shrink back stage by stage (lava kills it). So gas logged into an ordinary crop withers it.[^notes]
- `block_conditions` reads the block two below the crop, under the soil. A miss stops growth without harm; only the first condition the crop's strength doesn't skip counts.[^notes]
- Another mod can add its own growth condition: `CropBlockEntity.getFertilityResponse` checks every condition in `AgriGrowthConditionRegistry.getInstance()`, whose `add` is public, and the magnifying glass lists unmet ones.[^compared]
- Gases have no bucket, so only a script could log one, and a logged gas fluid gets fluid ticks: with no block of its own it "flows" as air, which would likely erase the cloud cells beside the crop (untested).[^notes]

# The three options

## A. Within the pack, no new mod (chosen)

Liquid crops use AgriCraft's list: the liquids the gases condense into (quicksilver, moonwater, vitriol, vermilion) are real fluids with buckets, the case the list was built for. Gases reach crops as an invisible effect from below, as if leaching into the soil above: the gas lies under the soil, never inside the sticks.

- **Pros:** no new code base or release to maintain; the KubeJS gas engine keeps working as tested; `block_conditions` works today with no AgriCraft config, for gas from any of the 17 gases at no state cost; rising gas naturally collects against the ceiling of a cavity, which is the cell under the soil.
- **Cons:** gas is never inside the crop; through `block_conditions` the requirement shows only as AgriCraft's riddle tooltip ("A certain block must lie hidden right beneath the soil"), and a script effect shows nowhere; one block condition per plant, skipped at high strength; each listed liquid costs 816 states, and a removed one leaves its crops dry.
- **Variants weighed and set aside:** listing the gas fluids themselves (816 states each, the air-flow risk, ordinary crops withering, script-only filling); script-driven growth through AgriCraft's API (invisible to its tooltips); a shared carrier fluid with the gas kept in the block entity (816 states in all, but AgriCraft shows only the carrier).

## B. A general block-in-block logging mod

Any host block (ID or tag) holds one logged block state or fluid (ID or tag) in its own space; `Level.getBlockState` always returns the host. Planned by Fable 5.2 at xhigh.[^blocklog]

- **Pros:** logs anything in anything, gases included; other mods never see a changed host; storage in a sparse NeoForge chunk attachment, away from the chunk classes that Lithium, Sodium, ModernFix, FerriteCore, C2ME and ScalableLux rewrite; two mixins on `LevelChunk` in the MVP; rendering through NeoForge's `AddSectionGeometryEvent`, with no Sodium mixins.
- **Cons:** a logged block is passive by default (no collision, redstone or block entities; ticks, light and flowing fluids each a later, riskier hook); its fluid hook meets Lithium's overwrite of `LevelChunk.getFluidState`; rendering under Sodium 0.8 beta and Iris untested; about 3,500 to 5,000 lines for the MVP, 6 to 10 sessions; a Java mod to keep up with NeoForge and Sodium.
- **Parked:** the author judged a general mod of that scope not worth it (2026-11-27).

## C. The gas system as a Java mod with gaslogging

The KubeJS gas system moves into its own NeoForge mod, with gas held inside host blocks as one of its features. Three independent plans from the same brief: Fable 5.2 at xhigh, Opus 5.5 at max, Gemini 4 Neon XHigh.[^fable][^opus][^gemini]

- **Where all three agree:** open gas stays layered cloud blocks with the same `faetouched:` IDs (native meshing, glimmermist's light, explosions, `entityInside`, visibility to other mods); gas inside a host goes in a sparse chunk attachment; one accessor hides which store a cell is in, so every rule is written once; hosts are `pass` (today's permeable blocks) or `hold`; gas definitions become reloadable datapack JSON with validation, plus a KubeJS plugin; the stub tests are ported to JUnit and GameTests; the KubeJS gases run until one switch commit; an M0 spike first (rendering under Sodium and Iris, attachments under C2ME, registering into `faetouched:`).[^compared]
- **Where they differ:** the block-change mixin (none in Fable and Opus, who rely on events and checks on read; required in Gemini); the vent (Fable keeps Multiblocked2 at first, the others make it a native Create kinetic block); migration (Opus runs both engines side by side for comparison); size (Fable and Opus about 11,500 to 15,000 lines, Gemini about 6,500 to 9,000, likely low for the same scope).[^compared]
- **Pros:** the KubeJS limits go (Rhino overloads, hidden methods, scripts loaded twice, no kinetic blocks, same-block face culling, gas placed by `/setblock` waking late); the queue survives restarts; gas inside fences and crop sticks moves and reacts like any cell; a real AgriCraft gas condition through the registry; Jade and EMI pages.
- **Cons:** the largest risk is behaviour drifting in the port of about 4,000 lines of tuned rules; 11 to 23 sessions in all; rendering gas inside hosts under Sodium and Iris untested; a mod to build, release and update, whose jar isn't in the pack's git (how it reaches the pack is open); the gas stub tests and controls retire or freeze.
- **Parked:** the author judged a new mod not worth it (2026-11-27).

# Verdict

**Parked** (the author, 2026-11-27): "I don't think having a new mod is worth it. We can use standard fluidlogging with the new agricraft feature, and gases affecting crops can be an invisible effect below the agricraft crop, like leaching into the soil above." Option A is the route; B and C stay here in case that changes.

# Questions left for when it's built

- Which liquids go in `fluidloggable_fluids` (each 816 states), and their fluid IDs.
- How the gas under the soil acts: an AgriCraft `block_conditions` requirement (visible as the riddle, growth stops without it), a gas-script rule that helps or harms the crop above, or both.
- Whether a gas under the soil is used up as it acts.

[^notes]: The research notes of 2026-11-26 and 2026-11-27, from AgriCraft's source at tag 4.0.30 matched against the installed jar: `CropFluids`, `AgriGrowthConditionRegistry` (the fluid condition at source lines 142-161, the block condition reading `pos.below().below()`), `CropBlock` (properties at lines 160-167, `updateShape` scheduling fluid ticks), `SimpleFluidloggedBlock`, `OpenEndedPipeMixin`; NeoForge 21.1.265's `BaseFlowingFluid.createLegacyBlock`.
[^compared]: The comparison, including the check of `CropBlockEntity.getFertilityResponse` (lines 286-300) and `AgriRegistry.add` at tag 4.0.30.
[^blocklog]: The block-in-block plan: storage options, mixin greps of Lithium 0.15.4, C2ME, Sodium, ScalableLux, ModernFix and FerriteCore, and a prior-art survey of NNP Fluidlogging and Fluidlogged-Refilled.
[^fable]: Fable 5.2's plan (draft 2).
[^opus]: Opus 5.5's plan (draft 1).
[^gemini]: Gemini 4 Neon XHigh's plan; its run couldn't use `jar.js class` or `gh api`, and marks what it couldn't confirm.
