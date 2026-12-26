---
title: "Stint Woodcutting Design, Companion Systems & Open Items"
summary: "Settled 4-way branch-break rule, Dynamic Trees compat/system mod split, companion system mods, 0.24.0 status, and open technical questions."
kind: spec
status: active
updated: 2026-12-22
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/api/**
depends_on:
  - suite/stint/docs/architecture.md
---
# Woodcutting Design, Companion Systems & Open Questions

Stint's core contract was validated on paper against four distinct gameplay styles: **tiered ore veins** ([veins.md](veins.md)), **carving and tracing** ([carving-and-tracing.md](carving-and-tracing.md)), **timed live-session gardening**, and **woodcutting on felled logs**. This page documents the settled woodcutting design, points to companion system mods, and tracks open technical items.

## Woodcutting on Paper

Woodcutting is not yet implemented, but its requirements fixed Heddle's **entity target kind**, **entity-local anchors**, and **entity-following sessions** (`H1`).

### Two Routes to a Haulable Log

1. **Stripping the standing tree:** A tree target kind marks a standing tree; reachable branch tips and leaf clusters become removable props (`clear_subparts`, any order). Once cleared to the data threshold, felling hands off a log entity instead of loose drops.
2. **Felling at the base & finishing on the ground (preferred route):** A felling stint at the trunk base (aimed cut + back cut) completes with a `hand_off` that spawns a **felled log entity** lying on the ground. That log entity is itself a Stint target (keyed by UUID) whose stint trims surviving branches before freeing the log to be hauled or bucked into new log targets.

### Settled Branch-Break Rule

When a tree falls along horizontal direction `d` (one of four cardinal fall directions derived from Dynamic Trees' `BranchDestructionData` and `toolDir`), surviving vs broken branches are computed once on the server before creating the log entity:

1. **Underside (fallen side, within 45 degrees of `d`):** **All branches break on landing** into sticks and leaves regardless of thickness. Nothing props the log up, so a felled log always lies flat on the ground.
2. **Top (within 45 degrees of `-d`):** Branches survive on top of the log and become props to trim.
3. **Sides (within 45 degrees of either perpendicular):** Branches survive at waist height as props to trim, **unless** a branch tip lands inside a solid block, in which case it breaks like an underside branch.

### The Mod

One mod does it, [Pollard](../../pollard/docs/index.md), which requires Dynamic Trees. Its tree target, the fall, the branch rule and felling by hand on Stint are built; the felled log is being built.

## Companion System Mods

| System | Implementation Type | Canonical Docs |
|---|---|---|
| **Ore mining (tiered veins)** | Pack data on Stint's built-in steps | [veins.md](veins.md) |
| **Gardening (live-session plots)** | Dedicated system mod (`trellis`, requires Stint & Heddle) | [Trellis Docs](../../trellis/docs/gameplay.md) (`gameplay.md`, `tiers-and-balance.md`, `architecture.md`) |
| **Carving & tracing** | Built-in Stint step types (`stint:carve`, `stint:trace`); consumers supply data & Heddle outcomes | [carving-and-tracing.md](carving-and-tracing.md) |
| **Woodcutting** | [Pollard](../../pollard/docs/index.md), being built | Above |
| **Future professions** (alchemy, textiles, blacksmithing) | Data-only unless custom Java simulation/mechanics are needed | Decided per system |

## Current Build Status (`0.24.0`)

- **Shipped & tested:** Core library, world record, multiplayer sync, world clock, sessions, zone watches, KubeJS plugin (`0.1.0`); vein mechanics `set_props`, `beat`, `drive`, `recall`, wireframe reveal outline, outer-shell sphere spikes, `stint:web`, `hammer`, `clock`, `ended_by`, `stint:chisel` with rock-darkening spread & grain, and block-by-block `finish` (`0.2.0`–`0.8.0`, `0.11.0`–`0.13.0`); `stint:carve`, `stint:trace`, `stint:workpiece` (1- and 2-block tall; placed from an item and taken back), `remains`, and `stint:pattern_editor` (`0.7.0`–`0.7.3`, `0.10.0`, `0.12.0`, `0.12.2`, `0.14.0`); a trace in one timed stroke, and an optional trace (`0.16.0`); crafts with several inputs and `results` (`0.14.0`); veins worked by ear, with `sounding` and wedges (`0.15.0`); full `stint:live_session` with party holders and world acts (`0.9.0`).
- **Built, server rows run on GitHub:** `stint:sound` (`0.18.0`), the item a workpiece was placed from read by rules (`0.19.0`) and, internal, a carving's acts recorded and replayed, the [golem proofs](acts-and-replay.md) (`0.20.0`); how a stint begins (the held stack first, a refused first step, a target file for certain workpieces: `0.21.0`); what a failed step tells the player (`0.22.0`); a carving's tool asked for [at every chip](carving-and-tracing.md#the-tool-at-every-chip-0240) (`0.24.0`).
- **Built, not seen in the game yet:** the [words beside the work](carving-and-tracing.md#words-beside-the-work-0220) (`0.22.0`).
- **Not yet built:** Entity-mounted carving (felled logs), dedicated tracing station block & `TraceView` zoomed camera/rotation layer, and woodcutting modules.

## Open Technical Questions

- **Record file scaling:** `data/stint_records.dat` writes whole when dirty; if 5,000+ active/released records ever cause noticeable save latency, introduce a region-split storage format (format `2`).
- **Carved workpiece shader & performance verification:** Workpiece meshing, `x-ray` inner guide, and `chip_outline` have been verified with shaders off; rendering under shader packs (Iris), in caves, underwater, and frame-rate profiling on heavily chipped meshes remain open client checks.
- **Exact voxel collision benchmarking:** Measure collision-test cost for heavily fragmented 4,096-cell `VoxelShape` grids on placed workpieces in dense scenes.
- **Woodcutting reads (Dynamic Trees `1.7.2`):** NeoForge `PartEntity` suitability for multi-block felled logs.
- **Station hold & score aggregation:** Confirm station-hold contract details (for crafting stations) and whether future sequences need score combiners beyond weighted means.
- **Mod-compatibility hurt filtering (live sessions):** Confirm whether third-party combat mods' AoE, thorns, or magic attacks respect entity hurt filters in live-session mods.
