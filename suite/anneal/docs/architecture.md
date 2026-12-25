---
title: "Anneal Architecture: Heat, Piece & Stations"
summary: "How Anneal works out a piece's heat from time passed, what hearth and anvil do with it, how a visit is a Stint, and when metal is lost."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/anneal/src/main/java/dev/acemagex/anneal/**
  - suite/anneal/src/main/resources/assets/anneal/**
  - suite/anneal/src/main/resources/data/anneal/stint/**
  - suite/anneal/src/main/resources/data/anneal/qualia/**
depends_on:
  - suite/stint/docs/architecture.md
  - suite/heddle/docs/architecture.md
---

# Anneal Architecture

## Packages

| Package | Holds |
|---|---|
| `rules` | The heat rule and the piece, in plain Java with no game class: `Course`, `Metal`, `Fire`, `Shaping`, `Piece` |
| `data` | The three kinds of data file, their checks, and sending them to clients |
| `piece` | The piece as an item: its stored state, its reading at a moment, its tooltip |
| `station` | The hearth and the anvil, their sounds and what a hot piece gives off |
| `strike` | The Stint step `anneal:strike` and a smith's visit |
| `client` | Drawing the piece, tinted and glowing, on a station and in the hand |
| `command`, `test` | `/anneal`, `/annealc` and the server rows |

## The Heat Rule

A piece stores its temperature and **when that was true** (`Piece.degrees`, `Piece.at`). Its heat now is worked out from the time passed; nothing ticks and nothing is written by looking.

- **In air** (`Course.Cooling`): it nears the air's temperature by the same share every tick, so it falls fast while bright and slowly while dull.
- **In a fire** (`Course.Heating`): it follows a fire that itself sinks after each pull of the bellows. This has an exact formula too.
- **Ticks spent burning** are counted from the same formulas (`Course.above`), whole ticks only.

So one long gap equals many short ones, an unloaded chunk or a stopped server is only time passed, and server and client agree because both use the same data and the world's own clock. A piece whose stored time is ahead of the clock (brought from another world) stays as it was read, and a hearth whose last pull is ahead of it stands at its own heat.

## The Piece

`anneal:piece` is one item for every work. Its component `anneal:piece` holds the work's ID and the `Piece`: degrees, time, ticks burnt, heats, good blows, cracks, whether it has been in the fire since the last good blow, and when its smith was told that it burns away.

- **A heat** is counted at the first good blow after the fire, so putting a piece in and out costs nothing.
- **A blow** takes the work's `chill` from the piece. In a band that works it shapes; elsewhere it leaves a crack.
- **The score** starts at 1 and loses the work's `forging` figures for extra heats, cracks and burning.

Laying a blank on a station turns one of it into a piece. A piece nothing has been done to turns back into its blank once it is lifted cold. A name or anything else put on the blank stays on the piece and comes back with it.

## The Stations

| Station | Use key | Attack key |
|---|---|---|
| `anneal:forge_hearth` | Lays a piece in. Then a side pulls the bellows, the top lifts it out | Breaks it, as any block |
| `anneal:smiths_anvil` | Lays a piece on, lifts it off | With a hammer (`#anneal:hammers`) in the main hand, one blow a press; with anything else, breaks it |

- A piece is carried in either hand, so the hammer can stay in the other.
- **Sneaking with an empty main hand** lifts the piece from any side of either station, whatever the off hand holds (`StationBlock.lifting`). With nothing there to lift, the click is the game's own. The press does nothing more while the key stays down (`StationBlock.usedSneaking`). It is the one gesture for every station of the pack.
- A use key held down lays a piece or lifts it off, never both in turn (`StationEntity.stillHeld`): one player's presses less than 6 ticks apart count as one. On a hearth's side, a key held on after laying a piece goes on to pull the bellows.
- Each station holds one stack in its block entity and **never ticks on the server**. No hopper or pipe reaches it.
- Before any hand goes on a station it asks Heddle (`HeddleApi.actions().mayTouch`), so a visit in progress or a claim has the last word.
- The hearth's fire is the fire file named as its block is. It is always lit. **By itself it never heats a metal to burning**, whatever the file says (`Fire.heating` stops 20 degrees short), so a forgotten piece is safe.
- Striking needs survival mode, because Stint's visits do. In creative the anvil says so, and a hammer does not break it.

## A Visit to the Anvil

A visit is a Stint on a single-block target (`heddle:block`), begun by the first blow. It holds the anvil for that smith, and ends when the piece is finished, lost or lifted off, or when the smith walks off, stands idle, dies or logs out. **The piece, not the visit, holds what was done**, so ending one loses nothing and anyone may go on. The shipped target and sequence are `data/anneal/stint/target/smiths_anvil.json` and `data/anneal/stint/sequence/strike.json`; the step's one setting, `interval`, is the fewest ticks between two blows.

The last blow puts the work's result on the anvil: the work's `finish` runs on it, then Heddle's `MadeEvent` is posted with the work's ID and the score. What a listener leaves there is what lies on the anvil, nothing included.

## When Metal Is Lost

Only two things take metal, and each is a player's own act on a piece already at a limit:

| Loss | Limit | Happens at | Shown before |
|---|---|---|---|
| Burnt | The work's `burn.limit` in ticks | A pull or a blow while it still burns, once the smith has been told in time | From `burn.warn`: smoke, a red tooltip line, a red line at each pull and blow and when it is lifted off |
| Broken | The work's `crack.limit` | The blow that makes that crack | From `crack.warn`: a red line at each such blow, a red tooltip line |

**Told in time** (`Piece.warned`, `Piece.taken`): from the first pull, blow or lifting off that said the danger, there are always the ticks from `burn.warn` to `burn.limit` before a pull or a blow takes the piece. So a piece that burnt while nobody touched it is not taken by the next pull, and a bellows key held down leaves time to let go. The piece itself keeps when that was, from the hearth to the hand to the anvil, until it burns no more; its next burning has a word of its own. **Once it was read at its limit the word stays for good**: its line says that the next burning is its last, and a moment under white buys no more time. Laying a piece down reads it too, and says nothing: one that came to its limit in the hand keeps the word it had. The word is given once for a burning, to whoever had their hands on the piece: another smith who takes over has the smoke, the sparks and the tooltip.

Time alone never takes a piece: at its burning limit it lies there, smoking, and lifting it out saves it. A crash, a logout, an unloaded chunk or a full pack takes nothing: with no room the piece stays on the station, and a station that is removed drops it once, whatever the game rule for block drops says.

## Never by Colour Alone

| Sign | Where |
|---|---|
| The tooltip names the colour and what it means ("Yellow: ready to strike", or too cold, or too hot), and the blows, heats, cracks and burning so far | The item |
| A note as the colour turns, higher for a hotter band | On a station, and in either hand |
| Sparks and a crackle while it burns | The same |
| A ring for a good blow, higher when hotter; a dull crack for a cold one | The anvil |
| A line above the hotbar: blows so far, "Too cold now", cracks of how many and why | The anvil |

Every sound has a subtitle.

## Commands

| Command | Does |
|---|---|
| `/anneal setup` | A hearth and an anvil ahead of you, a hammer and 8 blanks in your pack, and survival mode |
| `/anneal piece <work> [<degrees>]` | A piece of that work, at that heat or cold |
| `/anneal look` | What the **server** makes of the station you look at or the piece you hold |
| `/annealc look` | The same line, worked out by the **client** |

## Art and Sound Files

The author's own files replace these stand-ins. Paths are under `suite/anneal/src/main/resources/assets/anneal/`.

| File | Stands in now |
|---|---|
| `models/block/forge_hearth.json` | The game's lit blast furnace |
| `models/block/smiths_anvil.json` | The game's anvil; a new shape also needs `SmithsAnvilBlock`'s outline changed |
| `models/item/smiths_hammer.json` | The iron axe's picture |
| `models/item/blade_blank.json` | The iron ingot's picture. Also what the hot piece looks like; keep it pale, since the colour is laid over it |
| `models/item/plain_blade.json` | The iron sword's picture |

New textures go in `textures/block/` and `textures/item/` under the same names. Sounds: add the file under `sounds/`, then name it in `sounds.json` in place of the game's own sound.

| File | Heard when | Stands in now |
|---|---|---|
| `sounds/strike_hot.ogg` | A good blow | `minecraft:block.anvil.land` |
| `sounds/strike_cold.ogg` | A blow that cracks it | `minecraft:block.netherite_block.hit` |
| `sounds/sparks.ogg` | It burns | `minecraft:block.fire.ambient` |
| `sounds/bellows.ogg` | A pull of the bellows | `minecraft:block.grindstone.use` |
| `sounds/colour.ogg` | Its colour turns | `minecraft:block.note_block.chime` |
| `sounds/ruined.ogg` | It is lost | `minecraft:block.anvil.destroy` |
| `sounds/laid.ogg` | It is laid down | `minecraft:block.chain.place` |
| `sounds/finished.ogg` | The last blow | `minecraft:block.anvil.use` |
