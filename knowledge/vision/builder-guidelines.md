---
title: Decorative & Builder Guidelines
summary: Case-by-case decorative carving guidelines (post-deprecation of strict tracks), Create casing/copycat findings, and building-mod overlap notes.
kind: proposal
status: draft
updated: 2026-12-30
relates_to:
  - knowledge/vision/pack-vision.md
  - knowledge/gameplay/progression/stage-gating.md
---

# Decorative & Builder Guidelines

## Context & Status

The earlier proposal for a strict separate "builder track" ([archived builder-track.md](../archive/proposals/builder-track.md)) was set aside on 2026-11-10 and formally **deprecated** (the author, confirmed 2026-12-30): Faetouched does not maintain separate builder vs engineer lanes or a separate builder economy. Instead, decorative and non-technical blocks are carved out case by case during the recipe rework so players who focus on building are never hit by GregTech-style gating ([Pillar 1](pack-vision.md#design-pillars)).

## Candidate 3-Class Carve-Out Rule

When replacing mod recipes, decorative mods can be triaged into three lightweight defaults with per-block exceptions:

| Class | Test | Candidate Live Defaults |
|---|---|---|
| **Free** | No technical use; standard crafting/trading/finding | `FramedBlocks`, the seven `Macaw's` mods, `Beautify`, `Fairy Lights`, `Dramatic Doors`, `MultiBeds`, `Joy of Painting`, `Chimes` *(note: `Chipped` and `Handcrafted` were removed in the 2026-12-17 mod revamp)* |
| **Machine-gated** | Having the block without its automation makes no material sense | Create `brass_casing`; `Create Deco`'s brass blocks (settled, see below); per-block review in the rest of `Create Deco`, `Bells & Whistles`, and `Bits 'n' Bobs` |
| **Merchant-gated** | Crafted from human-world imports or realm metals only the Merchant supplies | Cold-iron or steel architectural trim, if any |

- **Mixed-content exception:** `Supplementaries` mixes purely decorative blocks (jars, sconces) with functional mechanisms (faucets, spring launchers) and requires per-item carve-outs rather than one mod-wide rule.
- **Stock Create casing & copycat baseline (verified in Create `6.0.10`):** `andesite_casing` and `copper_casing` are applied by hand to stripped logs, and Create's `copycat_step` / `copycat_panel` are stonecut from zinc ingots. Only `brass_casing` waits on heated mixing. No pack script alters these yet.

## Settled: Hammered Sheets & Brass (the author, 2026-12-23)

- **The hand hammer counts as making something by hand.** Create Diesel Generators' hammer (`createdieselgenerators:hammer`, made at a crafting table) beats iron, copper, gold and brass ingots into sheets (`createdieselgenerators:hammering`). A block that needs one of those sheets has a hand route if the rest of it does.
- **`Create Deco`'s brass blocks may stay behind a machine,** because brass itself needs a mixer. This covers its placards, which are made of brass sheets, and the brass doors that Create and `Dramatic Doors` make of the same metal: 41 blocks.
- **`node tools/pillar-check.js` holds both:** the hammer as a hand type, the brass blocks as exceptions.
- **27 building blocks still have no hand route:** 15 of zinc, andesite alloy and industrial iron (sheet metal and lamps), 6 coin stacks, 3 chip wood blocks and 3 train doors. Their routes belong to the later task on progression and recipes.

## Open Building-Mod Overlaps (Author Review)

Two overlapping building-tool / disguise pairs remain enabled in `reference/modlist.csv` and are flagged for future pruning or role assignment:

1. **Building tools:** `Effortless Building` (`effortlessbuilding` `4.2`) and `Sophisticated Building` (renamed/replaced on 2026-12-17 as `effortlessbuildingexpanded` `7.1.0`) are both enabled with overlapping mirrors, arrays, and build modes.
2. **Disguise blocks:** `FramedBlocks` (`10.6.3`, ~236 blocks, starts from planks/sticks + iron Framing Saw), `Create: Copycats+` (`3.0.11`, ~46 blocks, zinc stonecutting with per-shape feature toggles), and Create's own two copycats cover the same job. **Athena stays with `FramedBlocks`:** no mod requires it, so a clean-up would take it out, but it gives the framed blocks their connected textures (the author, 2026-11-20).

## Open Questions

- Is *"free unless material sense requires a machine"* the right default across all decorative mods?
- Should decorative blocks ever be gated behind Merchant imports, or stay completely independent of story progression?
- Can builders sell their goods at a flat price? Handmade goods can't hold the market's ratchet, so it waits for the economy design (issue 6).
- May the Merchant also buy what a builder makes (clocks, chimes, paintings, cloth)? The author set aside how building meets the story (2026-10-24).
- Which building tool stays (`effortlessbuilding` vs `effortlessbuildingexpanded`), and does `Create: Copycats+` earn its place beside `FramedBlocks`?

## Sources

- Set-aside original proposal: [builder-track.md](../archive/proposals/builder-track.md) (Create `6.0.10`, FramedBlocks `10.6.3`, Copycats+ `3.0.11` jar checks; updated against 2026-12-17 mod revamp and 2026-12-20 author ruling).
