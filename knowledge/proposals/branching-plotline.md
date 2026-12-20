---
type: Proposal
title: The branching plotline
description: A full plot inside the vision's four stages (F6): a cast of five nobles and two rulers with wants, and ten choice points where the player takes one patron's recipe set and not the other, both paths reaching every goal, with everything unchosen unlocking at the end. Built only from the mechanics the exclusive-choices proposal found workable; stage gates are left as placeholders, and item 9's check shows the named materials exist for most pairs, with C9 failing, C5 failing for the market and C7's two sides sharing an input.
tags: [story, progression, quests, nobles, choices]
status: draft
mods: { astages: "2.5.3-1.21.1", ftbquests: "2101.1.41", twilightforest: "4.8.3345", betterend: "21.0.44", betternether: "21.0.35" }
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
sources:
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (story, the four stages, audience, pillars, open questions)
  - id: choices
    resource: /proposals/exclusive-choices.md
    title: How exclusive choices would work (mechanics M1 to M7, the addon caveat, scope and EMI options; read in jars, not run in game)
  - id: uses
    resource: /proposals/nether-end-twilight-uses.md
    title: New uses for the Nether, End and Twilight Forest content (materials into chains, noble payments, goods for each stage)
  - id: inventory
    resource: ../../reference/research/2026-11-11-nether-end-twilight-inventory.md
    title: The Nether, End and Twilight Forest inventory (F3), the source of the confirmed IDs
  - id: gating
    resource: /proposals/progression-gating.md
    title: How the player moves between stages (no verdict yet; what gates each stage is open)
  - id: contracts
    resource: /systems/contracts.md
    title: Contracts (exclusive questlines that converge; convergence by "one completed")
  - id: graph
    resource: ../../reference/research/2026-11-12-recipe-graph.md
    title: The recipe graph (F1), "The choice pairs" - the lock mode's run over the ten pairs, on the export of 2026-11-10
  - id: dumps
    resource: ../../reference/dumps/item.txt
    title: Item registry dump; every item ID below was found in it on 2026-11-12
---

