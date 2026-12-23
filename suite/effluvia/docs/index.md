---
title: "Effluvia Documentation"
summary: "Standalone technical documentation for Effluvia (0.0.1): cloud blocks, the engine core and the saved gas table. Nothing runs the engine in the game yet."
kind: router
status: active
updated: 2026-12-22
covers:
  - suite/effluvia/gradle.properties
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/**
---

# Effluvia (`0.0.1`)

A gas engine: clouds that drift, settle and react, block by block, with every gas and reaction read from data files.

It requires Heddle `>= 0.20.0` and loads on both sides. It has the cloud block a pack registers for each gas, the engine that moves gas, and a saved table for each chunk. Nothing in the game runs the engine yet, and it has no reactions.

- [Architecture](architecture.md): the cloud block, cells, wakes and the gas table, with the rules that keep saving safe under C2ME.
- [Engine](engine.md): how gas moves, its limits, what wakes it, and the recorded runs it is held to.
- [Testing](testing.md): the plain tests, the server rows, and what only a person can judge.
