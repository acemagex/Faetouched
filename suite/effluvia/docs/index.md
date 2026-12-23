---
title: "Effluvia Documentation"
summary: "Standalone technical documentation for Effluvia (0.0.1): cloud blocks, the cell interface and the saved gas table. Nothing moves yet."
kind: router
status: active
updated: 2026-12-22
covers:
  - suite/effluvia/gradle.properties
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/**
---

# Effluvia (`0.0.1`)

A gas engine: clouds that drift, settle and react, block by block, with every gas and reaction read from data files.

It requires Heddle `>= 0.20.0` and loads on both sides. It has the cloud block a pack registers for each gas, the interface an engine reads and writes gas through, and a saved table for each chunk. There is no engine yet, so nothing moves.

- [Architecture](architecture.md): the cloud block, cells, wakes and the gas table, with the rules that keep saving safe under C2ME.
- [Testing](testing.md): the test rows, and what the validation spike found.
