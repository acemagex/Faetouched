---
title: "Truly tiny 10: dungeons, creatures and spells at 1/16"
summary: "Alice-like places in the normal world: how they are built from tiny blocks, what such a dungeon can and can't do, and what tiny fights and spells need."
kind: reference
status: active
updated: 2026-12-30
---

# Truly Tiny 10: Dungeons, Creatures and Spells at 1/16

Part of [Truly tiny](README.md), which explains the marks [C], [P], [W], [G]. The author's wish: "Alice in Wonderland esque dungeons", with "scaled down NPC's and enemies, and all the systems scaling with the player size, like spells and such" (2026-12-27). Since 2026-12-28 all of it has to work in the normal world: the dimension behind doors is shelved.

## How Such a Place Is Made

Three materials, and the charm lies in where they meet:

1. **Rooms of tiny blocks,** set into the real world like any block: inside a double wall, under a floor, in a root, behind a bookcase. One real block holds 16 x 16 x 16 tiny ones ([page 3](3-tiny-blocks.md)). They are built at full size and shrunk with the tool, or placed by the world's own structures.
2. **The real world, left as it is.** To somebody 11 cm tall a table is a hall 16 m high and a cellar step a cliff. An attic, a kitchen or a garden bed *is* the giant's castle, with no work at all but putting good things into it.
3. **Everyday things at their true size:** a cup, a key, a candle end, a spool, a book lying open. To you they are furniture and bridges. A cup is about 5 x 5 x 5 tiny cells, so small things can be **made from tiny blocks** in the carved look, with the same tool. The finest ones are models of the author's, as props.

**Example: behind the kitchen.** A crack by the stove (a real gap, one tiny door wide). A passage inside the wall, lit by a stub of candle. A fallen spoon as a bridge over a drain. Then a hall under the floorboards, with a street of tiny houses on one side and a nest on the other. Real size: about 8 x 3 x 5 blocks.

## How Large

| | Real blocks | Tiny blocks across | In memory | To send | Faces, walls carved |
|---|---|---|---|---|---|
| A home | 3 x 1 x 2 | 48 x 32 | 12 KB | about 2 KB | 2,300 |
| A burrow: rooms and passages | 5 x 2 x 5 | 80 x 80, 2 levels | 100 KB | 10 to 20 KB | 19,000 |
| **A dungeon** | 8 x 3 x 8 | 128 x 128, 3 levels | 0.4 MB | 40 to 80 KB | 74,000 |
| A town | 16 x 3 x 16 | 256 x 256 | 1.5 MB | 150 to 300 KB | 295,000 |

A *face* is one square the graphics card has to draw. *Carved* means that neighbouring tiny blocks share one picture, as if cut from a single block, so many squares become one; unmerged there would be seven times as many. [W] from one furnished room block: 2 KB in memory, 0.2 to 0.4 KB sent, 384 merged faces. **A whole dungeon fits under one house.** Up to the third row nothing worries me; a town needs a measurement first.

At pace B you walk 8.6 tiny blocks a second, twice as quick as a normal walk through normal rooms [W]. So tiny halls have to be larger than one would build them at full size, or the pace slower. The author sees that by walking.

## What a Tiny Dungeon Can and Can't Do

| | Answer | How, and the work |
|---|---|---|
| Stone, planks, glass, stairs, fences of any mod | **Yes** | Looks come from the real block's state |
| Doors, gates, ladders, lamps, chests | **Yes** | One small handler each; the chest medium |
| Levers, plates and buttons that open a gate or start something | **Yes** | Named signals inside one place, not redstone: small |
| A blade that swings, a falling cup, a mousetrap | **Yes** | Props by Heddle and Stint with a hurting box: small each |
| Darkness and lamplight | **Yes, baked** | Real light passes through a tiny wall, so closed rooms are darkened when built and lamps paint a pool of light. A moving light doesn't cast any |
| Enemies and people who find their way | **Yes, after step 5** | The second map, below |
| Creatures that appear in the dark by the game's own rule | **No** | They are placed with the building, or by a nest of ours |
| Water, lava | **As a real block only:** a leak is a lake with a current | Tiny flowing water: no |
| Redstone, machines, crops, other mods' working blocks | **No** | The author's own limit: function only where we make it |
| Digging | **Only where it is meant:** loose earth, a cobweb wall | Small |
| A big player who breaks the wall and takes everything | **Decided** (2026-12-30) | Found places can't be broken from outside, and tiny chests open only for tiny hands. What players build can be broken as usual. Small |
| Growing inside | **It is the way out** | You come out at your last safe place ([spec](9-spec-a-body-that-works.md)); nothing breaks |
| Found in the world | **Yes** | The game's structure files keep a block's data and creatures [C `StructureTemplate`], so pieces join as villages do: medium |

## Tiny Creatures That Find Their Way

The one hard part, now needed. Instinct's way-finding can't steer inside one block today: a creature stands only in the middle of a block column [C `way/Here.java`].

**The plan: a second map in which one tiny cell is one column.** In short: teach the way-finder to read a single block as if it were a whole landscape. It never reads the world itself, it is handed cubes of 16 x 16 columns [C `way/Floors.java`]. So one **real block becomes one cube**, and the same code runs with every number times 16 on the way in and divided by 16 on the way out. A body of 0.0375 x 0.1125 is 0.6 x 1.8 again, and all its rules hold.

For builders:

