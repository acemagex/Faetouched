---
title: "Rote Documentation"
summary: "Technical documentation for Rote (0.1.0): a charm that remembers a finished piece, a recording of it, a hearth, and a golem that makes it again."
kind: router
status: active
updated: 2026-12-30
covers:
  - suite/rote/gradle.properties
  - suite/rote/build.gradle
---

# Rote (`0.1.0`)

Golems that make a recorded piece again for NeoForge 1.21.1 (`rote`, `dev.acemagex.rote`, MIT). The name is a working name.

A player makes one good piece while wearing a charm and keeps it as a recording. A golem woken by a burning hearth takes the parts out of the chest beside it and makes the piece again, act for act, as fast and as well. Not built: recipes, final looks and sounds, more than one station, crafts that need a tool in the hand.

Requires Heddle `>= 0.32` and Stint `>= 0.25`. With Curios the charm can be worn.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [golem.md](golem.md) | spec | The items, the hearth, what a golem does each second, where every item is, what it says, limits, files to replace |
| [testing.md](testing.md) | spec | Server rows, planted faults, plain tests, the client scene |

The design is [Golems That Repeat a Stint](../../../knowledge/gameplay/professions/golems.md).
