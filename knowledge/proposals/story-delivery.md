---
type: Proposal
title: What carries the merchant, nobles and contracts
description: Stages 2 to 4 had no quest or NPC mod behind them when this was written (2026-11-04); FTB Quests 2101.1.38 with the AStages addon and Easy NPC 7.18.0 with the FTB Quests compat are installed now. Compares a KubeJS-only prototype, FTB Quests with Easy NPC, and a block-based board with no NPC; recommends running the prototype first.
tags: [story, npc, quests, trading]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T21:38:22Z }
sources:
  - id: modlist
    resource: ../../reference/modlist.csv
    title: Generated mod list (no quest or NPC mod on 2026-11-03; since then FTB Quests 2101.1.38, AStages FTB Quests 2.1.0, Easy NPC 7.18.0 with Core and Config UI, and EasyNPC x FTB Quests Compat 1.0.2; KubeJS, AStages, Patchouli, Numismatics and No Villager Trades enabled)
  - id: merchant
    resource: /systems/merchant.md
    title: The merchant (three NPC routes, mechanics, one-hour prototype)
  - id: contracts
    resource: /systems/contracts.md
    title: Contracts (the author's FTB Quests choice, suggested versions)
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (stages 2 to 4, open questions)
  - id: stock
    resource: /systems/stock-demand.md
    title: Stock Demand (hand-in, display, flat deliveries)
  - id: questgiver
    resource: /archive/mods-legacy/quest_giver.md
    title: Quest Giver (deprecated; removed by the author)
  - id: nvt-jar
    resource: ../../minecraft/mods/no-villager-trades-4.jar
    title: No Villager Trades 4 jar, data/sinyo.nvt/function/20t.mcfunction, read 2026-11-03
  - id: npc-research
    resource: ../../reference/research/2026-10-24-npc-research.md
    title: NPC research file (Easy NPC dependencies and compat mod, KubeJS classes, candidate systems)
  - id: draft
    resource: ../../reference/research/2026-10-24-materials-draft.md
    title: Materials draft, section 6.7 (what needs a custom Java mod; Numismatics Vendors, Stock Ticker and packager as NPC candidates)
  - id: numismatics
    resource: /archive/mods-legacy/numismatics.md
    title: Create Numismatics (Vendors; open question on buying from players)
  - id: mobile-packages
    resource: /archive/mods-legacy/create_mobile_packages.md
    title: "Create: Mobile Packages (package delivery by Robo Bee)"
---

# What to decide

What the player talks to and reads in stages 2 to 4: a KubeJS villager with a Patchouli ledger, FTB Quests with Easy NPC, or a block with no NPC. The first decision is smaller: whether to run the one-hour prototype. It needs no new mod, and its result settles most of the rest.

# Why now

When this was written (2026-11-03), `reference/modlist.csv` had no quest mod and no NPC mod, enabled or disabled, and Quest Giver was removed.[^modlist][^questgiver] So stages 2 to 4 rested on KubeJS, helped by AStages, Patchouli and Numismatics, and no script used them for this. KubeJS has no entity builder and no trade event,[^merchant] so without a new mod any NPC is a vanilla entity.

**Current state (checked 2026-11-25 in `reference/modlist.csv`):** option 2's mods are installed: [FTB Quests](/mods/ftbquests.md) 2101.1.38 (with FTB Library, FTB Teams and FTB XMod Compat), the [AStages addon](/archive/mods-legacy/astages_ftbquests.md) 2.1.0, [Easy NPC](/mods/easy_npc.md) 7.18.0 with Core and Config UI, and the [FTB Quests compat](/archive/mods-legacy/easynpc_ftbq_compat.md) 1.0.2. The pack builds its NPCs on Easy NPC as text presets: see [custom NPCs](/playbooks/custom-npcs.md). The options below are kept as written for the author.

Blocked: [the merchant](/systems/merchant.md), [contracts](/systems/contracts.md), the nobles and rulers of [the vision](/design/vision.md), and the components that [progression gating](/proposals/progression-gating.md) needs someone to hand out.

# Options

**1. KubeJS only.** The merchant's route 1: a card summons a protected villager with a KubeJS profession and written offers filtered by stage;[^merchant] a Patchouli ledger holds contract text.

- For: no new mod; his skin stays in the resource pack with the author's other art; everything is in scripts.
- Against: the vanilla trade screen (two inputs, one output, no conditions) and no dialogue;[^merchant] bulk noble orders fit it badly, and exclusive branches and contract state must be scripted (inference); EMI almost certainly won't show the trades.[^merchant]
- **No Villager Trades looks fatal as planned.** The merchant page calls this untested. The jar's function clears the offers of every `minecraft:villager` that has any, once a second,[^nvt] and a protected villager is one (inference; not run in game). Ways around, all inference: base him on a wandering trader, which the selector doesn't match, and lose the profession skin; override that function so it skips a tagged merchant; or disable the mod, which is the author's call.
- Cost: an hour for the prototype, then scripting per stage.

**2. FTB Quests, its addon and Easy NPC** (new mods when written; installed since, see Current state). This is the author's contracts choice plus the merchant's route 2.[^contracts][^merchant]

- For: native exclusive branches and a quest book for contract text; real dialogue with conditions and actions; up to 25 trades; built in game, not in scripts.
- Against: FTB Quests 2101.1.38 and the addon are installed, and whether the addon's rewards work on that version is still untested in game;[^contracts] Easy NPC updates often; its skins live in `config/easy_npc/skin/`, not the resource pack; one player trades at a time. NPCs are built as text presets ([custom NPCs](/playbooks/custom-npcs.md)), and Easy NPC's execution limits give once-per-player actions: the author saw the token button lock after use (2026-11-21). Trade limits are per offer and shared (Easy NPC's wiki). Invulnerability, per-player trade stock and EMI support are still unconfirmed.[^merchant]
- Cost: the jars are installed (FTB Quests, Library, Teams and XMod Compat, the addon, Easy NPC with its Core and Config UI, the compat mod); what remains is building the NPCs and quests.[^npc-research]

**3. No NPC: a shop board or package-delivered contracts** (inference throughout). A block lists contracts; goods arrive by hand or in Create packages. [Stock Demand](/systems/stock-demand.md) already expects a market block and a physical board, so one block could serve both.

- For: no entity problems; bulk suits packages, and the draft names the Stock Ticker and packager as candidates;[^draft] Mobile Packages can bring goods to a player.[^packages]
- Against: the author wants at least the merchant as an NPC,[^merchant] so this fits nobles and rulers at most. Whether Vendors buy from players, and whether scripts can change their trades, is open.[^numismatics] It needs block art.
- Cost: unknown until tested; likely more than option 1, since the screen is custom. KubeJS has block entity and chest menu classes, not tried here.[^npc-research]

# Recommendation

Option 1 as the prototype, first; then FTB Quests without Easy NPC for contract text. In order:

1. **Approve the prototype.** This decision comes first because it costs an hour, needs no new mod, and everything after it depends on the result.
2. **Settle the scope** in [progression gating](/proposals/progression-gating.md): one merchant, or one per caller.
3. **Choose the contract carrier.** FTB Quests on the pinned set if exclusive paths stay; if they go, a Patchouli ledger may be enough (inference).
4. **Add Easy NPC only if the villager feels shoehorned,** tested in a separate instance, as the merchant page says. (Easy NPC is installed since; how NPCs get built is in [custom NPCs](/playbooks/custom-npcs.md).)

Option 3 stays for the market, and for nobles if they don't get NPCs.

**What the prototype would prove:** a card summons a protected NPC with three trades, tagged to the caller, who leaves after a few minutes.[^merchant]

- Whether his offers survive No Villager Trades, as a villager, as a wandering trader and with the function overridden.
- Whether EMI shows the trades.
- What happens when two players call him.
- The KubeJS 7 calls for right-clicks, entity creation and stage checks.

It would not prove that he feels meaningful, which only play can show, or anything about contracts, nobles or bulk orders.

# How it serves the pillars

1. **Two tracks:** a ledger or quest book needs no machines, and [the builder track](/proposals/builder-track.md) can reach him if his trades take builder goods.
2. **Factorio scale:** stage 3's mass orders need a hand-in that scales, which argues for packages over a trade screen (inference).
3. **One backbone:** option 3 runs on Create logistics.
4. **A living economy:** the merchant and the market can share one currency, a seed in [ideas](/ideas.md).
5. **Every recipe is discoverable:** entity trades likely miss EMI on every NPC route, so mirror them in the guide or EMI info.[^merchant]

# Questions for the author

1. May a session run the prototype?
2. Why is No Villager Trades in the pack? Its concept doesn't record it; the answer decides whether to keep it.
3. Must the merchant have his own skin, or is a wandering trader's look acceptable for now?
4. Do the nobles and rulers get NPCs, or is a board enough?
5. Should contract text feel like a quest book or a ledger in the story?

[^modlist]: `reference/modlist.csv`, searched 2026-11-03 for quest, FTB, NPC and villager: the only match is No Villager Trades.
[^questgiver]: Quest Giver concept, deprecated, with its "Removed" section.
[^merchant]: The merchant: "Goal", "Options", "Mechanics to settle" and "Prototype".
[^contracts]: Contracts: "Goal" and "Versions".
[^nvt]: `20t.mcfunction` runs `data merge entity @s {Offers:{Recipes:[]}}` on `@e[type=minecraft:villager,nbt={Offers:{}}]` and reschedules itself every 20 ticks; `_load` starts it. The pack doesn't override it (searched `minecraft/kubejs` and `minecraft/datapacks`).
[^npc-research]: NPC research file: Easy NPC needs Easy NPC Core and Config UI; EasyNPC x FTB Quests Compat 1.0.2; KubeJSMenus, CustomChestMenu and BlockEntityBuilder in the KubeJS jar.
[^draft]: Materials draft, section 6.7, the row for merchant and noble NPCs.
[^packages]: Create: Mobile Packages concept, from its project page.
[^numismatics]: Create Numismatics concept, "Open questions".
