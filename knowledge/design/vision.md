---
type: Vision
title: Faetouched vision
description: Pitch, story, stages, audience and pillars from the vision interview (B-003): an engineer trapped in the realm of the fae, a builder track and an engineer track, non-linear factory growth.
tags: [design]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-01T02:48:27Z }
---

# Pitch

Vanilla progression stays largely untouched; almost every other system is rebalanced into one interlaced progression. The inspiration is Factorio: factories that grow in scale over time, instead of one machine per process being enough forever.

Nearly every built-in mod recipe will be replaced. The early game introduces machines in a relatable way: standalone machines (a lone millstone) doing the recipes players expect, before factories take over.

Growth is not a linear tree. Factories expand by more modules, bigger frames and higher-tier fillers, and progression interleaves these so players choose (more modules, or better tiers?).

# Story

From the author, 2026-10-24. An engineer exploring a prospective property for their research stumbles through a thin veil into the realm of the fae, and is trapped there. They must figure out how to survive, and hopefully escape. They are intelligent, but much in this realm doesn't exist in the human world, and much is missing. That is the pack's core function and the in-story reason the progression is reworked: all tools and ores are adapted to the realm.

# Stages

1. **Survival.** The player learns to work with the materials around them and begins building machinery to deduce the properties of the realm.
2. **The merchant.** At a certain stage a fae merchant, fascinated by what the player has done, offers a deal: the merchant travels between the realms and ferries trinkets and components from the human world, in exchange for products to trade with the other fae, who are fascinated by trinkets and human technology. The merchant's tasks and trades introduce multi-step production chains and the earliest factory blocks, which need human-world components.
3. **The nobility.** Several fae nobles make grandiose, novel requests. For mass-produced goods (for their subjects too, so bulk, and more complex items) they give expensive materials the player can't find alone, and knowledge of properties and systems they know from their upbringing. Factory modules arrive here. The phase ends with the player developing a technology that sells items automatically, which unlocks the market.
4. **The war.** The rulers of the fae kingdom offer to return the player to the human realm and free them from every contract they've accepted along the way. The price is high: a war is coming, and the rulers want machines, weapons and medicine to swing it, and won't free the player until victory is guaranteed. The largest factory modules unlock and scale truly matters. In the end the player requests their freedom but chooses to stay: what they've done here outweighs what they could do in the human realm.

# Audience

The author, their friends and their fiance; nobody else. The friends and the author would be happy with a raw technical pack. The fiance is new to Minecraft and wants to build pretty things at leisure without learning automation. Both groups have to be served by the same pack.

# Known pillars

1. **Two tracks: builder and engineer.** Anything without a technical use (decoration, building blocks, furniture) is obtainable by standard means (crafting, trading, finding) without using machines directly. Only technical content runs through machines and factories. The line is soft: if having a block without its automation makes no material sense, the automation stays required. The tracks need no forced bridge. The anti-goal, in the author's words, is GregTech-style gating, where even survival tools and armour take considerable grind and infrastructure.
2. **Factorio-scale production without Factorio-scale lag.** Large factory multiblocks where a few blocks do the processing and the rest is structure that lets them run. Factory skeletons are placed from schematics and filled in with filler blocks. See [Factories](/systems/factories.md).
3. **One shared mechanical backbone.** Machines and factories run on one power and logistics system that players learn once; currently [Create](/mods/create.md).
4. **A living economy.** A rotating market ([Stock Demand](/systems/stock-demand.md)) gives production a purpose beyond progression.
5. **Every recipe is discoverable.** One recipe viewer shows all pack content, factories included; a mod that breaks it doesn't go in. Currently [EMI](/mods/emi.md).

# Constraints

- Minecraft 1.21.1 on NeoForge 21.1.265.
- Built from configs, KubeJS scripts and datapacks. Custom Java mods only as a last resort. Relaxed by the author on 2026-11-30 for the interlacing systems of [the systems suite](/proposals/systems-suite.md) (enchanting, metal qualities, repair, equipment building): "we will likely be making a custom mod", and a data-driven library mod of the pack's own is being researched.
- The author makes all art.

# Open questions

- Which builder-facing items need a recipe without machines (Create's casings, copycats): the author's call (2026-11-10) is that builder and engineer are not strict lanes, so builder items are carved out after the fact, not by a strict line, and the emphasis on separate tracks is dropped. Pillar 1's "two tracks" wording may need the author's note to match.
- Target playtime and difficulty.
- What gates each stage in play. Astages, a staging mod, is installed and may handle the gating.
- "Vanilla progression stays largely untouched" against "all tools and ores are reworked": which vanilla parts stay? Decided so far (2026-10-24): iron becomes bog iron with a reworked processing chain. The author's answers of 2026-10-28 ([Materials](/systems/materials.md)): a coal-less overworld, existing items keep their names (no renaming yet), steel starts as a plain blast-furnace recipe, and every recommended metal is added. The author's calls of 2026-11-30 ([The systems suite](/proposals/systems-suite.md)): enchanting is to be replaced, and ore veins can't be broken by normal means but are mined whole through a minigame. Which other vanilla parts stay is still open: the author outlines progression first.
- Other dimensions (B-013): BetterNether and BetterEnd are installed again (2026-10-29) and stay for their dimensions' worldgen; only their processing machines are to be disabled and hidden (the author, 2026-11-18). Twilight's dimension is to be disabled in B-022 (open). Where the dimensions sit in the story is still open. Claude proposed the Nether as the hostile Unseelie lands and the End as the edge of the realm where the Veil is thinnest; the author doesn't dislike reworking them to fit that (2026-10-24). No worldgen mod is settled (B-010).
- How the builder track meets the story: set aside by the author for now (2026-10-24).
- The merchant: an NPC at least for him. The pack's NPCs are built on Easy NPC as text presets (the author's call, 2026-11-21; works in game: see the [custom NPCs playbook](/playbooks/custom-npcs.md), which names the Merchant as a candidate Easy Model NPC); the merchant concept still says nothing is chosen. Open: how to call and dismiss him, and whether he is an Easy NPC.
- Contracts (2026-10-24): FTB Quests quests that grant AStages stages through the AStages-FTB Quests addon, not physical items (tedious and exploitable). Mutually exclusive questlines should let a player pick a path until the endgame. Checked in the jars (2026-11-12, [exclusive choices](/proposals/exclusive-choices.md)): the addon and FTB Quests 2101.1.38 are installed; FTB Quests' own Stage reward never reaches AStages, so the addon's reward is the bridge, and its claim is untested and may fail on this version (Part 0 of `prototypes/exclusive-choices/README.md`).
