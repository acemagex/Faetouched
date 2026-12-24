---
title: "Effluvia Documentation"
summary: "Standalone technical documentation for Effluvia (0.0.1): cloud blocks, data files, the engine and the saved gas table. Nothing runs the engine yet."
kind: router
status: active
updated: 2026-12-23
covers:
  - suite/effluvia/gradle.properties
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/**
---

# Effluvia (`0.0.1`)

A gas engine: clouds that drift, settle and react, block by block, with every gas and reaction read from data files.

It requires Heddle `>= 0.20.0` and loads on both sides. It has the cloud block a pack registers for each gas, the engine that moves gas and carries out reactions, and a saved table for each chunk. It reads every gas and reaction from data files. Nothing in the game runs the engine yet.

- [Architecture](architecture.md): the cloud block, cells, wakes and the gas table, with the rules that keep saving safe under C2ME.
- [Engine](engine.md): how gas moves and reacts, its limits, what wakes it, and the recorded runs it is held to.
- [Data formats](data-formats.md): the seven kinds of file, what makes one bad, and where the pack's come from.
- [Testing](testing.md): the plain tests, the server rows, and what only a person can judge.