| Part | Why | Work |
|---|---|---|
| Cubes from real blocks: air and full blocks are ready-made, a stair or a fence is cut at 1/16. Each is made from its block **and the one below,** since a fence reaches half a block up, more than a cube may hold [C `Floors.java`] | They walk over real floors too, and it can be tried before tiny blocks exist. The fence's shape by body size (step 3) must count here as well, or creatures and players disagree about a gap | medium |
| Cubes from a container's cells | Straight from its palette | small |
| Noticing changes | Today a change inside a block entity isn't seen [C `world/Land.java`]; a container has to say when a cell changed | small |
| Asking, walking and stepping in the tiny measure | `Finder` and `Walks`, where steps are whole sixteenths of a real block [C `Walks.java:341`] | medium |
| Reach, senses and pushes by the body's size | One place for every length in a creature's file | small |
| **Body factors for creatures:** speed, jump, gravity, step, blows and blasts by `BodySize`, on the server | Step 1 does this for players only; without it a tiny enemy jumps 20 of its own blocks. `Walks` has three fixed numbers that need the measure too: 0.05 and 0.1 for "flung", and a box rounded to 0.001 | small |

Together **medium to large, all inside Instinct.** What it costs the server: a search takes as long as a normal creature's over as many of its *own* steps, for a humanoid 0.2 to 0.9 ms over 40 to 70 of them where there is a way, and 2 to 4 ms where there is none, plus 0.3 to 1.4 ms for the cubes the first time [P `suite/instinct/docs/way-finding-cost.md`, W for the tiny map]. Ways of 400 of its own steps, right across a large dungeon, were never measured. All searches together keep to the 1 ms of a tick that they share today.

**Limits:** one look reaches about 28 real blocks; farther goals are walked in stages. The game's own creatures made tiny don't work: they think in whole blocks and strike from 0.83 block away, 13 tiny blocks [C `Mob.getAttackBoundingBox`]. **Every tiny enemy is one of Instinct's,** with a body from the author.

**The cheaper half:** people who stand, sit, turn and talk, or walk a drawn line, need none of this.

## Fights at That Size

All in step 5 where nothing else is said.

| Part | Today | Needed | Work |
|---|---|---|---|
| Harm by the ratio of sizes | None knows size: your tiny sword takes as much from a cow as from an ant | One rule: tiny against tiny as normal, big against tiny much. Tiny against full-size is none, by the author's word, from step 2 on | small |
| Your reach | Better Combat shrinks it twice | One setting (step 2) | done by then |
| Being struck, being thrown | Mended for players in step 1 | The same for creatures, with the body factors above | counted there |
| Shots | Every shot grows its target by 0.3, so nobody can miss an ant [C `ProjectileUtil`] | That margin times the size | small |
| A tiny bow | Off | Size, speed, harm and start by the shooter's size: Nock's and the game's | medium |
| What a blow looks and sounds like | Full-size sparks and sounds | Smaller, higher, quieter | small |
| Full-size creatures that hunt you | None notices you | Those made for it, named in their data, notice by size: a cat at 2 blocks, not at 30. The author's example of an idea: pixies, "full size but smaller" | small |
| Seeing tiny creatures at all | Gone past 8 blocks, with full-size shadows | Drawn by their full-size box; the shadow times the size | 2 small |
| Tiny people | - | One creature that stands and talks | small |

## Spells at That Size

Unchanged, a tiny caster's burst of radius 3 reaches 48 tiny blocks to every side and fills half a dungeon ([page 4](4-suite-systems.md)).

| Part | Needed | Work |
|---|---|---|
| Where a spell begins | At the small hand, with the cast, the wind-up and the bolt's gem as much smaller: Cantrip 0.26.0, Heddle 0.31.1, seen in the game at 1/32 | **done** |
| **Range, radius, speed and push** | The caster's size as one number handed to Cantrip's engine, used at 10 to 12 places, the same on both sides | **medium** |
| Effects | Trail, line, hit, zone and pool shrink together with range and speed, not before: at full speed a trail of 1/32 can't be seen. Then a caster also sees their own line again, which now runs straight away from their eye. [What an effect's scale leaves out](#what-an-effects-scale-leaves-out) has to be mended first | small to medium |
| Harm | By the rule of fights above | - |
| A tiny caster in the big world | Nothing at all to full-size creatures: no harm, push, slowing or fire. Spells always shrink with the caster, inside and out (the author, 2026-12-30) | decided |

### What an Effect's Scale Leaves Out

Found while the cast was made small (2026-12-30, read in the code and measured in the game):

- **Dust lives as much shorter as it is smaller:** the game multiplies its lifetime by its size too, so dust of 1/32 is gone after one tick.
- **Dwindle already fits the game's specks born beside a small body.** Dust there that was also asked for smaller shrinks twice. Farther off nothing is fitted.
- **In a plain effect file only the spread and the size of dust follow the scale.** Flames and other specks keep their size, all keep their speed, and a line keeps its step of a quarter block.
- **The least scale is a twentieth,** so a layered effect at 1/32 is drawn 1.6 times too large. It doesn't show at the hand.

## The Work Together

| Step of the [build order](8-anywhere.md) | Pieces |
|---|---|
| 5. Creatures, fights, spells | The second map **(medium to large)**; a tiny bow and spells by size (2 medium); harm, shots, the look of a blow, noticing, drawing distance, shadows, one person, effects, body factors for creatures (9 small) |
| 6. The first dungeon | Chest and pieces for the world's structures (2 medium); door, ladder, lamp, lever with gate, one trap, safe from big hands (6 small) |

Tiny blocks (step 4) and creatures can be worked on side by side, since the second map can be tried on real floors first. A dungeon needs both. **The first one should be small and built by hand:** one passage, one hall, one enemy, one person, one gate with a lever, one chest. It shows more than any further reading.

**Not known:** how a tiny fight feels on a screen; whether thin tiny walls keep the shader's sunlight out; whether a hundred containers arriving at once cause a hitch.