> **Engine change (2026-11-20):** where this proposal names MMR or MMR Create, read Multiblocked2: [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced them. Multiblocked2 has no built-in structure actions or experience, loot table and command outputs, which MMR had; those need scripts ([MBD2 machines](/apis/mbd2-machines.md)).

# What to decide

Whether this is the story the pack tells: who the fae are, what each wants, and where the player must pick one patron over another. It decides no stage gate and no recipe. Where the author's progression outline is missing, the text says **[OUTLINE]** and stops.

Every choice here is built from the seven mechanics of [exclusive choices](/proposals/exclusive-choices.md), which were read in the jars and **not yet run in game**.[^choices] If that proposal's test fails somewhere, the choice points keep their story and change their wiring.

# How a choice is wired

One pattern serves all ten choices, so the plot never needs a mechanic of its own.

1. **The fork (M1).** A quest, "the offer", with `max_completable_dependents` 1, and two quests after it, one per patron. Taking one excludes the other.[^choices]
2. **The seal (M4).** Each patron has a seal, a new pack item (a `faetouched:` item not yet registered; art or a placeholder needed). The recipes of the patron's set need the seal as an ingredient. This is the only lock that reaches Create and MMR recipes.[^choices]
3. **How the seal arrives.** Two variants, and each choice names one:
   - **Handed out:** the patron's quest gives seals as a plain item reward. It needs no stage and **does not depend on the addon test**.
   - **Crafted:** the seal has a crafting-table recipe locked behind the path stage (M3), and the quest grants the stage (M2). **This depends on a reward claim reaching Astages**, which is Part 0 of the test plan: the addon's reward if it works, the script bridge if not.[^choices]
4. **The story goes on (convergence).** The next story quest depends on both patron quests with the requirement "one completed", so either path continues.[^contracts]
5. **The end (M7).** The last quest hands out every seal, or grants every path stage. See "The ending".

**The rule that keeps both paths whole:** no stage's goal may need an item that only one side can make. The two sides of a pair are two routes to the same kind of thing (a metal, a cloth, a medicine), or two payments for the same contract. Item 9's lock mode checks this for each pair; until then every pair is **to verify**.

# The cast

Names are suggestions; the author owns them. The two courts follow the vision's open idea of the Nether as the Unseelie lands and the End as the Veil's edge.[^vision]

| Who | Stage | Court | Wants | Offers |
|---|---|---|---|---|
| **The Merchant** | 2 | none; he sells to both | Human trinkets and the player's first goods, to trade on | Human-world components **[OUTLINE: which]** |
| **The Rootwarden**, keeper of the old wood | 3 | Seelie | Tools and frames that don't offend the trees | `twilightforest:steeleaf_ingot`, the living metal |
| **The Pale Huntsman**, master of the winter hunt | 3 | Unseelie | Arms and traps for his riders | `twilightforest:knightmetal_ingot`, later `twilightforest:arctic_fur` |
| **The Glasswright**, who reads the Veil | 3 | Seelie | Lenses by the crate, and someone who understands optics | `betterend:amber_gem`, `betterend:aurora_crystal`, the `betterend:infusion_pedestal` ritual |
| **The Ember Countess**, of the burning lands | 3 | Unseelie | Clockwork toys for a bored court | `betternether:nether_ruby`, later `twilightforest:fiery_ingot` |
| **The Dowager Apothecary**, older than both courts | 3 to 4 | neither | Medicine in bulk; she will sell to whoever pays | `betternether:agave_medicine` and `betternether:herbal_medicine` lore |
| **The Queen** | 4 | the crown | To win the war by outlasting it: medicine, rations, walls | Freedom, and the largest modules |
| **The King** | 4 | the crown | To win the war by ending it fast: weapons | Freedom, and the largest modules |

The nobles' payments are things with no source once the Twilight dimension is closed, which is what makes them worth a contract.[^uses] The enemy in the war is **[OUTLINE: who the war is against]**; nothing below depends on the answer.

# The plot, stage by stage

## Stage 1: Survival

No fae speak to the player and there is no choice. The engineer learns the realm's materials alone. **[OUTLINE: what ends stage 1 and summons the merchant.]**

## Stage 2: The Merchant

The Merchant is fascinated and offers the deal from the vision: trinkets and components from the human world, for goods he can trade to other fae.[^vision] He is the player's only contact, and through him the player first hears of the nobles, as customers of his.

- **C1, the first crate.** He can carry one kind of human-world crate on his first runs, and asks which.
- **C2, what keeps on the road.** His customers are far away. He will buy preserved food, and backs one way of making it.

The stage ends when a noble, curious about the Merchant's new goods, asks to meet their maker. **[OUTLINE: the gate for stage 3.]**

## Stage 3: The Nobility

The nobles come in rival pairs, one of each court, and each pair wants the player's one factory for themselves. The player can serve only one of each pair, and the other takes it personally. The Dowager serves herself.

- **C3, the wood or the hunt.** The Rootwarden and the Huntsman both need metal goods and each pays in their own metal.
- **C4, the glass or the ember.** The Glasswright and the Countess both pay in gems, and each gem opens a different craft.
- **C5, what a noble teaches.** Knowledge is the vision's other payment.[^vision] Two nobles each offer to teach one working.
- **C6, what the court wears.** A wedding between the courts (or its failure) needs cloth by the bale, and both sides claim the order.
- **C7, the Dowager's two recipes.** She will license one of her two medicines, not both, "so that you remain interesting to bargain with".

The stage ends, as the vision says, with the technology that sells items automatically and so opens the market.[^vision] **[OUTLINE: what that technology is.]** By now the player has a standing with each court, and the rulers have noticed.

## Stage 4: The War

The Queen and King offer what the vision promises: return to the human realm and release from every contract, once victory is certain.[^vision] They agree on the war and on nothing else.

- **C8, the season of the campaign.** The army marches in winter or burns its way through in summer. The Huntsman and the Countess, whichever the player spurned, must now be dealt with again.
- **C9, the metal from the Veil's edge.** The pack's rarest metals need a source at the edge of the realm, and two expeditions can be supplied, not both.
- **C10, the crown's own quarrel.** The last and largest module: the Queen's, or the King's.

Then the ending.

# The choice points

"Seal" says how the seal arrives (see the wiring). Item IDs are confirmed in the dumps;[^dumps] what each set's recipes are is **not designed here** and waits for the recipe rework. Every pair was marked **to verify (item 9)**; item 9's result follows the notes below.

| # | Stage | The offer | Side A | Side B | Both reach | Seal |
|---|---|---|---|---|---|---|
| C1 | 2 | The Merchant's first crate | **[OUTLINE: a human-world component set]** | **[OUTLINE: another]** | The first factory blocks | Handed out |
| C2 | 2 | Preserved goods for the road | **Drying:** the drying racks and jerky, such as `twilightforest:venison_jerky` | **Jellies:** such as `betterend:sweet_berry_jelly` | A preserved trade good for the Merchant | Handed out |
| C3 | 3 | The Rootwarden or the Huntsman | **Steeleaf:** `twilightforest:steeleaf_ingot` as payment and as a tool and frame metal | **Knightmetal:** `twilightforest:knightmetal_ingot` likewise | A noble metal for stage 3 modules | Crafted |
| C4 | 3 | The Glasswright or the Countess | **Amber:** `betterend:amber_gem` into lenses | **Ruby:** `betternether:nether_ruby` into jewel bearings for clockwork | A precision part for stage 3 modules | Crafted |
| C5 | 3 | What a noble teaches | **The infusion ritual:** `betterend:infusion_pedestal` | **Unmaking:** `twilightforest:uncrafting_table` (to be replaced: the table is disabled, 2026-11-17) | A way to make the rare inputs of stage 3 | Crafted |
| C6 | 3 | Cloth for the court | **Silk:** `betterend:silk_fiber` | **Leather:** `twilightforest:tanned_leather` | A cloth good by the bale | Handed out |
| C7 | 3 to 4 | The Dowager's licence | `betternether:agave_medicine` | `betternether:herbal_medicine` | Medicine the war will ask for | Crafted |
| C8 | 4 | The season of the campaign | **Winter:** `twilightforest:arctic_fur` gear and `twilightforest:ice_bomb` | **Fire:** `twilightforest:fiery_ingot` arms, and `twilightforest:fiery_block` as boiler heat | The army's equipment order | Crafted |
| C9 | 4 | The expedition to the Veil's edge | **Thallasium:** `betterend:thallasium_ingot` as the source of the pack's rare metals | **Terminite:** `betterend:terminite_ingot` likewise | `faetouched:starfall_iron_ingot` and `faetouched:sidhe_silver_ingot` | Handed out |
| C10 | 4 | The Queen or the King | **The Queen's module:** medicine and rations in bulk | **The King's module:** weapons in bulk | The war order that buys freedom | Crafted |

Notes on single pairs:

- **C5 needs item 9 most.** The Uncrafting Table is a known loop (gear back to materials),[^uses] so side B may break a rate-based market. If it can't be made safe, replace side B; the story only needs "a second working". **Decided (the author's call, 2026-11-17): the table is disabled entirely** (`disableUncraftingTable = true` in `twilightforest-common.toml`): no use, no loot, no recipe. So side B must be replaced.
- **C3 and C8 are linked on purpose.** The noble spurned in C3 returns in C8 as the one whose season the player may now choose. It is story only: C8 is a free choice whatever C3 was, so no path is closed by an earlier one.
- **C9's "both reach" is the strictest:** both rare metals must come out of either expedition, by different routes. If the recipe rework can't do that, C9 should pay in something else.
- **C1 is a placeholder throughout.** The human-world components are not defined anywhere yet.

