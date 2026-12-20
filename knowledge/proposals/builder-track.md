---
type: Proposal
title: What the builder track is in play
description: Pillar 1 has no system concept. Compares a written rule classing building blocks as free, machine-gated or merchant-gated, a builder economy, and builder goods as merchant trinkets; recommends the rule first.
tags: [builder, design, recipes]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (pillar 1, audience, open questions)
  - id: stock
    resource: /systems/stock-demand.md
    title: Stock Demand (engineer track, rate ratchet)
  - id: draft
    resource: ../../reference/research/2026-10-24-materials-draft.md
    title: Materials draft, sections 3.8, 3.11 and 7 (consignments, trinkets TR01 to TR07, pillar check); a proposal, not accepted as a whole
  - id: modlist
    resource: ../../reference/modlist.csv
    title: Generated mod list (every mod named here is enabled)
  - id: create-jar
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Create 6.0.10 jar, recipe files for casings, copycats and brass, read 2026-11-03
  - id: framed-jar
    resource: ../../minecraft/mods/FramedBlocks-10.6.3.jar
    title: FramedBlocks 10.6.3 jar, recipes for the framed cube and Framing Saw, read 2026-11-03
  - id: copycats-jar
    resource: ../../minecraft/mods/copycats-3.0.11+mc.1.21.1-neoforge.jar
    title: Create Copycats+ 3.0.9 jar, 30 crafting and 40 stonecutting recipes listed, a sample read 2026-11-03
  - id: framed
    resource: /archive/mods-legacy/framedblocks.md
    title: FramedBlocks concept (block and item counts)
  - id: copycats
    resource: /archive/mods-legacy/copycats.md
    title: "Create: Copycats+ concept (block counts, feature toggle)"
  - id: sophisticated
    resource: /archive/mods-legacy/sophisticatedbuilding.md
    title: Sophisticated Building concept (based on Effortless Building)
  - id: effortless
    resource: /archive/mods-legacy/effortlessbuilding.md
    title: Effortless Building concept
  - id: now
    resource: /now.md
    title: Now (filling Role in the pack waits on the vision)
---

# What to decide

What the builder track is as a system: a written rule for how decorative blocks are obtained, that rule plus a way to earn, or that rule plus a part in the merchant's story. Also which overlapping building mods to merge.

# Why now

[Pillar 1](/design/vision.md) has no system concept. Nothing in [systems](/systems/) is about it, and [Stock Demand](/systems/stock-demand.md) places itself on the engineer track.[^stock] The vision's first open question asks where the soft line falls, for example whether Create's casings and copycats need a recipe without machines.[^vision]

**The author's call (2026-11-10, after this was written):** builder and engineer should not be strict separate lanes, so there is no separate builder system for now; builder-facing items can be carved out after the fact. Where the soft line falls (casings, copycats) stays open, case by case, until then.

- The vision replaces nearly every built-in mod recipe.[^vision] Without a rule, that work has no test for decorative mods.
- 222 Mod concepts still say "No pack-specific role decided yet",[^roles] and filling them waits on the vision.[^now] The rule settles the building mods' share (inference).
- Stock recipes already answer most of the example: andesite and copper casings are applied by hand, and Create's copycat step and panel are cut from zinc ingots on a stonecutter. Only the brass casing waits on a machine, as brass comes from heated mixing.[^create] No pack script changes these.[^scripts]

# Options

**1. A written rule (a playbook).** Each mod gets a default class, with exceptions per block. The defaults below are a first guess, not a survey.

| Class | The test | Likely defaults |
|---|---|---|
| Free | No technical use: standard crafting | Chipped, FramedBlocks, Handcrafted, the seven Macaw's mods, Beautify, Fairy Lights, Dramatic Doors, MultiBeds, Joy of Painting, Chimes |
| Machine-gated | Having it without its automation makes no material sense | Brass casing; per block in Create Deco, Bells & Whistles and Bits 'n' Bobs |
| Merchant-gated | Made of something only he brings | Decoration from cold iron or steel, if any (inference) |

Supplementaries needs exceptions: it mixes jars and sconces with faucets and spring launchers.

- For: the smallest step; gives the recipe rework its test; settles the example by rule, not case by case.
- Against: gives builders nothing new to do. Merchant-gating is legal, as trading is a standard means,[^vision] only if a non-engineer can reach him: the draft says a builder is never blocked from imports, yet opens his first goods on a working fan.[^draft] [World-wide progress](/proposals/progression-gating.md) would resolve that.
- Cost: one playbook and one survey pass over about 25 to 30 enabled mods (rough estimate).

**2. A builder economy.** Builders sell furniture, art and farmed goods to the market.

