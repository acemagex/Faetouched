---
title: "Trellis Art & Sound Files"
summary: "Every model, texture and sound a garden asks for by exact path, which are placeholders, and what is shown while a file is missing."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/trellis/src/main/resources/assets/trellis/**
  - suite/trellis/src/main/java/dev/acemagex/trellis/client/**
depends_on:
  - suite/trellis/docs/architecture.md
---

# Trellis Art & Sound Files

Everything Trellis draws today is a placeholder made of vanilla textures. Final art goes in at the paths below, in the mod or in any resource pack; no code changes. A pack's own species name files in the pack's own namespace.

## Plants and Weeds, by Species

`<namespace>` and `<model>` come from the `model` of the species or weed file (`"mypack:dewcap"` is `assets/mypack/…/dewcap…`); a file with no `model` goes by its own ID.

| What | File under `assets/<namespace>/models/trellis/` | While it is missing |
|---|---|---|
| A plant's four stages | `plant/<model>_0.json` to `plant/<model>_3.json` | A placeholder: one of four shapes, in a colour of the species' own |
| A dry plant, at any stage | `plant/<model>_dry.json` (optional) | The stage's model, browned and drooping |
| A weed by the hits it still wants | `weed/<model>_1.json` to `weed/<model>_4.json`, or one `weed/<model>.json` for all | A placeholder in a colour of the weed's own |

A model is an ordinary block model. It is built into the chunk, so it costs by its number of sides: a placeholder has up to 28, and one with many more wants a new measurement ([architecture.md](architecture.md)).

## Models Shared by Every Garden

These exist, as placeholders to be drawn over: `assets/trellis/models/…`

| What | Files |
|---|---|
| Soil: untilled, tilled, fairy ring, edge | `block/soil.json`, `block/soil_tilled.json`, `block/soil_ring.json`, `block/soil_edge.json` |
| Rock: small, medium, large | `block/rock_1.json`, `block/rock_2.json`, `block/rock_3.json` |
| Grass: short, tall | `block/grass_short.json`, `block/grass_tall.json` |
| Obstacles | `block/obstacle_0.json`, `block/obstacle_1.json`, `block/obstacle_2.json` |
| Marks on a plant | `trellis/mark/enchanted.json`, `trellis/mark/defended.json`, `trellis/mark/pollinating.json`, `trellis/mark/magical.json` |
| Items | `item/gardening_tool.json`, `item/seed.json`, `item/rock.json`, `item/obstacle.json` |