**Item 9's check (2026-11-12).** The recipe graph's lock mode ran over every pair on the pack's recipes as they are today: one side's named items locked, then the other, and the question what else is lost.[^graph] The recipe sets do not exist yet, so a pass means "the materials exist and the sides are not tangled", and each pair needs the check again once its set is designed (`node tools/recipe-graph.js pairs`).

| Pair | Mark | Why |
|---|---|---|
| C2, C3, C4, C6, C8 | **materials exist on today's recipes** | Every named item can be had, and locking either side loses no pack item and nothing outside that side's own gear |
| C5 | **materials exist; passes for goals, fails for the market** | Locking either working closes no goal. But the Uncrafting Table as configured returns more than it took for 991 items (andesite alloy among them: iron nuggets from nothing) and exchanges anything inside a tag; side B should be replaced, or the table cut down to a whitelist. The table is now disabled (the author's call, 2026-11-17), so side B goes |
| C7 | **materials exist, but the sides share an input** | Both medicines are made from the same `betternether:agave_leaf`, so the sides are two recipes, not two routes |
| C9 | **failed** | `faetouched:starfall_iron_ingot` and `faetouched:sidhe_silver_ingot` cannot be made at all today (ingot and nugget make only each other). And `betterend:end_stone_smelter`, the only machine that alloys terminite, needs thallasium: side B leans on side A |
| C1, C10 | **not checkable** | Both sides are placeholders |

**Ten is a number to cut from, not to keep.** Each choice costs three quests, a seal and two recipe sets. A first build could carry C2, C3, C4 and C10 and lose nothing of the shape.

# The ending

The war order is delivered and victory is certain. The rulers keep their word: every contract is dissolved. In the story that is the unlock: **a contract's exclusivity was the patron's price, and with the contracts gone, no patron can forbid anything.** The last quest hands out every seal the player never held, or grants every path stage (M7).[^choices] Then, as the vision has it, the player asks for their freedom, is given it, and stays.[^vision]

Mechanically the last quest depends on C10's two options with "one completed", and carries one reward per seal (handed out) and one stage grant for all crafted seals. The stage grant is the part that **depends on the addon test**; the handed-out seals do not.

An optional flourish, not needed for anything: count which court the player served more often (the path stages say so) and let the closing text differ. It gates nothing.

# Options

**Whose choice it is.** As in exclusive choices:[^choices]

| Scope | For this plot | The catch |
|---|---|---|
| Per team (recommended there) | The group is "the engineer"; the nobles deal with one workshop | Requires the group to be one party from the start |
| Per player | Each friend has their own patrons, and trades across paths become part of play | With handed-out seals, friends pass seals freely, so "never both" is weak; crafted seals hold better |
| World-wide | One choice for the whole server, even across parties | One player can decide for all |

**How many seals.** One per side (20 items, clearest in EMI), or one per patron (8, less art; a patron's seal then serves every choice they appear in). Per patron is cheaper and reads better in the story; per side is simpler to reason about for item 9.

**Seals consumed or kept.** Consumed makes a path a running cost and needs a steady source (a repeatable quest, or the crafted variant); kept makes it a key. Exclusive choices asks the author the same question.[^choices]

# Recommendation

1. Adopt the cast and the pair structure; treat names and the ten offers as a first draft to edit.
2. Start with four choices (C2, C3, C4, C10): one per kind of pair, covering both seal variants.
3. Use handed-out seals wherever a choice must work before the addon test is settled.
4. Run item 9's lock mode on each pair before any recipe set is written; C5 and C9 first.

Rough cost, after the exclusive-choices prototype has passed: per choice, three quests and a convergence link, one or two seal items, and the two recipe sets, which are the real work and belong to the recipe rework.

# How it serves the pillars

1. **Two tracks:** seals sit in technical recipes only. A builder can ignore every noble; cloth, glass and gems reach her by trade or by a friend's hand.
2. **Factorio scale:** each patron wants bulk, and the war wants more. A choice changes which line the factory grows, not whether it grows.
3. **One backbone:** every set runs through Create and MMR recipes; the seal is an ingredient like any other.
4. **A living economy:** groups on different paths make different goods. Market goods still wait for item 9's loop check.[^uses]
5. **Every recipe is discoverable:** with seals as ingredients nothing is hidden; EMI shows the other path and the seal explains the lock.

# Questions for the author

1. Is the two-court split (Seelie nobles against Unseelie nobles, a crown above both) the shape you want, or should the nobles be rivals without courts?
2. Are the Queen and King at odds, as here, or one voice?
3. Who is the war against? The plot works without knowing, but the closing text doesn't.
4. How many choices should a first playthrough hold: about four, or all ten?
5. Should a spurned noble stay hostile (worse prices, a later demand), or is the lost recipe set the whole cost?
6. One seal per side, or one per patron? Consumed, or kept?
7. **This clashes with the nether-end-twilight-uses proposal**, which cuts the Uncrafting Table's reversing (`disableUncrafting = true`), while C5's side B is that table. Item 9 found that tuning cannot make the table safe for a market (`reference/research/2026-11-12-recipe-graph.md`, finding 3). One decision settles both: keep the reversing (and rework the market around it), or cut it and give C5 another side B. **Decided (the author's call, 2026-11-17): the table is disabled entirely** (`disableUncraftingTable = true` in `twilightforest-common.toml`): no use, no loot, no recipe. What replaces C5's side B is still open.

# Open questions

- Everything in exclusive choices' own list, first of all whether a reward claim can grant an Astages stage.[^choices]
- What gates each stage: [progression gating](/proposals/progression-gating.md) has no verdict, so every stage boundary above is a placeholder.[^gating]
- Whether each pair leaves every goal reachable from both sides (item 9).
- Whether the materials named are obtainable at the stage where they appear: several live in the Nether and End, whose reworking (B-013) is not settled.[^vision]
- The seal items are not registered and have no art.
- The recipes of every set: not designed here.

[^vision]: The vision: "Story", "Stages", pillar 1 and pillar 5, and the open questions on other dimensions and contracts.
[^choices]: Exclusive choices: "The mechanics the plotline may use" (M1 to M7), "Why now" for the addon caveat, "Options" and "Open questions"; test plan in `prototypes/exclusive-choices/README.md`.
[^contracts]: Contracts, "What the mods support": a convergence quest whose dependency mode is "one completed" merges the paths (from FTB Quests source, not run). The `dependency_requirement` and `min_required_dependencies` keys are in the installed FTB Quests jar's `Quest` class (read for exclusive choices, 2026-11-12).
[^uses]: New uses: "Materials into the backbone chains", "Nobles pay in what the closed dimension held", "Goods the merchant, nobles and market could ask for" and its note on known loops (oreberries, the Uncrafting Table, gear recycled to nuggets).
[^gating]: Progression gating: "What to decide" and its questions; no `verdict` key on 2026-11-12.
[^graph]: The recipe graph report, "The choice pairs (item 6)" and findings 1 and 3; pairs file `tools/recipe-graph-pairs.json`. Run on recipe data only, nothing in game.
[^dumps]: `reference/dumps/item.txt`, searched 2026-11-12 for each item ID in this concept: all present. `faetouched:starfall_iron_ingot` and `faetouched:sidhe_silver_ingot` are pack items, also named in `minecraft/kubejs/placeholders-faetouched.md` and used in `minecraft/kubejs/server_scripts/faetouched_metals.js`.
