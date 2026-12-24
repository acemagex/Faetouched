---
title: "Effluvia Values of Gas"
summary: "How gas carries Qualia's values cell by cell: moving, mixing, reacting, tanks, saving, and what holds without Qualia."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/compat/qualia/**
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/engine/Grading.java
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/world/StackGrading.java
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/world/GradeTable.java
relates_to:
  - suite/effluvia/docs/architecture.md
  - suite/qualia/docs/gases.md
---

# Effluvia: Values of Gas

With [Qualia](../../qualia/docs/gases.md) installed, the gas of each cell can carry values, such as a purity. A pack makes one with a quale file that lists the carrier `gas`, and `fluid` too if it is to survive in tanks.

## In the World

A cell carries one object, its **grade**; none is plain gas. A grade never changes, so what moves only hands it on.

| What happens | The grade |
|---|---|
| Gas moves, or part of it does | Goes with it; what stays behind keeps it |
| Two gases pass each other | Each keeps its own |
| Gas joins gas of the same kind | One grade of both, by amount as each quale's combine rule says; plain gas counts with the quale's default |
| A reaction makes gas | The new gas has the grade of the gas used up for it: of both gases, by amount, where the partner loses some too |
| A reaction turns a whole cell into another gas | The gas keeps its grade |
| A reaction the world refuses | The gas given back has the grade it had |
| Gas settles, or its cloud is taken away or replaced | Gone |

`GasLevel` keeps the grades beside the cells. Moves write through `join` (gas comes in), `write` (gas goes, or changes) or `swap`, which look after the grade, and only once the world has accepted the write. `GasLevel.settle` and the results in `Reactions` see to it themselves. A new way to write gas must do one or the other.

Two rare losses are accepted. A player puts a block into a cloud and another mod forbids it: the cloud comes back plain. A block of another mod, told of an engine write, replaces a different cloud: that cell's grade stays until the engine writes the cell, and a cloud put there meanwhile takes it.

## In and Out

- **Heddle's medium:** gas that is put in takes the values its stack shows, and a cell reads as a stack that shows its own.
- **The collector** draws each layer with its grade. Its tank mixes gas of different values through Heddle's mergers and keeps the fraction the stack cannot show, saved with it. What a merger refuses does not go in. A stack that a pipe takes out shows whole values only.
- **Scripts** (`EffluviaApi.add`) put in plain gas.

## Saving

The grades are in the chunk's [gas table](architecture.md#the-gas-table), at rest or not: `grades` holds the graded `cells`, a `list` of the grades among them, and `which` of the list each cell has. On load, a listed cell without a cloud is passed over. Grades that cannot be read are logged and left out, and the cells that wait are kept.

## Without Qualia

The engine knows only `Grading` (how two become one) and the service `StackGrading` (saving and tanks). `Gradings` loads `compat/qualia/QualiaGrading` by the name in `META-INF/effluvia/common-hooks.properties`, only where Qualia is installed. Without it all gas is plain. Values that a chunk was saved with stay as they were written while their gas lies still or moves whole, and are lost where it mixes.
