---
title: "Effluvia in Jade and EMI"
summary: "Jade's lines on gas and collectors, EMI's pages on gases and reactions, and how a client gets the server's data files."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/compat/jade/**
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/compat/emi/**
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/guide/**
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/world/SharedData.java
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/data/FileText.java
relates_to:
  - suite/effluvia/docs/data-formats.md
  - suite/effluvia/docs/gear.md
  - suite/heddle/docs/sync.md
---

# Effluvia: Jade and EMI

Both are optional. Each finds its plugin by an annotation, so no class of `compat/jade/` or `compat/emi/` is loaded without its mod.

## Jade

| Line | On | Switch in Jade's settings |
|---|---|---|
| "In front: Steam (4 of 8 layers)": the first gas between the eye and what it looks at | Every block and entity | `effluvia:gas_in_front` |
| "Lets through Steam": what the filter in it is for | A collector | `effluvia:collector_filter` |

Jade shows the collector's tank by itself. A cloud has no shape, so it is never what a player looks at. **Gas with nothing behind it in reach shows no line:** Jade, with its fluids setting on "Any" as in this pack, asks no plugin then. The [values](values.md) of a cloud are not shown.

## EMI

Every page is made from the [data files](data-formats.md), so a changed file changes its page and a new one needs no work.

- **A reaction** has a page in its own category: the gas, the neighbours it may meet, and what it makes, in the amounts of one firing (a layer is 125 mB). The lines below say the rest: chance, place, weather, light, blasts, how little of each gas is enough, and what happens to the neighbour. A neighbour with no item, such as fire, is only in the lines. A slot that turns through gases and blocks shows no amount, so the line has it.
- **A gas** has an information page: how it moves, what it settles into, what it does to who stands in it, and the masks, detectors, sensors and collector blocks that know it.

`guide/` decides what a page says, on ids alone, so a plain test makes every page for the pack's files. `compat/emi/client/` puts it in slots. A reaction is no step of EMI's recipe tree.

Only gases that Effluvia runs have pages, and reactions that name no other. Beside a script that registers its own clouds it runs none, and EMI shows nothing of it.

## The Data on a Client

Data files are the server's alone. `SharedData` sends those the server took, as one text, through [Heddle's sync](../../heddle/docs/sync.md) (`effluvia:data`), and the client reads them with the same `DefinitionReader`. So there is no second form to keep in step with the files. The client then keeps the gases that Effluvia runs, by the same test as the server (`GasService.runs`). They arrive before the recipes and tags, which EMI waits for before it makes its pages, on joining and after a reload.
