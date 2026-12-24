---
title: "Hand and Hearth Documentation"
summary: "Standalone technical documentation for Hand and Hearth (0.4.0): the core that works out what went on while nobody looked, and stacks, surfaces and vessels worked by hand."
kind: router
status: active
updated: 2026-12-23
covers:
  - suite/handandhearth/gradle.properties
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/**
---

# Hand and Hearth (`0.4.0`)

Blocks worked by hand and left to go on alone: stacks, slotted surfaces, vessels and process sites that keep going while nobody is near.

**Built:** the core, its data files, the layered stack, the slotted surface and the vessel, with four placeholder blocks. **Not built:** process sites. The mod requires Heddle `>= 0.23.0` and Helve `>= 0.4.0`, loads on both sides, and adds one command.

| Page | Holds |
|---|---|
| [core.md](core.md) | What a tick does, how long stretches are jumped, the two clocks, and what happens with nobody there |
| [data-formats.md](data-formats.md) | Station and process files: every key |
| [stack.md](stack.md) | The layered stack: clicks, machines, half-worked pieces, and how to add one |
| [surface.md](surface.md) | The slotted surface: places, what is read there, pools, sending on, and how to add one |
| [vessel.md](vessel.md) | The vessel: batches, buckets, the lid, colours, and how to add one |
| [testing.md](testing.md) | The tests, the planted faults and the server rows |

## Where Things Stand

| Package | Holds |
|---|---|
| `rules` | The core: plain Java that names no game class |
| `data` | Reading, checking, sending and saving |
| `world` | Heddle's clocks and a place's readings, handed to the core |
| `host` | What every station's block does: time, saving, pools, the use key, machines, and the parts that Helve draws |
| `stack` | The layered stack and its heaps |
| `surface` | The slotted surface |
| `vessel` | The vessel, its lid and its fluid |
| `api` | What other mods and scripts may call: `Stacks` |
| `client` | The tooltip of a half-worked piece, and the colour of what is in a vessel |
| `command`, `test` | `/handandhearth`, and the server rows |
