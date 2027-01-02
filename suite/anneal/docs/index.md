---
title: "Anneal Documentation"
summary: "Standalone technical documentation for Anneal (0.3.0), smithing by colour: a bloomery, a forge hearth, an anvil, a trough, and a hot piece that keeps its heat."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/anneal/gradle.properties
  - suite/anneal/build.gradle
---

# Anneal (`0.3.0`)

Smithing by colour for NeoForge 1.21.1 (`anneal`, `dev.acemagex.anneal`, MIT). Ore becomes a raw lump in the bloomery, hammered clean on the anvil before it is a blade's blank. The piece is heated on the forge hearth, carried over in the hand, struck on the smith's anvil, plunged into the quench trough and tempered beside the hearth, and its colour says when to do each. The piece keeps its own heat and history, so a smith can stop at any moment or hand it to someone else. There is no menu screen.

Requires Heddle `>= 0.34` and Stint `>= 0.28`. Qualia is optional: with it, a finished work carries its Forging, its Temper and its Purity.

**Not to be had in survival yet:** neither the mod nor the pack has a recipe for the stations or the hammer. `/anneal setup` places them.

**Every number, model and sound is a placeholder.** The set shipped is the smallest that uses every feature: one metal (`anneal:iron`), one fire (`anneal:forge_hearth`), two baths (`anneal:water`, `anneal:oil`), two works, one after the other (`anneal:raw_lump`, `anneal:plain_blade`), one furnace (`anneal:bloomery`), one ore (`anneal:bog_iron`), two fuels that burn steadier than the rest (`anneal:charcoal`, `anneal:coal`).

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | The heat rule, the piece, the hearth, the anvil and the trough, a visit to the anvil, the plunge, how metal is lost, commands, art and sound files |
| [hearth.md](hearth.md) | spec | The forge hearth: its fire, how it uses fuel, what hands, hoppers and machines do there |
| [bloomery.md](bloomery.md) | spec | The bloomery: its flame, what each click does, fuel and machines, how a layer is lost, its art and sound files |
| [plates.md](plates.md) | spec | A sheet struck mark by mark over a stake: what each click does, turning, the `plate` key, its sound files |
| [patterns.md](patterns.md) | spec | Several things from one blank: the pattern at the anvil's foot, when it decides, the `pattern` key |
| [data-formats.md](data-formats.md) | reference | Metal, fire, bath, work, bloomery, charge and fuel files, and how to add one of each |
| [testing.md](testing.md) | guide | JUnit tests, mutants, schemas, server rows and their faults |

The design is [Smithing by Colour](../../../knowledge/gameplay/professions/smithing-by-colour.md).
