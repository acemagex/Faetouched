---
title: "Pollard Documentation"
summary: "Standalone technical documentation for Pollard (0.2.0): felling a Dynamic Trees tree by hand with a notch, a back cut and wedges, and the way it falls."
kind: router
status: active
updated: 2026-12-23
covers:
  - suite/pollard/gradle.properties
  - suite/pollard/build.gradle
---

# Pollard (`0.2.0`)

Felling Dynamic Trees by hand for NeoForge 1.21.1 (`pollard`, `dev.acemagex.pollard`, MIT).

Built: the rules, a target kind, an outcome and a command. Not built: the notch, the back cut and the wedges, and any drawing of the lean. Nothing in the world starts a felling yet, so it is held out of the pack (`notInstalled` in `tools/suite.js`).

Requires Heddle `>= 0.24` and Dynamic Trees `>= 1.7.2`.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [tree-and-fall.md](tree-and-fall.md) | spec | The lean, the target kind, the outcome, which branches break, the wood, commands, tests |

The design is [Felling by the Lean](../../../knowledge/gameplay/professions/felling-by-the-lean.md).
