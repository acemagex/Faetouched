---
title: "Stint Documentation"
summary: "Canonical standalone technical documentation for Stint (0.32.0), the library for in-world physical crafting and gathering stints."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/stint/gradle.properties
  - suite/stint/src/main/java/dev/acemagex/stint/api/**
---

# Stint (`0.32.0`)

Standalone NeoForge 1.21.1 library (`stint`, `dev.acemagex.stint`, network version `"8"`, requires Heddle `>= 0.35.0`, MIT). Powers both data-only stints (tiered ore veins, carving, tracing) and system mods requiring `dev.acemagex.stint.api` (such as Trellis live sessions).

## Architecture & Mechanics

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | Act-driven vs live stints, world records, multiplayer sync, world clock, held zones, public API |
| [veins.md](veins.md) | spec | Tiered ore vein mechanics: wireframe reveal, sphere spikes, chisel, hammer, lit finish |
| [carving-and-tracing.md](carving-and-tracing.md) | spec | `stint:workpiece` exact voxel collision, `stint:carve`, x-ray guides, ruin/`remains`, patterns, `stint:trace` |
| [tracing-table.md](tracing-table.md) | spec | The tracing table: a piece that lies flat, is rolled over and traced on each side, piece files, `stint:side` |
| [linking.md](linking.md) | spec | `stint:link` and the link board: a sheet of rings linked along a lit path, its settings, what a look takes, half-done sheets |
| [marks-on-a-sheet.md](marks-on-a-sheet.md) | spec | A sheet struck mark by mark, which bends as it is: the plan, a blow, dents, and the rings that are shown |
| [words-beside-the-work.md](words-beside-the-work.md) | spec | The short words a player reads beside a workpiece, and when they are gone |
| [acts-and-replay.md](acts-and-replay.md) | spec | A stint's acts recorded, and played again by a worker with the same luck and scores; the pace files and the right moment; how a step type takes part; what many cost |
| [golems.md](golems.md) | spec | Golems that make a recorded piece again, a part that ships switched off: the switch, charm, recordings, hearth, where every item is |
| [pattern-editor.md](pattern-editor.md) | guide | In-game `stint:pattern_editor` block controls and `/stint pattern` commands |
| [woodcutting-and-roadmap.md](woodcutting-and-roadmap.md) | spec | Settled woodcutting branch-break rules, companion system mods, build status, and open items |

## Data Formats, Typings & Testing

| Doc | Kind | Scope |
|---|---|---|
| [data-formats-targets-and-sequences.md](data-formats-targets-and-sequences.md) | reference | Target files, held-zone failure matrix, hard limits, and sequence files |
| [data-formats-veins-core.md](data-formats-veins-core.md) | reference | Step settings for `stint:set_props`, `stint:beat`, `stint:drive`, and `stint:recall` (deprecated) |
| [data-formats-veins-order.md](data-formats-veins-order.md) | reference | Wrapped webs, `stint:hammer`, sequence clocks, `stint:chisel` (spread/grain), and `finish` |
| [data-formats-veins-ear.md](data-formats-veins-ear.md) | reference | A vein worked by ear: `sounding` for hidden flaws, `wedge` for wedges judged by their ring, and `stint:sound`, one flaw and one blow |
| [data-formats-crafts.md](data-formats-crafts.md) | reference | A craft's inputs, names, `results`, a first step that refuses, which workpieces a target file is for, and a target's own idle time and distance |
| [data-formats-carving-and-patterns.md](data-formats-carving-and-patterns.md) | reference | Settings for `stint:carve`, `stint:trace`, `remains`, and `stint:pattern` files |
| [typings.md](typings.md) | reference | Embedded KubeJS typings (`META-INF/stint/typings/stint.d.ts`) |
| [testing.md](testing.md) | guide | JUnit tests, `stint-mutants.js`, world faults, schemas, the pack's test world, `/stint test`, what only a real game shows |
