---
type: Scripting API
title: Stint (Suite Library)
summary: Present-tense index and Faetouched pack notes for Stint (0.13.0), the suite's stint library, linking its canonical modular docs under suite/stint/docs/.
tags: [java, stint, mining, architecture]
mods: { create: "6.0.10", dynamictrees: "1.7.2", photon: "2.2.13", geckolib: "4.9.6" }
status: active
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T03:11:55Z }
files: [../../suite/stint/README.md, ../../suite/stint/docs/architecture.md, ../../suite/stint/docs/veins.md, ../../suite/stint/docs/carving-and-tracing.md, ../../suite/stint/docs/woodcutting-and-roadmap.md]
---

# Stint

Stint (`stint`, package `dev.acemagex.stint`, version `0.13.0`, requiring Heddle `>= 0.20.0`) is the systems suite's library for in-world physical crafting and gathering sequences (**stints**). System mods such as [Trellis](/apis/suite-garden.md) and future woodcutting modules depend on `dev.acemagex.stint.api`, while tiered ore mining is implemented purely through Faetouched datapack files on Stint's built-in step types.

> **Canonical technical documentation lives beside the code** in [suite/stint/README.md](../../suite/stint/README.md) and `suite/stint/docs/`.
> **Historical Phase 2b paper contract, full author transcripts (C1–C22, Q90–Q119, Q130–Q133), and build segments:** preserved verbatim in [archive/apis/suite-stint-legacy.md](/archive/apis/suite-stint-legacy.md).

## Canonical Documentation Map (`suite/stint/docs/`)

| Area | Canonical Doc | Scope |
|---|---|---|
| Core architecture & API | [architecture.md](../../suite/stint/docs/architecture.md) | Act-driven vs live stints, target kinds, sequences, builder's floor, `stint_records.dat`, sync, world clock, sessions, input claims, zone disturbance, props, yields/remains, public library API & Rule 2 boundary |
| Tiered ore veins | [veins.md](../../suite/stint/docs/veins.md) | Outer-shell vs enclosed pockets, wireframe reveal outline, face recall, sphere spikes, `stint:chisel` with spread & grain, manual hammering, lit-web progressive `finish`, higher-tier clocks, vein block protection |
| Carving, patterns & tracing | [carving-and-tracing.md](../../suite/stint/docs/carving-and-tracing.md) | `stint:workpiece` (`16^3` & `16x32x16` exact collision), `stint:carve` cube/plane chips & drag rule, x-ray guide & 3 outline modes, no-warning instant ruin + `remains`, pattern files & editor, `stint:trace` & planned tracing station |
| Woodcutting & roadmap | [woodcutting-and-roadmap.md](../../suite/stint/docs/woodcutting-and-roadmap.md) | Settled 4-way branch-break rule (underside breaks, no propping), Dynamic Trees compat/system mod split, companion system mods (linking Trellis), build status & open technical questions |
| Data formats, editor & tests | [data-formats.md](../../suite/stint/docs/data-formats.md), [pattern-editor.md](../../suite/stint/docs/pattern-editor.md), [testing.md](../../suite/stint/docs/testing.md), [author-checks.md](../../suite/stint/docs/author-checks.md), [typings.md](../../suite/stint/docs/typings.md) | Datapack JSON schemas (`data/<ns>/stint/`), pattern editor controls, JUnit & world-fault suites, playtest checks, KubeJS typings |

## Faetouched Pack Integration Notes

- **Testing & reference ores:** Pack vein definitions live under `minecraft/kubejs/data/faetouched/stint/`. Reference veins use `faetouched:tin_ore` and `faetouched:deepslate_tin_ore` yielding `faetouched:raw_tin` (placed for testing via the pack's `/vein` command).
- **Current pack vein sequences:**
  - **Tier 1 (`faetouched:tin_ore`):** Mark (wireframe outline) → `stint:recall` on outer-shell faces → yield (`faetouched:vein_memory` working quale + Richness; no Cut).
  - **Tier 2 (`faetouched:deepslate_tin_ore`, `tier2_chiselled`):** Mark → `stint:recall` on faces → `stint:set_props` (at least 3 spikes, sphere layout) → `stint:chisel` (web with `spread` and `look.cut_grain`) → `stint:hammer` (3 manual strikes per spike) → lit-web block-by-block `finish`. Cut scores from spikes + web work; legacy `tier2.json` remains only for already-active veins.
- **Vein block protection (pack checks still open):** Vein blocks use destroy speed `-1`, bedrock blast resistance, `#minecraft:wither_immune`, `#minecraft:dragon_immune`, and `#create:non_breakable`, and avoid `#c:ores` / `#c:stones` (blocking Mowzie's geomancy). Before final ore rollout, verify remaining unread pack removers: Twilight Forest (`crumble horn`, `smash`, `ProgressionEvents`), Bits 'n' Bobs (`chain pulley`), Mowzie's Mobs block swappers on KubeJS blocks, and Sophisticated Building's `PlaceChecker`.
- **Cantrip carving & broken staff hook:** Cantrip owns the `broken_staff` item granted via `stint:carve`'s `remains` on ruin; Faetouched wires its furnace fuel value ("kindling") and its `faetouched:` crafting recipe turning one broken staff into 4 sticks.
- **Retired & shelved items:**
  - Prototype drawing trials (`suite/spike/`, `/spiketrial`–`/spiketrial3`) were retired in B-201; see `prototypes/stint/`.
  - [The first vein stint](/apis/suite-first-vein-stint.md) is deprecated (superseded by tiered veins above).
  - The Prospector NPC dialogue script (`prototypes/stint/prospector-script-brief.md`) is shelved per author direction until writing begins.
