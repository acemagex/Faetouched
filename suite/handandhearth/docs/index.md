---
title: "Hand and Hearth Documentation"
summary: "Standalone technical documentation for Hand and Hearth (0.1.0): the core that works out what went on at a station while nobody looked. No blocks yet."
kind: router
status: active
updated: 2026-12-23
covers:
  - suite/handandhearth/gradle.properties
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/**
---

# Hand and Hearth (`0.1.0`)

Blocks worked by hand and left to go on alone: stacks, slotted surfaces, vessels and process sites that keep going while nobody is near.

**Built:** the core and its data files. **Not built:** any block. The mod requires Heddle `>= 0.23.0`, loads on both sides, and adds one command.

| Page | Holds |
|---|---|
| [core.md](core.md) | What a tick does, how long stretches are jumped, the two clocks, and what happens with nobody there |
| [data-formats.md](data-formats.md) | Station and process files: every key |
| [testing.md](testing.md) | The tests, the planted faults and the server rows |

## Where Things Stand

| Package | Holds |
|---|---|
| `rules` | The core: plain Java that names no game class |
| `data` | Reading, checking, sending and saving |
| `world` | Heddle's clocks and a place's readings, handed to the core |
| `command`, `test` | `/handandhearth list`, and the server rows |
