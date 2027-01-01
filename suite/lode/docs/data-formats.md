---
title: "Lode Data Formats: Veins & Dowsing Rods"
summary: "Schema-validated JSON formats for lode:vein datapack registries, cover/spacing placement rules, and lode:rod attunement files."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/lode/schemas/vein.schema.json
  - suite/lode/schemas/rod.schema.json
---
# Lode's data files

Lode reads two kinds of file: an ore, `data/<namespace>/lode/vein/<path>.json`, and since 0.2.0 a dowsing rod's
attunement, `data/<namespace>/lode/rod/<path>.json`. The files are entries of the datapack registries `lode:vein` and
`lode:rod`, read when the server starts with the world's other worldgen data; `/reload` does not reread them, though it
rebinds the tags they name, so hosts and biomes given by tag follow it.
A file that does not read stops the world loading, naming the file, as any worldgen file does. The schemas are
`schemas/vein.schema.json` and `schemas/rod.schema.json` (also in the jar, under `META-INF/lode/schemas/`).

## An ore

<!-- schema: lode_vein -->
```json
{
  "chance": 6,
  "count": 1,
  "size": { "min": 8, "typical": 28, "max": 48 },
  "height": { "min": 8, "max": 80, "shape": "uniform" },
  "biomes": "#minecraft:is_overworld",
  "hosts": [
    { "host": "#mypack:special_rock", "vein": "mypack:special_tin_vein" },
    { "host": "#minecraft:stone_ore_replaceables", "vein": "mypack:tin_vein" }
  ],
  "spacing": 2,
  "cover": 1,
  "shape": "round",
  "tries": 20
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `chance` | one chunk in this many gets the ore's roll | 1 to 1000; required |
| `count` | veins sought in a chunk that wins the roll | 1 to 8; default 1 |
| `size` | blocks in one vein, drawn from a triangle from `min` to `max` peaking at `typical` | 8 to 64 each, `min <= typical <= max`; required |
| `height` | the y range the vein's first block is drawn from; `shape` `uniform` or `triangle` (the middle drawn most) | `min <= max`; `shape` default `uniform`; required |
| `biomes` | where the first block may sit | a biome ID, a `#tag`, or a list of IDs; required |
| `hosts` | host lines in order: the rock the vein may replace, and the vein block put there | 1 to 16 lines; required |
| `spacing` | least distance to any block of another Lode vein, the largest of the three axis gaps | 2 to 8; default 2 (never touching, not even at a corner) |
| `cover` | cover thickness round every face of the vein | 0 to 4; default 1; 0 lets a vein show |
| `shape` | `round` or `stringy` | default `round` |
| `tries` | spots tried for each vein sought, before the chunk gives up on it | 1 to 64; default 20 |

Any other key is refused, in the file and in `size`, `height` and each host line.

**For more veins make `chance` a smaller number** (3 is twice as often as 6): more chunks roll, and the slowest chunk stays as it is. `tries` makes the slowest chunk slower, all in one server tick, so lower it first if new chunks stutter. A wide `spacing` on one ore makes the search dearer for every ore: 27 blocks looked at for each candidate at 2, 3,375 at 8.

## How a vein is placed

- **When:** once, the moment a new chunk is first complete (NeoForge's chunk load for a new chunk, on the server's main
  thread). By then every neighbouring chunk has finished writing into it, so world generation cannot cut the vein.
  Chunks generated before Lode, or before an ore was added, are left as they are.
- **Where:** a random spot in the margin square of the chunk (1 block in from its sides, more with thicker cover or wider
  spacing, at most 4) at a height from `height`, in `biomes`, whose block is on a host line. The first host line holding
  that block gives the vein block, and the vein grows only through that line's rock, so each vein is one block.
- **How:** face to face from that spot, one block at a time (`round`: nearest the first block; `stringy`: along the last
  block taken), taking only host rock whose every face, out to `cover` blocks, is the vein itself or **cover**, and with no
  block of another vein nearer than the larger of the two veins' `spacing` (the largest of the three axis gaps). The margin
  is taken from the widest `spacing` of all the server's ores, so veins in neighbouring chunks keep it too.
- **All or nothing:** if the vein cannot reach the size drawn, nothing is kept and the next spot is tried, up to `tries`.
- **Cover** is a full block you cannot see through (`isSolidRender`) that blocks motion, holding no fluid, and that will
  not change on its own: it does not fall (`Fallable`, suspicious sand and gravel included), melt (`IceBlock`), hide a
  silverfish (`InfestedBlock`), catch fire from lava or burn, or get carried off by an enderman
  (`#minecraft:enderman_holdable`); it is not a Lode vein block, not in `#lode:not_cover` (empty in Lode; a pack may add
  blocks it wants treated as openings), and not a block generation left to be updated when the chunk starts ticking.
  Air, water, lava, glass, leaves, ice, sand, gravel, dirt and wood are not cover. A host that is not cover itself (sand)
  never takes a vein while `cover` is 1 or more, and nothing in the log says so: a vein starts only where every face
  already has cover, and sand has sand beside it. A host block with a block entity is never taken.
