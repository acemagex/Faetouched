---
title: "Faetouched Fixes"
summary: "Router for Faetouched Fixes (1.43.0): 59 active fixes, 8 for Immersive Portals, 1 dormant and 2 parked."
kind: router
status: active
updated: 2027-01-01
covers:
  - fixes/gradle.properties
  - fixes/src/main/java/net/faetouched/fixes/core/Fixes.java
depends_on:
  - knowledge/decisions/0017-faetouched-fixes.md
---

# Faetouched Fixes (`1.43.0`)

Pack-owned patches (`faetouched_fixes`). Policy: [ADR 0017](../../knowledge/decisions/0017-faetouched-fixes.md).

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [status.md](status.md) | reference | Every fix: its side, state and target versions |
| [architecture.md](architecture.md) | spec | `FixGate`, config & `-D` toggles, verify mode, Mixin extensions, upstream reporting |
| [runtime-and-ui.md](runtime-and-ui.md) | reference | Runtime, UI and startup |
| [item-losses.md](item-losses.md) | reference | Lost items |
| [start-races.md](start-races.md) | reference | Mods that collide, at the start or as a player joins or leaves |
| [cancelled-hits.md](cancelled-hits.md) | reference | Cancelled hits a creature remembers |
| [item-groups.md](item-groups.md) | reference | The creative tabs, built at every opening of a world |
| [worldgen-and-c2me.md](worldgen-and-c2me.md) | reference | Worldgen and previews |
| [world-preview.md](world-preview.md) | reference | World Preview's map of a seed, and the world that runs beside it |
| [liquid-reactions.md](liquid-reactions.md) | reference | Reactions beside unmade land |
| [less-memory.md](less-memory.md) | reference | 2 fixes for mods that use much memory |
| [closed-worlds.md](closed-worlds.md) | reference | 7 fixes that let a closed world leave memory; how to find a holder |
| [immersive-portals.md](immersive-portals.md) | reference | 8 fixes for Immersive Portals `6.0.7`; what stays broken |
| [flywheel-helpers.md](flywheel-helpers.md) | reference | `/flywheel_helpers` |
| [far-land-shaders.md](far-land-shaders.md) | reference | Shaders beside Distant Horizons |
| [small-players.md](small-players.md) | reference | Shaders, swimming, jumps, wings and gliders at a small size; building tools refused |
| [flight-speed.md](flight-speed.md) | reference | How fast one glides, and its settings file |
| [guide-book.md](guide-book.md) | reference | The pack's guide book |
| [development.md](development.md) | guide | Build, test, install |

## Sources

- [Archived v1](../../knowledge/archive/fixes-v1/faetouched_fixes.md).
