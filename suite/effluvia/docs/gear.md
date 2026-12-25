---
title: "Effluvia Gear"
summary: "Gas collectors, filters, masks, detectors and sensors: how a pack makes them, what each does, and what is saved."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/gear/**
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/client/CollectorScreen.java
relates_to:
  - suite/effluvia/docs/data-formats.md
  - suite/effluvia/docs/architecture.md
---

# Effluvia Gear

The mod registers no block or item. A pack makes its collector and its filters in a startup script, under its own ids, as it makes its clouds:

```js
e.createCustom('example:collector', () => EffluviaApi.collector(blockProperties))
e.createCustom('example:filter', () => EffluviaApi.blankFilter(itemProperties, 'example:filter_imprinted'))
e.createCustom('example:filter_imprinted', () => EffluviaApi.imprintedFilter(itemProperties))
```

Models, names, recipes and loot tables are the pack's. A mask, a detector and a sensor need no class: a [data file](data-formats.md#intake-sensor-mask-detector-bleach) makes one of any item or block.

## Collector

- **Every 10 ticks** it takes one layer from each cloud against it, then one from each block with an intake file. The order is up, down, north, east, south, west. The blocks are not used up.
- **The tank** holds 4000 mB (32 layers) of one gas. Pipes reach it from every side, and where no side is named. They may put in any gas Effluvia runs, whatever the filter says. Gas of different [values](values.md#in-and-out) mixes.
- **The filter** slot holds one imprinted filter, and then only that gas is drawn. Hoppers reach the slot from above and below only.
- **Another mod's fan** can bring it gas from a cell it does not touch: `EffluviaApi.move` to the collector goes by its filter and its tank.
- Broken, it drops the filter. What is in the tank is lost.
- A collector that the pack's live script saved comes up empty once Effluvia runs it: it is saved another way, and nothing converts it (the author's call, 2026-12-24).

| Click on it | Does |
|---|---|
| With an imprinted filter | Puts it in, and gives back the one that was there |
| With a blank filter | Imprints it if a gas is in sight, else opens the screen |
| Sneaking, with nothing in the hand | Takes the filter out |
| Otherwise | Opens the screen: the gas, the amount, and the filter slot |

A machine's stand-in for a player can do all of it but open the screen.

## Filters

A blank filter used from either hand on a gas in reach becomes an imprinted one, and the cloud loses a layer. The look passes air, clouds have no shape for it to hit, and it goes through the blocks gas goes through. The first gas on the way counts. A chest, door or lever behind the gas is used instead, as with any item.

The component `effluvia:filters` on the item holds the **fluid** of the gas, not the gas's id: a client has no gas files, and the tooltip must name it. A filter for a gas that is not run draws nothing.

## Masks and Detectors

- **A mask** counts on the head or in any Curios slot, which Heddle is asked for. It keeps off all that its gases do. An effect that is already there runs out by itself. What is worn is looked at again after 10 ticks.
- **A detector** in either hand looks every 20 ticks at the three by three columns round its holder, from the block under the feet to the third above them. One in each hand both work, and what they say is said as one. It never lights a gas.

| Signal | Does |
|---|---|
| `blue` | Sets the item's custom model data to 1, and takes it off when the gas is gone; says so above the hotbar |
| `gutter` | Smoke at the holder; says so above the hotbar |
| Any other name | Says the name and the gases above the hotbar |

One put away while blue stays blue until it is held again.

## Sensors

Any block with a block entity can be a sensor. Its reading goes into the block entity's persistent data, as `effluvia:met/<file id>` (yes or no) and `effluvia:layers/<file id>`, and into the block's `property` if the file names one. A block without a block entity is never read.

Such a block has no tick for this, so `Sensing` keeps the loaded chunks of each level in 20 groups and looks through the block entities of one group a tick, only where a sensor file is loaded. `every` is therefore rounded up to a multiple of 20. While `/tick freeze` holds the game, no sensor is read.