- **The vein block** must be a full opaque block with no fluid that does not fall, melt, hide a silverfish or catch fire
  from lava, and that blocks motion; a file naming another is refused as it is read, and the world does not load, naming
  the file. (The parts of the cover rule that need a place in a world, a block's flammability and the enderman tag, are
  not checked on the vein block.)
- **Sealed when placed, not for ever:** the cover rule holds at generation and keeps out what changes on its own. A mob
  may open a vein afterwards, as may a player or an explosion: the known case is Enderman Overhaul's cave endermen,
  which pick up stone, deepslate and the like from cave walls.

## What Lode keeps with a chunk

A chunk Lode placed a vein in carries the attachment `lode:veins`, saved with the chunk: for each vein its ore (the file's
ID), the member nearest its middle, and its size. `dev.acemagex.lode.api.LodeApi.veinsIn(chunk)` reads it. A chunk whose
planning threw is marked, and finished the next time it loads; after three failed tries Lode gives up on it, with an error
in the log each time. `/lode here` prints a chunk's record and `/lode stats` the
generator's numbers, the time per chunk among them.

## A dowsing rod's attunement

The item `lode:dowsing_rod` carries the data component `lode:attunement`, the ID of one of these files; the rod turns
toward the nearest vein, measured across (column to column, depth not counted), of the vein files the file lists
([architecture](architecture.md), "Dowsing Rod"). A second ore is one
more file, and a recipe or command giving a rod with that component: `/lode rod <file>` gives one to an operator.

<!-- schema: lode_rod -->
```json
{
  "veins": ["mypack:tin", "mypack:deepslate_tin"],
  "range": 64,
  "over": 1,
  "worked": 3,
  "close": 8,
  "blend": 6
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `veins` | the `lode:vein` files whose veins draw the rod | a vein file ID, a `#tag` of them, or a list of at least one ID; a file that does not exist, or an empty list, refuses the rod file; required |
| `range` | how far a vein still draws the rod, in blocks, measured across: from the player's column to the middle of the column of the vein's centre block (the record's member nearest the vein's middle), depth not counted, so a vein far below a player on the surface draws it | 8 to 128; default 64 |
| `over` | the rods are fully crossed when a drawing vein's centre block is below the player's feet and its column is within this many of the player's on both axes | 0 to 4; default 1 (the 3 by 3 columns round the player) |
| `close` | over how many blocks, outside the `over` columns, the rods close as the player nears a vein below their feet: from pointing at it to fully crossed, measured across as the farther of the two axes from the middle of the centre's column, with an S-shaped ease (since 0.2.2, B-191) | 0 to 32; default 8 (closing starts 9.5 blocks across with `over` 1); 0: they cross at once at the `over` columns, as before 0.2.2 |
| `worked` | a vein with none of its own vein blocks (its file's host lines' vein blocks) left within this many blocks of its centre, on each axis, is worked out and no longer draws the rod | 0 to 8; default 3; 0: every placed vein draws it, mined or not |
| `blend` | how close, in blocks across, the distances of the vein the rod is drawn to and the nearest other drawing vein must be for the rods to point between them: half and half at a tie, easing (S-shaped) to the nearer alone once the other is this much farther, so they swing from one vein to the next as the nearest changes rather than jumping (since 0.2.3, B-193) | 0 to 32; default 6; 0: the vein the server names alone, as before 0.2.3 |

Any other key is refused.

- **What the rod can know:** only the veins Lode recorded in chunks that are generated and loaded. Placement is seeded,
  but whether a try places a vein depends on the rock it finds, so a chunk not yet generated cannot be foretold; the rod
  never loads or generates one.
- **Which vein:** the nearest across that draws it; over one, the nearest it stands over, even when another is nearer
  across. A vein already pointed at is kept until another is more than 4 blocks nearer across. The server also names
  the nearest drawing vein other than that one (since 0.2.3), and the rods point between the two by `blend`, worked out
  from where the player stands, not from which one the server names, so the hand-over between them has no jump. Their
  closing is the greater of the two veins' own, so a hand-over never opens rods one vein has closed. Limits: the pair
  itself can change while its second vein still holds a share (a third vein becomes the nearer other; the second leaves
  the range or is worked out; the server keeps a farther vein while another lies between), and the aim then steps by up
  to that share of the angle between the veins, spread by the drawing's ease over time; and two veins exactly opposite
  at a tie point the rods at the server's vein.
- **When:** the server checks each player holding a rod every 10 ticks and sends the answer (`lode:dowse`) only when it
  changes; a vein's worked answer is kept 2 seconds, so the rods let a mined-out vein go within that. With rods in both
  hands, the main hand's attunement rules.
- **The tooltip** shows the attunement's ID ("Attuned: <id>") or "Not attuned: finds nothing". The client never
  receives the `lode:rod` files, so a rod naming a file that does not exist still shows "Attuned: <id>"; held, it
  points at nothing, and (since 0.2.1) the server says on the action bar that the world has no such rod file, as it
  says of a rod with no attunement. `/lode rod` with no file prints what the held rod knows.
