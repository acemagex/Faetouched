---
title: "Dwindle Documentation"
summary: "Standalone technical documentation for Dwindle (0.12.0): a tiny player's body, climbing, the way in and back, their limits, tiny blocks, hands, carving and grades."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/dwindle/gradle.properties
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/**
---

# Dwindle (`0.12.0`)

The game can make a player a sixteenth as large and no smaller, and then leaves them walking 16 of their own widths in a step, seeing through every wall they touch, and stuck in the ceiling when they grow. Dwindle mends that, and [goes down to 1/32](body.md#how-small). It lets players shrink by a drink and grow back by a key, and refuses what they are too small for.

| Page | What it holds |
|---|---|
| [The body](body.md) | Every number of taste, what follows from the size, the camera, how to change the numbers while playing |
| [Climbing](climbing.md) | What a tiny player climbs, the block tag for it, how fast |
| [Growing back](growing.md) | How room is found, what is saved, death and other worlds |
| [Among the large](tiny.md) | The way in and back, what is refused while tiny and how one sees it, who doesn't notice, no harm to the large |
| [Tiny blocks](tiny-blocks.md) | Real blocks full of tiny ones and small furniture: how they are kept, drawn, used and carried, and the house to see them in |
| [Tiny hands](tiny-hands.md) | Setting tiny blocks and small furniture down and taking them up: what one real block makes, heaps and the pouch, what is refused |
| [Carving](tiny-carving.md) | Taking real blocks away pixel by pixel: which ones, what a pixel gives, what the rest still is |
| [Grades](tiny-grades.md) | What tiny blocks carry of their real one, such as a grade or a name, and when they are a real block again |

## Commands

For operators, but for `/dwindle grow` without a name: anybody may grow back. `/dwindle look` prints one line that the tests read too.

| Command | What it does |
|---|---|
| `/dwindle [players]` | Makes them as small as `tiny_size` in the file says: 1/32 |
| `/dwindle grow [players]` | Makes them big again |
| `/dwindle size <players> <0.03 to 1>` | Gives them a size of their own |
| `/dwindle try` | Lists every number: now, as shipped, and what is allowed |
| `/dwindle try <number> [<value> or back]` | Shows a number, or changes it for everybody at once and in the file |
| `/dwindle try stay_tiny_after_death <true or false>` | The one setting that is no number |
| `/dwindle try all back` | Every number as shipped |
| `/dwindle house` | Makes a player tiny and sets [a small house](tiny-blocks.md#the-house) down before them |
| `/dwindle house away` | Takes it away, and makes them big |
| `/dwindle look [player]` | What the server holds: size, box, every factor, both places kept, and what else changes their size |

## For Other Mods

`dev.acemagex.dwindle.api.DwindleApi`, on the server:

| Method | What it does |
|---|---|
| `shrink(player)` | As small as the file says |
| `size(player, size)` | To any size from 0.03 to 1 |
| `grow(player)` | Big again |
| `sizeOf(player)` | The size Dwindle gave them, 1 for none |

The first three give back a `SizeChange`: `DONE`, `MOVED` (a step or two away), `BACK` (where there was room before), `HOME` (where they would wake after a death), `ALREADY`, `STILL_SMALL` (something else keeps them small), `RIDING`, `SLEEPING`, `DEAD` or `SPECTATOR`. Nobody shrinks while riding or asleep; growing ends both.

How small anybody is, whatever the cause, is the game's own `getScale()`. What a length or a push becomes for such a body is Heddle's [`BodySize`](../../heddle/docs/body-size.md).

## How It Is Built

| Package | What it holds |
|---|---|
| `rules` | The numbers, the order of the search for room, and how light spreads among tiny blocks. Knows nothing of the game, so the unit tests hold it |
| `body` | The attributes that follow the size (`Body`), shrinking and growing (`Sizes`), what is saved (`Small`), the file (`Settings`) |
| `tiny` | [Among the large](tiny.md): the way in (`WayIn`) and back (`WayBack`), `Refused`, `Unnoticed`, `Harmless`, `Comforts`, `Crossed`, `Voice`; [what is climbed](climbing.md) (`Rough`) |
| `cells` | [Tiny blocks](tiny-blocks.md): what a real block holds of them (`TinyCells`) and where (`Spot`), their shape, their use, the item (`TinyItem`, `Carried`), the house, what a [carved](tiny-carving.md) block gives (`Yield`), and what each [carries](tiny-grades.md) (`Kind`, `Piece`, `Own`) |
| `hands` | [Tiny hands](tiny-hands.md): setting down and taking up (`Hands`), the world as a tiny block sees it (`TinyLevel`), the bag (`Bag`), the items `Heap` and `Pouch`; `Carving` |
| `net` | The server's numbers, to each player as they join and at each change; to the server the key, the tiny block that is taken up and the wheel over the pouch |
| `client` | The camera (`Eyes`), the key, how tiny blocks are drawn (`TinyModels`, `TinyLooks`, `Flame`), and the mixins: a player's own computer moves them, so pushes without an attribute are mended there |
| `compat` | `qualia`: who keeps a placed block's grade. Loaded only with Qualia |
| `test` | The server rows, `/dwindle test row <name>` under Heddle's test switch |

**Tests:** the unit tests run with the build; 58 server rows ([testing/world.json](../testing/world.json)) play shrinking, growing, gliding, climbing, dying, leaving, joining and each refusal with a stand-in player, the refusals beside the same thing done at full size, living in the tiny house and carrying it, building and furnishing tiny, carving, and counting every tiny block, by name and grade too; 22 planted faults guard what is saved, what is refused, what lies in a tiny chest, what is carried, what is in the bag, what a pixel gives and what small furniture holds to. With Qualia: `node tools/suite-rows.js dwindle --with qualia --list world-qualia.json`. On a contraption of Create's: `node tools/suite-rows.js dwindle --with create --list with-create.json`. What tiny blocks cost: `node tools/suite-rows.js dwindle --list times.json`. The mixins can only be looked at in a client.
