---
title: "Pollard Documentation"
summary: "Standalone technical documentation for Pollard (0.4.0): felling a Dynamic Trees tree by hand, the way it falls, the log it leaves, and how good its wood is."
kind: router
status: active
updated: 2026-12-24
covers:
  - suite/pollard/gradle.properties
  - suite/pollard/build.gradle
---

# Pollard (`0.4.0`)

Felling Dynamic Trees by hand for NeoForge 1.21.1 (`pollard`, `dev.acemagex.pollard`, MIT).

A notch, a back cut and, against the lean, wedges put a tree down one of four ways, and the branches it falls on break. Ordinary chopping stays as it is. The tree leaves a log on the ground, to be limbed, cut into lengths and split into staves; a tree let down on its hinge leaves better wood. Not built: the trees drawn leaning, a recipe for the two items, and moving a log.

Requires Heddle `>= 0.24`, Stint `>= 0.23` and Dynamic Trees `>= 1.7.2`. With Qualia `>= 0.11` the wood carries its grade.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [by-hand.md](by-hand.md) | spec | The three acts as steps of a Stint sequence, what players see, the items, the files to replace |
| [felled-log.md](felled-log.md) | spec | The log a felled tree leaves: where it lies, limbing, cutting into lengths, splitting into staves, how good its wood is, chopping to pieces, its cost |
| [tree-and-fall.md](tree-and-fall.md) | spec | The lean, the target kind, the outcome, which branches break, the wood, commands, tests |

The design is [Felling by the Lean](../../../knowledge/gameplay/professions/felling-by-the-lean.md).