- For: a reason to build, and an income that needs no automation.
- Against: Stock Demand says nothing on the builder track should depend on it, and pillar 1 wants no forced bridge,[^stock][^vision] so it can only be optional. The market opens at the end of stage 3.[^vision] The rate ratchet rewards sustained throughput, which hand-made goods can't hold (inference), so they need a flat price of their own.
- Cost: a few rows in the demand pool plus a flat-price rule, and it can't start before the economy design (B-011).

**3. Builder goods as the merchant's trinkets.** The draft has the merchant take existing goods as payment (its TR01 to TR07: fairy lights, clocks, chimes, instruments, paintings, soaps, soft goods), so a builder-only player can serve him.[^draft]

- For: no new content; reaches the story in stage 2; a builder's goods could buy the group's imports (inference).
- Against: the vision has him ferry trinkets from the human world, while the draft has him take them, so one must be reread. The author set aside how the builder track meets the story (2026-10-24).[^vision] It waits on [story delivery](/proposals/story-delivery.md).
- Cost: price rows, once the merchant exists.

**Overlaps worth merging** (removing a mod is the author's call):

- **Building tools:** Effortless Building and Sophisticated Building are both enabled,[^modlist] and the second is based on the first.[^sophisticated] Their listed modes overlap,[^effortless] so a builder needs only one (inference).
- **Disguise blocks:** FramedBlocks (236 blocks), Copycats+ (about 46) and Create's own two copycats do one job.[^framed][^copycats] FramedBlocks starts from planks and sticks, and its saw needs iron;[^framed-jar] the sampled Copycats+ recipes cut zinc ingots,[^copycats-jar] and it can switch each shape off.[^copycats] So FramedBlocks suits the builder's default, with Copycats+ trimmed (inference).

# Recommendation

Option 1 now. Add option 3 once the merchant exists, if the author reopens the set-aside question. Park option 2 until B-011.

- Option 1 unblocks real work today and depends on nothing else.
- The fiance wants to build at leisure,[^vision] and free blocks serve that directly; income and story are extras she can ignore.
- Option 3 costs almost nothing later, while option 2 stacks a second rule on a market that isn't designed yet.

# How it serves the pillars

1. **Two tracks:** this is the pillar's missing system, and it keeps the anti-goal out of decoration.
2. **Factorio scale:** free blocks drop out of the rework, leaving effort for factories (inference).
3. **One backbone:** Create's decorative blocks get a clear line against its machines.
4. **A living economy:** option 2 alone touches it, and stays optional.
5. **Every recipe is discoverable:** crafting recipes stay in EMI, and the rule hides nothing.

# Questions for the author

1. Is "free unless the rule says otherwise" the right default for every block with no technical use?
2. Do you want merchant-gated decoration at all, or should a builder never need him?
3. Do you want to reopen how the builder track meets the story, for option 3?
4. Which building tool stays: Effortless or Sophisticated?
5. Does Copycats+ earn its place beside FramedBlocks?

[^vision]: The vision: "Pitch", "Stages", "Audience", "Known pillars" (pillar 1) and "Open questions".
[^stock]: Stock Demand: "Goal" and "The rate ratchet".
[^roles]: Count of `knowledge/mods/*.md` with that sentence, 2026-11-03. It includes libraries and other mods this rule doesn't touch.
[^now]: Now, "Next", item 1.
[^create]: Recipe files `item_application/andesite_casing_from_log.json`, `copper_casing_from_log.json`, `copycat_step_from_ingots_zinc_stonecutting.json`, `copycat_panel_from_ingots_zinc_stonecutting.json` and `mixing/brass_ingot.json`, the only recipe making brass from raw metals. Andesite alloy is shaped crafting from andesite and iron nuggets.
[^scripts]: No file under `minecraft/kubejs/server_scripts/` or `startup_scripts/` mentions casings or copycats (searched 2026-11-03).
[^draft]: Materials draft: section 3.8 (consignment schedule; M1 opens on a washed-ore batch and a working fan), section 3.11 (trinkets) and section 7 (pillar check).
[^modlist]: `reference/modlist.csv`: effortlessbuilding 4.2 and sophisticatedbuilding 5.1.2, both enabled.
[^sophisticated]: Sophisticated Building concept, from its jar.
[^effortless]: Effortless Building concept: mirrors, arrays, build modes and a block randomizer.
[^framed]: FramedBlocks concept: 236 blocks and 214 items.
[^copycats]: Copycats+ concept: about 46 blocks and 45 items, and a feature toggle per copycat.
[^framed-jar]: `framed_cube.json` (planks and sticks) and `framing_saw.json` (framed cubes and an iron ingot).
[^copycats-jar]: A stonecutting recipe from `c:ingots/zinc`; not every recipe was read.
