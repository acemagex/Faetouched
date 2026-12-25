---
title: "Trellis Art & Sound Files"
summary: "Every model, texture and sound file of a garden by exact path, what stands in while one is missing, and what is not asked for yet."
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

Everything Trellis draws today is a placeholder made of vanilla textures. Final art goes in at the paths below, in the mod or in any resource pack; no code changes.

**What a model file needs:**

- **Its textures** under `assets/<namespace>/textures/block/` or `textures/item/`, in any folder there: the game puts no others on blocks, and one from elsewhere shows purple and black.
- **`"render_type": "minecraft:cutout"`** at the top where a texture has see-through parts. Without it they are drawn filled.
- **Few sides.** A model is built into the chunk and costs by its number of sides: a placeholder plant has up to 28 and a weed 50, and one with many more wants a new measurement ([architecture.md](architecture.md)).

## Plants and Weeds, by Species

`<namespace>` and `<model>` come from the `model` of the species or weed file:

| `model` in `data/mypack/trellis/species/dewcap.json` | `<namespace>` | `<model>` |
|---|---|---|
| left out | `mypack` | `dewcap` (the file's own ID) |
| `"bluebell"` | `mypack` | `bluebell` |
| `"other:bluebell"` | `other` | `bluebell` |

| What | File under `assets/<namespace>/models/trellis/` | While it is missing |
|---|---|---|
| A plant's four stages | `plant/<model>_0.json` to `plant/<model>_3.json` | A placeholder. Fully grown, no two of 32 species look alike: four shapes in eight colours. Stages 0 and 1 have one shape and differ only by their shade of green |
| A dry plant, at any stage | `plant/<model>_dry.json` (optional) | The stage's model, browned and drooping |
| A weed by the hits it still wants | `weed/<model>_1.json` to `weed/<model>_4.json`, or one `weed/<model>.json` for all | A placeholder, with a colour of its own for each of eight types |

## Models Shared by Every Garden

These exist, as placeholders to be drawn over: `assets/trellis/models/…`

| What | Files |
|---|---|
| Soil: untilled, tilled, fairy ring, edge | `block/soil.json`, `block/soil_tilled.json`, `block/soil_ring.json`, `block/soil_edge.json` |
| Rock: small, medium, large | `block/rock_1.json`, `block/rock_2.json`, `block/rock_3.json` |
| Grass: short, tall | `block/grass_short.json`, `block/grass_tall.json` |
| Obstacles | `block/obstacle_0.json`, `block/obstacle_1.json`, `block/obstacle_2.json` |
| Marks on a plant | `trellis/mark/enchanted.json`, `trellis/mark/defended.json`, `trellis/mark/pollinating.json`, `trellis/mark/magical.json` |
| Items | `item/gardening_tool.json`, `item/rock.json`, `item/obstacle.json` |
| Seeds, one for each shape of placeholder plant | `item/seed.json` (it also names the other three), `item/seed_spike.json`, `item/seed_cap.json`, `item/seed_buds.json`. `layer0` takes the colour of the species, so draw it pale; `layer1` and above keep their own |

## Pests, by Type

`assets/<namespace>/textures/entity/trellis/pest/<model>.png`, 64×32, laid out like the vanilla texture of its kind: a walking or burrowing pest like `textures/entity/silverfish.png`, a flying one like `textures/entity/endermite.png`. While it is missing, vanilla's own is drawn in a colour of the type's.

## The Row by the Crosshair

GUI sprites of 9×9, under `assets/trellis/textures/gui/sprites/garden/`. While one is missing, a vanilla item is drawn small in its place.

`tier.png`, `mana.png`, `defence.png`, `mode/mattock.png`, `mode/watering_can.png`, `mode/scythe.png`, `mode/trowel.png`

## Sounds

Each sound has a name of its own in `assets/trellis/sounds.json`, which plays a vanilla sound for now. To use a file of your own at `assets/trellis/sounds/tile/tilled.ogg`, put `"sounds": ["trellis:tile/tilled"]` in its entry, in place of the whole list there: the `"type": "event"` in it makes the game look for a sound event of that name and not for a file. Of one tile sound, four are heard in a tick at most.

`tile.tilled`, `tile.cracked`, `tile.cleared`, `tile.weed_rose`, `tile.weed_hit`, `tile.ring`, `tile.planted`, `tile.harvested`, `tile.watered`, `tile.withered`, `tile.pollinating`, `tile.enchanted`, `tile.gone`, `pest.hit`, `pest.gone`

The bursts themselves are vanilla particles, chosen in `TileEffect`.

## Not Asked for Yet

Nothing in the mod reads a file for these, so none can be put in: pest models of their own shape and their emerge and eat animations, particles, a look of the tool for each mode, a seed's own picture by species, and the radial menu's icons.
