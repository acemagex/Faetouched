# A vein generator of our own: the design on paper

B-156. Nothing here is built. Your answers it follows (2026-12-12, on [the sketch](vein-generation.md)):

- A vein never shows in a cave wall or under water: "so that a player HAS to dig for ores".
- Our own system: "so we can build all the control we need easily".
- Today's typical size with a floor of 8, and the intended rarity (about twice today's usable veins).
- A prospecting system and ores for specific materials are yours to specify. This page only says where each would plug in.

## The one decision that shapes it: when the vein is placed

The game builds a chunk in steps, and a neighbour built later can still write a few blocks into it (a geode, a lake, a
dungeon). A vein placed during those steps can be cut afterwards.

**So the vein is placed after them: the first time a new chunk is complete.** A chunk only completes once all eight
neighbours have done their feature writing, and those writes reach one chunk far at most (read from the game's chunk step
table). So nothing in world generation can touch a vein placed then.

**The price:** that moment is on the server's main thread, not on the pack's parallel generation threads. Growing veins
there is work the server does while players explore, so it can show as lag. The build measures it; if it is too much, the
number of tries comes down.

The other ways, and why not: placing during generation and then checking and repairing later needs the same "neighbours are
done" moment **and** a repair rule; blocking every later write needs patches inside the game.

## How a place is found

1. For each new chunk, each ore rolls its rarity (tin: 1 chunk in 6). The roll comes from the world seed and the chunk, so
   the same world gives nearly the same veins (the terrain
   a vein must fit can differ a little with the order chunks are built in).
2. On a win it picks a size and a random spot in its height range, and **grows the vein block by block** from there, face to
   face. A block is taken only if it is host rock **and** all around it is cover (below).
3. If it cannot reach its full size, it places nothing and tries another spot, up to a set number of tries. **All or
   nothing**, so no vein is ever under the floor.
4. The vein keeps a margin inside the chunk's edges, so it never reads or writes another chunk: two chunks cannot fight
   over a spot. The margin is one block, which puts veins in neighbouring chunks at least two apart. It widens by itself if
   you ask for thicker cover or more distance between veins (up to 4 blocks, which still leaves an 8 by 8 column).

A vein grown round obstacles fits far more often than the whole-box search the sketch measured, but **how often is not
measured**; it is the first thing the build measures.

## What "enclosed" means

Every face of every vein block touches either the same vein or a **cover block**: a full block you cannot see through, that
is not air, water or lava and not another vein, that never melts into water and never falls. So ice, glass and leaves are
not cover, and neither are sand and gravel. Diagonal gaps need no
check: you cannot see or reach a block through an edge. A setting can require cover two blocks thick instead of one.

After placement, caves opened by players, explosions or other mods can expose a vein. That is mining, and it is left alone.

## Host rock picks the ore

Each ore lists hosts in order, each naming the vein block to use there:

| Host (an example) | Vein block |
|---|---|
| a cave biome's sandstone | tin in that sandstone |
| deepslate | deepslate tin vein |
| stone | tin vein |

The first matching line wins, so special rock comes before plain stone. A vein grows only through **its own host's rock**, so
each vein is one kind of block and one stint. Where your per-material ores attach: one more line here, plus that ore's block
and texture. Which materials, and what they give, is yours to specify.

**What today's veins already replace, in this pack:** the game's two lists of rock an ore may replace.

- Tin: stone, granite, diorite, andesite, Regions Unexplored's mossy stone, and YUNG's cave-biome ancient sand and three
  ancient sandstones.
- Deepslate tin: deepslate, tuff, blackstone, and the same YUNG four.

So tin already turns up in YUNG's cave rock, as the ordinary vein block; a host line of its own would give that rock its own
ore. Ancient sand falls, so it can be a host but never cover.

## The settings (all pack data, per ore)

| Setting | Starts at |
|---|---|
| Sizes: least, most, and the usual one | 8, 64, about 30 |
| How often (chance per chunk) | tin 1 in 6, deepslate tin 1 in 8 |
| Height range, and whether some heights are richer | y 8 to 80; y -48 to 0 |
| Which biomes | the overworld |
| Host rock and the vein block for each | what today's veins replace (above) |
| Least distance to another vein | 2 blocks |
| Cover thickness | 1 block |
| Shape: round or stringy | round |
| Tries before a chunk gives up | 20 |

Richness stays where it is, in the pack's stint file.

## Where prospecting would attach

The generator writes down, with each chunk, the veins it placed (ore, centre, size). Anything that later asks "what is near
me?" reads that record through the mod's public side. The record costs a few numbers a chunk. It cannot know what players
have mined since. What prospecting does with it is yours to specify.

## Which mod holds it

| | A new ore mod (recommended) | Heddle | Faetouched Fixes |
|---|---|---|---|
| What it is | a suite mod of its own, needing only Heddle | the library every suite mod needs | the pack's patches for other mods |
| For | your rule: "each system that needs Java of its own will be a mod"; prospecting and per-material ores have a home; it can change without touching the library | no new mod; the library already knows how to read a blob | no new mod; may name the pack's content |
| Against | one more jar, with its own setup, schemas, tests and documentation | a whole world generator inside the library; every mod that needs Heddle carries it; each ore change releases the library | each of its fixes is a patch aimed at particular mods; a generator is aimed at none |

**Recommendation: a new ore mod.** Its name is yours. Ore *mining* stays pack data on Stint, as now; only generation needs
Java. The build keeps the pack's names out of it: blocks, rarity and hosts all come from the pack's data.

## What building it takes, and how it is tested

One build session for the generator with its settings; prospecting and new ores are later work. The pack's two vein features
and their placement files are removed when it lands. Chunks already generated keep their veins.

The test generates thousands of chunks with all the pack's mods, on several seeds, and requires: no vein under 8 or over 64,
none with an open face, none touching another, the number found equal to the number recorded, and about the intended number
per chunk. Controls that must fail: today's features, and the generator with its cover check switched off. It also reports
the time added per chunk.

## Not yet checked

- Read from the jars, not run: the pack's parallel generator (C2ME) sends the "new chunk" signal itself, at completion, on the
  main thread. That it comes **before** the chunk is sent to any player is likely but not traced.
- C2ME catches and only logs an error in that signal's handling, so a failed placement would pass unnoticed. The plan
  against it, and against a server stopping first: mark each new chunk until its veins are placed, and finish marked chunks
  when they load again.
- Whether any mod in the pack writes blocks into chunks after they are complete.
