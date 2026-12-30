---
title: Choice Matrix (C1-C10)
summary: Complete C1-C10 exclusive choice pairs, recipe-graph lock-mode check results, removed-station flags (C5/C9/C2), and 4-choice MVP cut.
kind: proposal
status: draft
updated: 2026-12-24
covers:
  - tools/recipe-graph-pairs.json
depends_on:
  - knowledge/gameplay/story/cast-and-plotline.md
relates_to:
  - knowledge/gameplay/progression/contracts-and-choices.md
  - knowledge/world/worldgen/dimensions.md
---

# Choice Matrix (`C1–C10`)

Complete pair table for the draft [Cast & Branching Plotline](cast-and-plotline.md), paired with its recipe-graph lock-mode audit (`node tools/recipe-graph.js pairs` reading `tools/recipe-graph-pairs.json`). Every named item ID below was verified present in `reference/dumps/item.txt`; none of the patron recipe sets exist yet.

## Removed-Station Status (Author Call, 2026-12-20)

Of three machines in the original F6 draft, `twilightforest:uncrafting_table` is disabled (`twilightforest-common.toml`), and `betterend:infusion_pedestal` and `betterend:end_stone_smelter` are to be, which is decided but not applied ([Dimensions](../../world/worldgen/dimensions.md)). Per the author's 2026-12-20 call, those broken choice lines are **flagged as-is without inventing replacements** — broken plotlines will be readjusted when narrative/recipe design resumes.

## All Ten Draft Choice Pairs

| # | Stage | Offer | Side A | Side B | Shared Goal ("Both Reach") | Seal Mode | Current Status |
|---|---|---|---|---|---|---|---|
| **C1** | 2 | Merchant's first crate | `[OUTLINE: human-world component set A]` | `[OUTLINE: component set B]` | First factory blocks | Handed out | Placeholder (uncheckable) |
| **C2** | 2 | Preserved goods for the road | **Drying:** drying racks / `twilightforest:venison_jerky` | **Jellies:** `betterend:sweet_berry_jelly` | Preserved trade good for the Merchant | Handed out | **Needs Stage check:** Twilight drying rack is Stage 1 hand-route only (`dimensions.md`); no Twilight deer spawn in the Overworld yet |
| **C3** | 3 | Rootwarden or Huntsman | **Steeleaf:** `twilightforest:steeleaf_ingot` | **Knightmetal:** `twilightforest:knightmetal_ingot` | Noble metal for Stage 3 modules | Crafted | Materials exist & untangled (links to **C8** story callback) |
| **C4** | 3 | Glasswright or Countess | **Amber:** `betterend:amber_gem` lenses | **Ruby:** `betternether:nether_ruby` jewel bearings | Precision part for Stage 3 modules | Crafted | Materials exist & untangled |
| **C5** | 3 | What a noble teaches | ~~`betterend:infusion_pedestal`~~ *(to be disabled, 2026-11-18)* | ~~`twilightforest:uncrafting_table`~~ *(disabled 2026-11-17)* | Rare Stage 3 working | Crafted | **BROKEN (one side disabled, the other to be)** — readjust plotline later |
| **C6** | 3 | Cloth for the court | **Silk:** `betterend:silk_fiber` | **Leather:** `twilightforest:tanned_leather` | Bulk cloth good | Handed out | Materials exist & untangled *(note: overlaps with Overworld Twilight leather & [Textiles](../textiles.md))* |
| **C7** | 3–4 | Dowager's licence | `betternether:agave_medicine` | `betternether:herbal_medicine` | War medicine supply | Crafted | **Weak split:** both recipes currently consume `betternether:agave_leaf` (two recipes, not two chains) |
| **C8** | 4 | Season of the campaign | **Winter:** `twilightforest:arctic_fur` gear & `twilightforest:ice_bomb` | **Fire:** `twilightforest:fiery_ingot` arms & `twilightforest:fiery_block` boiler heat | Army equipment order | Crafted | Materials exist & untangled (spurned C3 or C4 noble returns) |
| **C9** | 4 | Veil's-edge expedition | **Thallasium:** `betterend:thallasium_ingot` | **Terminite:** `betterend:terminite_ingot` *(formerly via `end_stone_smelter`, to be disabled)* | `faetouched:starfall_iron_ingot` & `faetouched:sidhe_silver_ingot` | Handed out | **BROKEN:** Side B's `end_stone_smelter` is to be disabled (and depended on Thallasium); neither rare pack metal has a production recipe in `faetouched_metals.js` yet |
| **C10** | 4 | Queen or King | **Queen's module:** bulk medicine & rations | **King's module:** bulk weapons | War order buying freedom | Crafted | Placeholder (uncheckable) |

## Recipe-Graph Lock-Mode Verification

Running `node tools/recipe-graph.js pairs` locks Side A's items, checks whether any pack item or shared goal becomes unreachable, and repeats for Side B. On the pre-rework recipe export (`2026-11-10`, recorded in `reference/research/2026-11-12-recipe-graph.md`):

- **Pass (untangled today):** `C2`, `C3`, `C4`, `C6`, `C8` — all named items exist and locking either side cuts no shared goal.
- **Failed / broken:**
  - `C5`: The Uncrafting Table returned net-positive materials on 991 items (including free iron nuggets from andesite alloy) and was permanently disabled (`disableUncraftingTable = true` in `twilightforest-common.toml`); `betterend:infusion_pedestal` is to be disabled as a BetterEnd station.
  - `C7`: Shared `betternether:agave_leaf` input collapses both paths onto one chain until recipes diverge.
  - `C9`: `starfall_iron_ingot` and `sidhe_silver_ingot` only convert ingot ↔ nugget (`sidhe_silver_ingot` also feeds `argetlam`) with no primary synthesis yet; `end_stone_smelter` is to be disabled.
- **Re-run requirement:** Re-run `node tools/recipe-graph.js pairs` (and update `tools/recipe-graph-pairs.json`) as each choice's actual recipe set is authored.

## Recommended 4-Choice MVP Cut

Ten pairs is an upper ceiling to trim from, not a launch requirement (each pair costs 3 quests, 1–2 seal items + art, and 2 recipe sets). A lean vertical slice of **four choices — `C2`, `C3`, `C4`, `C10`** — tests every pair type and both seal delivery modes (`handed out` and `crafted`) without losing the four-stage narrative arc.

## Sources

- Refactored from archived [branching-plotline.md](../../archive/proposals/branching-plotline.md) (`reference/research/2026-11-12-recipe-graph.md`, `tools/recipe-graph-pairs.json`, updated 2026-12-20 per author ruling on removed stations).
