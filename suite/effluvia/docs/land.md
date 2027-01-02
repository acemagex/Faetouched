---
title: "Gas in the Land"
summary: "Blocks that give off gas at random ticks, seeps that bubble over it, and the world feature effluvia:pocket, which puts gas under water."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/land/**
relates_to:
  - suite/effluvia/docs/data-formats.md
  - suite/effluvia/docs/gear.md
---

# Gas in the Land

A pack makes the blocks in a startup script, under its own ids, as it makes its [gear](gear.md). Models, names and loot tables are the pack's.

```js
e.createCustom('example:rotting_log', () => EffluviaApi.giving(blockProperties))
e.createCustom('example:seep', () => EffluviaApi.seep(blockProperties))
```

## Blocks That Give Off Gas

At each of the game's random ticks the block takes its chance to give, then its chance to turn, as its [emission file](data-formats.md#emission) says.

- **The gas** goes into the cells against the block that are open or hold the same gas: the side it moves to first, then the four beside, then the last. A wall lets none through. What finds no room is lost.
- **Turning** keeps the properties both blocks have. One thing that rots in stages is several blocks, each with a file of its own, and the last with none.
- **Time:** a block gets a random tick every 68 seconds on average at the game's usual speed, and only in chunks near a player. Where nobody is, nothing rots.

## Seeps

A full block of the sea floor. While a cloud of any gas is right below it and water right above, bubbles rise from it, now and then with a sound. It lets no gas through. The bubbles are the client's own and cost the server nothing, so a seep shows at every look whether the gas is still there.

## Pockets

`effluvia:pocket` is a world feature. Placed at the lowest water over a floor (`minecraft:heightmap` with `OCEAN_FLOOR_WG`), it makes a hollow under that floor.

| Key | Is |
|---|---|
| `gas`, `filled` | The cloud in each cell, and the share of the hollow that holds it (1 if left out), from the end the gas moves to |
| `radius`, `height` | Of the hollow beside its middle column (1 to 6), and of its middle (1 to 8) |
| `roof` | Blocks between the hollow and the water at its middle (1 to 4, 1 if left out) |
| `wall` | What every cell round the hollow is turned to |
| `floor`, `spread` | What the floor over the hollow is turned to, and the share of the floor up to two blocks beside it that is turned too |
| `litter`, `seep` | Each a `state` and a `count`: on the hollow's bottom, and in the floor right over gas |
| `host` | What stands in the water over the middle |

Every state is one of the game's state providers, and every number one of its number providers.

- **The wall is whole:** each neighbour of the hollow is turned to `wall`, water and caves included, and it is set before the gas. Where the floor lies lower than at the middle, the hollow does too.
- **It is not made at all** where there is no water, at the bottom of the world, or if a cell of it or of its wall holds something with a block entity or in `#minecraft:features_cannot_replace`.
- **The gas lies still** until a random tick or a change beside it wakes it: world generation tells no block of its neighbours.
- It reaches 8 blocks from its middle at most, so it stays in the chunks a feature may write to.
