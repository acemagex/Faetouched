---
title: Backbone Chains & Material Catalogue
summary: Cold-iron folklore spine, 7-step tool ladder, 8 Factorio backbone chains, 184-entry catalogue summary, dropped Ore Growth note, and open rework questions.
kind: proposal
status: draft
updated: 2026-12-30
covers:
  - reference/research/2026-10-24-materials-draft.md
relates_to:
  - knowledge/gameplay/materials/metals-and-ores.md
  - knowledge/world/worldgen/dimensions.md
  - knowledge/gameplay/suite-roadmap/haft-and-helm.md
  - knowledge/technical/scripting/create-and-mod-hooks.md
---

# Backbone Chains & Material Catalogue

Long-term design draft (`B-014`, full 184-entry table in `reference/research/2026-10-24-materials-draft.md`) shaping how metals, organics, chemicals, and cross-dimension drops interlock across Faetouched's four stages.

## The Cold-Iron Spine

Folklore holds that cold iron burns and wards the fae. Faetouched builds its material world around that divide:

- **Realm-born materials:** Native to Faerie — peat, soft bog iron (tolerated by the fae), bronze, silver, crystals, herbs, and native gases.
- **Human-born materials:** True cold iron and steel, springs, rubber, coal, oil, salt, magnets, print, and optical lenses — explaining why the realm lacks steel, why the Merchant trades human-world components, why nobles crave clockwork, why the Stage 4 war turns on human-forged weapons, and why fae medicine treats iron sickness.
- **Mixed materials:** Orichalcum, clockwork assemblies, and Stage 4 war goods combining realm magic with human engineering.

### Proposed 7-Step Tool Ladder

Keeps survival tools simple (Pillar 1 anti-GregTech rule) while tying higher equipment into factory metals and [Haft and Helm](../suite-roadmap/haft-and-helm.md) assembly (not built yet):

1. Wood / Flint / Stone
2. **Bog Iron** (vanilla iron tier renamed; `3` nodules for a pickaxe)
3. Gold
4. Optional **Bronze** tier
5. **Steel** (factory-produced, never mandatory just to survive)
6. Diamond
7. **Adamant** (vanilla netherite tier renamed)

## Eight Backbone Chains & 184-Entry Catalogue

The draft organizes **184 catalogued entries** (~`70` reusing or renaming existing items, ~`114` new across 12 categories: `FE`, `NF`, `MN`, `PL`, `CR`, `ES`, `FU`, `IM`, `CP`, `FI`, `TR`, `WM`; optional trinkets and stretch metals are first to trim) into **eight interlocking Factorio-style production lines** suggesting ~13 factory modules (9 arriving in Stage 3):

1. **The Bloom Road:** Bog iron → steel → adamant. Cold iron is no step of it: that comes from the human world, through the Merchant.
2. **Bronze, Orichalcum & Bell Metal:** Non-ferrous alloys and resonance metals.
3. **Peat to Petrol:** Coal-less fuel ladder and industrial chemistry.
4. **The Scryer's Glass:** Glass, crystal, and precision optics/lenses.
5. **The Movement:** Clockwork parts (re-gating Create's Precision Mechanism).
6. **Dian Cecht's Well:** Herbs, tinctures, and bulk war medicine.
7. **Flax to Folio:** Cloth ([Textiles](../textiles.md)), rubber, and printing.
8. **The Muster:** Stage 4 war goods consuming outputs from all seven upstream chains.

- **Cross-dimension materials (author, confirmed 2026-12-30):** BetterNether, BetterEnd, and Twilight Forest materials stay open for these chains (for example, `twilightforest:ironwood_ingot` alongside bog iron, `betternether:cincinnasite_ingot` as orichalcum, `betterend:amber_gem` / `thallasium` / `terminite` / `aeternium`); see [Dimensions](../../world/worldgen/dimensions.md).

## Renewable Ore Supply & Heating Tiers

- **Third-party `Ore Growth` mod DROPPED (author, confirmed 2026-12-30):** `oregrowth` was never installed and is formally dropped from pack plans; Faetouched will build its own custom ore-growth system if needed alongside [Lode](../../technical/suite-bridges/suite-lode.md), [Stint](../../technical/suite-bridges/suite-stint.md), [AgriCraft](../../technical/mods/content-and-qol/agricraft.md), and [Trellis](../../technical/suite-bridges/suite-trellis.md).
- **Create Ore Excavation (COE):** Default veins are removed (`faetouched_ore_excavation.js`); custom biome-tagged COE veins remain planned as infinite bulk supply, **ordinary-grade** at first ([upgrades may lift that](../professions/reusable-patterns.md#machines-and-handwork-settled)), for Stages 3–4 contrasting with finite, **Qualia-graded** hand-mined Lode veins ([Enchanting & Mining](../enchanting-and-mining.md)).
- **Heat tiers by stage (`Create Heat JS` `0.0.6`):** Installed (not yet scripted) to provide stage-unlocked custom heat sources before the Nether.

## Planned Scope & Open Questions

- **Full rework estimate (pre-Suite):** Beyond live `B-017`, full catalogue scope involves vanilla item renames (language files), Create re-gating, unified tags, and ~125 item + 22 tool/armor + up to 16 fluid art assets. Deferred ideas kept on hold: **fairy gold** that rots into leaves after a timer, and an **assay** mechanic.
- **Open questions:**
  1. **Steel's story unlock:** Merchant-only import, bought manual, or noble teaching (starts as a plain blast-furnace recipe regardless). In the long run steel follows real life, since the character, an engineer, knows how it is made.
  2. **Rowan tree:** No installed mod adds one; cheapest route is a Dynamic Trees JSON species + KubeJS rowan berry crop.
  3. **Bell bronze & pewter alloy ratios:** `B-017` adjusted them (`3 bronze + 1 tin`; `3 tin + 1 antimony`) to prevent mixed-basin collisions — keep or restore original ratios (`2 copper + 1 tin`; `9 tin + 1 antimony`)?
  4. **Remaining coal & iron leaks in the Overworld:** Deep noise ore veins (iron/copper, kept by author choice so far), and chest loot — decide which to strip and when.
  5. **Bog Ore fate:** Keep custom shovel-mined Bog Ore blocks, replace with a future custom ore-growth system, or switch to vanilla iron ore in bogs?
  6. Remaining open questions in `reference/research/2026-10-24-materials-draft.md` §8.

## Sources

- Refactored from archived [materials.md](../../archive/wave3-v1-systems/materials.md) and `reference/research/2026-10-24-materials-draft.md` (updated 2026-12-20 per author ruling dropping third-party `Ore Growth`).
