---
title: "Stint (Faetouched Pack Integration)"
summary: "Faetouched pack integration notes for Stint (0.29.0): tin vein sequences, block protection checks, and Cantrip broken staff hook."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/stint/gradle.properties
  - minecraft/kubejs/data/faetouched/stint/**
depends_on:
  - suite/stint/docs/index.md
---

# Stint (Pack Integration)

Stint (`stint`, package `dev.acemagex.stint`, version `0.29.0`, requiring Heddle `>= 0.35.0`) is the suite's library for in-world physical crafting and gathering sequences. System mods such as [Trellis](suite-trellis.md) depend on `dev.acemagex.stint.api`, while tiered ore mining runs purely through Faetouched datapacks on Stint's built-in step types.

> **Canonical standalone technical docs:** [suite/stint/docs/index.md](../../../suite/stint/docs/index.md) ([README](../../../suite/stint/README.md)).
> **Historical Phase 2b contract & build diary:** [archive/apis/suite-stint-legacy.md](../../archive/apis/suite-stint-legacy.md), [archive/suite-v1-mods/stint.md](../../archive/suite-v1-mods/stint.md), and deprecated [archive/apis/suite-first-vein-stint.md](../../archive/apis/suite-first-vein-stint.md).

## Canonical Documentation Map (`suite/stint/docs/`)

| Area | Canonical Docs |
|---|---|
| Core & mechanics | [architecture.md](../../../suite/stint/docs/architecture.md), [veins.md](../../../suite/stint/docs/veins.md), [carving-and-tracing.md](../../../suite/stint/docs/carving-and-tracing.md), [linking.md](../../../suite/stint/docs/linking.md), [pattern-editor.md](../../../suite/stint/docs/pattern-editor.md), [woodcutting-and-roadmap.md](../../../suite/stint/docs/woodcutting-and-roadmap.md) |
| Data formats & tests | [data-formats-targets-and-sequences.md](../../../suite/stint/docs/data-formats-targets-and-sequences.md), [data-formats-crafts.md](../../../suite/stint/docs/data-formats-crafts.md), [data-formats-veins-core.md](../../../suite/stint/docs/data-formats-veins-core.md), [data-formats-veins-order.md](../../../suite/stint/docs/data-formats-veins-order.md), [data-formats-carving-and-patterns.md](../../../suite/stint/docs/data-formats-carving-and-patterns.md), [typings.md](../../../suite/stint/docs/typings.md), [testing.md](../../../suite/stint/docs/testing.md) |

## Faetouched Pack Integration Notes

- **Reference ores (`minecraft/kubejs/data/faetouched/stint/`):** Placed naturally via [Lode](suite-lode.md) (`faetouched:tin_vein`, `faetouched:deepslate_tin_vein`) or in testing via `/vein`, yielding `faetouched:raw_tin`.
- **Current pack vein sequences:**
  - **Tier 1 (`faetouched:tin_vein`, `tier1_plain`):** Mark → yield (Richness; no Cut). **One right-click harvests the whole vein, with any hand,** until the author has played the one-flaw step of [the vein by ear](../../gameplay/professions/vein-by-ear.md#the-small-vein), and `target/vein/tin.json` names `stone_by_ear`.
  - **Tier 2 (`faetouched:deepslate_tin_vein`, `tier2_plain`):** Mark → `stint:set_props` (≥ 3 spikes, sphere layout) → `stint:chisel` (spreading dark groove with `look.cut_grain`) → `stint:hammer` (3 strikes/spike) → lit-web block-by-block `finish`.
  - **By ear, a test only (`deep_by_ear`):** the deep vein with no memory step, its spikes placed by sounding and driven as wedges, all three acts feeding Cut ([design](../../gameplay/professions/vein-by-ear.md)). An operator starts it with `/vein ear`; a right-click never does. `/vein ear tin` starts the stone vein's (`stone_by_ear`).
- **A sheet of mail, a test board (`armour/ring_board`, `armour/ring_sheet`):** `faetouched:armour_ring_board`, on which `faetouched:armour_loose_rings` are linked to a `faetouched:armour_mail_sheet` ([armour making](../../gameplay/professions/armour-making-slices.md), slice 2). Placeholders behind no recipe: `/loot give @s loot faetouched:armour_rings_kit`.
- **No memory step (the author, 2026-12-23: "The memory can can be fully deprecated and turned off."):** no target names a sequence with `stint:recall`. `tier1`, `tier2`, `tier2_traced` and `tier2_chiselled` stay only for veins already begun on them: a record plays only on the file it began on, so such a vein still asks its memory once, then is gone. `/stint reset` on it starts it on the new file instead. Deleting a file while a record names it leaves that vein unbreakable until an operator resets it, so the files go together with Stint's step.
- **Vein block protection (remaining pack checks):** Vein blocks use destroy speed `-1`, bedrock blast resistance, `#minecraft:wither_immune`, `#minecraft:dragon_immune`, and `#create:non_breakable`, and avoid `#c:ores`/`#c:stones`. Before final ore rollout, verify remaining unread pack block-removers: Twilight Forest (`crumble horn`, `smash`, `ProgressionEvents`), Bits 'n' Bobs (`chain pulley`), and Sophisticated Building's `PlaceChecker`. The largest unread item is how BetterNether's and BetterEnd's trees grow, though they don't grow where today's veins lie ([what was read](../../../reference/research/2026-12-12-vein-removers-read.md)).
- **Cantrip carving & broken staff:** a ruined stave leaves Cantrip's broken staff, through `stint:carve`'s `remains`. It burns, or crafts into 4 sticks: [From a Log to a Cast](cantrip-log-to-cast.md).
- **Retired & shelved items:** Prototype drawing trials (`suite/spike/`, `/spiketrial`–`/spiketrial3`) retired in B-201; Prospector NPC dialogue (`prototypes/stint/prospector-script-brief.md`) shelved until writing begins.
