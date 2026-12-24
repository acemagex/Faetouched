---
title: "Pollard Documentation"
summary: "Standalone technical documentation for Pollard (0.2.0): felling a Dynamic Trees tree by hand with a notch, a back cut and wedges, and the way it falls."
kind: router
status: active
updated: 2026-12-24
covers:
  - suite/pollard/gradle.properties
  - suite/pollard/build.gradle
---

# Pollard (`0.2.0`)

Felling Dynamic Trees by hand for NeoForge 1.21.1 (`pollard`, `dev.acemagex.pollard`, MIT).

A notch, a back cut and, against the lean, wedges put a tree down one of four ways, and the branches it falls on break. Ordinary chopping stays as it is. Not built: the trees drawn leaning, a recipe for the two items, and the felled log as a thing of its own.

Requires Heddle `>= 0.24`, Stint `>= 0.17` and Dynamic Trees `>= 1.7.2`.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [by-hand.md](by-hand.md) | spec | The three acts as steps of a Stint sequence, what players see, the items, the files to replace |
| [tree-and-fall.md](tree-and-fall.md) | spec | The lean, the target kind, the outcome, which branches break, the wood, commands, tests |

The design is [Felling by the Lean](../../../knowledge/gameplay/professions/felling-by-the-lean.md).
