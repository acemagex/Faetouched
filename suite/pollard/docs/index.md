---
title: "Pollard Documentation"
summary: "Technical documentation for Pollard (0.7.1): Dynamic Trees that lean and are felled by hand, the way they fall, the log left, and how good its wood is."
kind: router
status: active
updated: 2026-12-25
covers:
  - suite/pollard/gradle.properties
  - suite/pollard/build.gradle
---

# Pollard (`0.7.1`)

Felling Dynamic Trees by hand for NeoForge 1.21.1 (`pollard`, `dev.acemagex.pollard`, MIT).

Every tree leans a little, is drawn so, and is clicked where it is seen. A notch, a back cut and, against the lean, wedges put a tree down one of four ways, and the branches it falls on break. Ordinary chopping stays as it is. The tree leaves a log on the ground, to be limbed, cut into lengths, carried or dragged away and split into staves; a tree let down on its hinge leaves better wood. Not built: a recipe for the two items.

Requires Heddle `>= 0.24`, Stint `>= 0.23` and Dynamic Trees `>= 1.7.2`. With Qualia `>= 0.11` the wood carries its grade, and Jade's tooltip goes by where a leaning tree is seen.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [by-hand.md](by-hand.md) | spec | The three acts as steps of a Stint sequence, what players see, the items, the files to replace |
| [carrying.md](carrying.md) | spec | Moving a trimmed log by hand, on the shoulder or by one end, why none is lost or doubled, the numbers |
| [felled-log.md](felled-log.md) | spec | The log a felled tree leaves: where it lies, limbing, cutting into lengths, splitting into staves, how good its wood is, chopping to pieces, its cost |
| [leaning.md](leaning.md) | spec | Trees drawn as they lean: how far each part goes, which block belongs to which tree, what the crosshair finds, what stays upright, the switch, what is not drawn right |
| [tree-and-fall.md](tree-and-fall.md) | spec | The lean, the target kind, the outcome, which branches break, the wood, commands, tests |

The design is [Felling by the Lean](../../../knowledge/gameplay/professions/felling-by-the-lean.md).
