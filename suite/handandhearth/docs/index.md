---
title: "Hand and Hearth Documentation"
summary: "Documentation of Hand and Hearth (0.10.0): what goes on while nobody looks, and stacks, surfaces, vessels and sites worked by hand, from mods or scripts."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/handandhearth/gradle.properties
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/**
---

# Hand and Hearth (`0.10.0`)

Blocks worked by hand and left to go on alone: stacks, slotted surfaces, vessels and process sites that keep going while nobody is near.

**Built:** the core, its data files, the layered stack, the slotted surface, the vessel and the process site, with six placeholder blocks; the pattern board; blocks from KubeJS scripts, what Jade and EMI show, and work that gives off a gas. The mod keeps no chunk loaded for any of it ([why](../../../knowledge/gameplay/suite-roadmap/hand-and-hearth.md)). It requires Heddle `>= 0.38.0` and Helve `>= 0.8.0`, works with KubeJS, Jade and EMI where they are, loads on both sides, and adds one command.

| Page | Holds |
|---|---|
| [core.md](core.md) | What a tick does, how long stretches are jumped, the two clocks, and what happens with nobody there |
| [data-formats.md](data-formats.md) | Station and process files: every key |
| [stack.md](stack.md) | The layered stack: clicks, machines, half-worked pieces, and how to add one |
| [surface.md](surface.md) | The slotted surface: places, what is read there, pools, sending on, the rule that finds a station, and how to add one |
| [vessel.md](vessel.md) | The vessel: batches, buckets, the lid, colours, and how to add one |
| [site.md](site.md) | The process site: handles, what grows, water, anchors, and how to add one |
| [board.md](board.md) | The pattern board: six patterns on pegs, picked for a station nearby |
| [scripts-and-viewers.md](scripts-and-viewers.md) | Stations from a KubeJS script, Jade's lines, EMI's pages, and the keys that name things |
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
| `site` | The process site: its layout, handles and water |
| `board` | The pattern board: its block, its pegs, and which station it serves |
| `page` | What a recipe viewer shows of a process, worked out from the files alone |
| `compat` | The plugins of KubeJS, Jade and EMI, each in its own folder |
| `api` | What other mods and scripts may call: `Stacks` |
| `client` | The tooltip of a half-worked piece, the colour of what is in a vessel, and the outline of the station a board serves |
| `command`, `test` | `/handandhearth`, and the server rows |
