---
title: Merchant & Story Delivery
summary: Stage 2 Merchant's dual buy/sell role, settled Easy NPC + FTB Quests delivery stack, Stage 3-4 bulk contract board option, and No Villager Trades notes.
kind: proposal
status: draft
updated: 2026-12-20
covers:
  - minecraft/config/easy_npc/dialog_options.cfg
  - minecraft/config/easy_npc/security.cfg
  - minecraft/kubejs/data/faetouched/easy_npc/preset/**
relates_to:
  - knowledge/vision/pack-vision.md
  - knowledge/gameplay/story/cast-and-plotline.md
  - knowledge/gameplay/progression/stage-mechanics-reference.md
  - knowledge/guides/custom-npcs/index.md
---

# Merchant & Story Delivery

> **Implementation status:** The NPC and quest mods are installed and Easy NPC text presets work in game (`example_greeter.npc.snbt`, tested 2026-11-21; see [Custom NPCs Playbook](../../guides/custom-npcs/index.md)). Zero Merchant, Noble, or Ruler NPCs or FTB Quests chapters are authored yet.

## The Merchant's Role (Stage 2)

Settled by the author (2026-10-24 & 2026-12-20): the fae Merchant is the player's first contact in Stage 2 and must feel meaningful as an actual NPC rather than a shoehorned menu. He serves **both directions of trade**:

1. **Purchasing from the player:** Buys engineered goods and local products the player makes to resell to curious fae across the realm.
2. **Selling human-world items:** Ferries trinkets, components, and other human-world items across the Veil and offers them for purchase by the player (introducing multi-step chains and the earliest factory blocks).

## NPC & Contract Stack

**Settled by the author:** the pack's NPCs are Easy NPC text presets (2026-11-21), and contracts are FTB Quests quests (2026-10-24). **Open:** whether the Merchant himself is one of them. A creature of our own takes the part if an Easy NPC feels shoehorned for him.

Earlier v1 proposals ([archived merchant.md](../../archive/wave3-v1-systems/merchant.md), [archived story-delivery.md](../../archive/proposals/story-delivery.md)) predated the NPC/quest mod additions and pitched a KubeJS vanilla-villager prototype and Numismatics Vendors (Numismatics was removed 2026-12-17). The active pack stack is now:

- **Talking NPCs:** **Easy NPC** (`7.22.2` + `easy_npc_bundle`, `easy_npc_config_ui`) paired with **Easy Model Entities** (`2.7.0`) and **EasyNPC × FTB Quests Compat** (`1.0.2`), authored as version-controlled `.npc.snbt` text presets under `minecraft/kubejs/data/faetouched/easy_npc/preset/` ([Custom NPCs Playbook](../../guides/custom-npcs/index.md)). All `easy_npc:*` entities are already spared from spell collateral damage via `minecraft/kubejs/data/cantrip/tags/entity_type/spared.json`.
  - Seen in the game (2026-11-21): dialogue, and its once-per-player lock (`EXECUTION_LIMIT`). Read, never tried: other conditions (`PLAYER_TAG`, `SCOREBOARD`), up to 25 trades with restock, command and trade actions, and quest-linked dialog tasks/rules.
  - Known Easy NPC caveats: skins live in `minecraft/config/easy_npc/skin/` (tracked in git) rather than the resource pack; one player trades at a time; trade stock limits are per-offer and shared per entity; invulnerability against Create contraptions and EMI trade display remain unconfirmed.
- **Contracts & story text:** **FTB Quests** (`2101.1.41`, native `M1` exclusive branches) optionally paired with a Patchouli ledger if in-world book tone is preferred alongside quests.
- **Custom EntityJS fallback:** Only if an NPC needs custom non-humanoid behavior beyond Easy NPC + Easy Model Entities ([Custom Mob Engineering](../../world/creatures/custom-mob-engineering.md)). AI-chat NPC mods remain explicitly ruled out.

### Stage 3–4 Bulk Delivery Option (Contract Board & Create Packages)

For Stage 3 nobles and Stage 4 war orders where mass-produced bulk quantities outgrow a trade GUI:

- A physical **contract board / hand-in block** paired with Create logistics — delivering bulk orders via **Create packages** and `Create: Mobile Packages` (`0.7.8`, Robo Bee package delivery) — fits Pillar 2 (Factorio scale) and Pillar 3 (Create backbone).
- Keeps the Merchant as a physical NPC while letting nobles/rulers use either physical Easy NPCs, a bulk contract board, or both.

## Mechanics to Settle for the Merchant

- **Calling:** Calling card item, ringing a bell, a shrine block, or wandering-trader-style scheduled visits.
- **Dismissing:** Auto-despawn timer or reusing the calling card — summoning on demand avoids keeping chunks loaded.
- **Multiplayer stock:** Because Easy NPC trade limits are shared per entity, per-player trade stock (if chosen) requires summoning one Merchant instance tagged per caller and gating offers by that player's stages.
- **Protection:** `Invulnerable:1b` with no AI; Create contraption interaction remains unchecked.
- **EMI discoverability (Pillar 5):** EMI trade plugins read vanilla villager trade tables and will almost certainly miss Easy NPC trades — mirror Merchant trades in EMI info lines (`AddInformationKubeEvent`) or an in-game guide book.

## `No Villager Trades` Jar Forensics

`mr_no_villagertrades` (`no-villager-trades-4.jar`, enabled) runs `data/sinyo.nvt/function/20t.mcfunction` every 20 ticks:

```mcfunction
data merge entity @s {Offers:{Recipes:[]}}
```

targeted at `@e[type=minecraft:villager,nbt={Offers:{}}]`. Because it targets `minecraft:villager` strictly, **Easy NPC entities are completely unaffected**. (Why `No Villager Trades` is installed in the pack is still unrecorded — worth confirming during future mod pruning.)

## Open Questions

1. Should the Merchant be a visiting summoned NPC, a fixed shrine/shop, or both?
2. Do the Stage 3 nobles and Stage 4 rulers also get Easy NPCs, or are bulk contracts delivered via a board/Create package hand-in?
3. Should contract text feel like an FTB Quests book, a Patchouli ledger, or both?
4. Per-player vs shared trade stock and progress (tied to [Stage Gating](../progression/stage-gating.md#unified-open-progression-decisions-unsettled)).
5. Why is `No Villager Trades` installed, and should it stay?

## Sources

- Merged from archived [merchant.md](../../archive/wave3-v1-systems/merchant.md) and [story-delivery.md](../../archive/proposals/story-delivery.md); updated for Easy NPC `7.22.2`, Easy Model Entities `2.7.0`, FTB Quests `2101.1.41`, and the 2026-12-20 dual buy/sell Merchant ruling.
