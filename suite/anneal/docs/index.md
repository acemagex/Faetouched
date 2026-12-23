---
title: "Anneal Documentation"
summary: "Standalone technical documentation for Anneal (0.1.0), smithing by colour: a hot piece that keeps its own heat, a forge hearth and a smith's anvil."
kind: router
status: active
updated: 2026-12-22
covers:
  - suite/anneal/gradle.properties
  - suite/anneal/build.gradle
---

# Anneal (`0.1.0`)

Smithing by colour for NeoForge 1.21.1 (`anneal`, `dev.acemagex.anneal`, MIT). A piece is heated on the forge hearth, carried over in the hand and struck on the smith's anvil, and its glow says when to strike. The piece keeps its own heat and history, so a smith can stop at any moment or hand it to someone else. There is no menu screen.

Requires Heddle `>= 0.21` and Stint `>= 0.13`. Qualia is optional: with it, a finished work carries its Forging.

**Every number, model and sound is a placeholder.** The set shipped is the smallest that uses every feature: one metal (`anneal:iron`), one fire (`anneal:forge_hearth`), one work (`anneal:plain_blade`).

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | The heat rule, the piece, the two stations, a visit to the anvil, how metal is lost, commands, art and sound files |
| [data-formats.md](data-formats.md) | reference | Metal, fire and work files, and how to add one of each |
| [testing.md](testing.md) | guide | JUnit tests, mutants, schemas, server rows and their faults |

The design is [Smithing by Colour](../../../knowledge/gameplay/professions/smithing-by-colour.md).
