---
title: "Anneal Architecture: Heat, Piece & Stations"
summary: "How Anneal works out a piece's heat from time passed, what hearth, anvil and trough do with it, how a visit is a Stint, and when metal is lost."
kind: spec
status: active
updated: 2027-01-01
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
| `rules` | The heat rule, the piece and the bloomery's burn, in plain Java with no game class: `Course`, `Metal`, `Fire`, `Bath`, `Shaping`, `Piece`, `Quenched`, `Bloomery`, `Smelt`, `Charge`, `Burn` |
| `data` | The seven kinds of data file, their checks, and sending them to clients |
| `piece` | The piece as an item: its stored state, its reading at a moment, its tooltip; the half-smelted charge |
| `station` | The bloomery, the hearth, the anvil and the trough, a smith's visit to one (`Visit`), their sounds and what a hot piece gives off |
| `strike` | The visit to the anvil and its Stint step `anneal:strike` |
| `quench` | The visit to the trough: its Stint step `anneal:quench`, the line to draw, and the plunge |
| `client` | Drawing the piece, tinted and glowing, on a station and in the hand, and the bloomery's heap. A piece in the hand sparks before its holder's eyes, for a small body as much nearer |
| `command`, `test` | `/anneal`, `/annealc` and the server rows |

## The Heat Rule

A piece stores its temperature and **when that was true** (`Piece.degrees`, `Piece.at`). Its heat now is worked out from the time passed; nothing ticks and nothing is written by looking.

- **In air** (`Course.Cooling`): it nears the air's temperature by the same share every tick, so it falls fast while bright and slowly while dull.
- **In a fire** (`Course.Heating`): it follows a fire that itself sinks after each pull of the bellows. This has an exact formula too.
- **Ticks spent burning** are counted from the same formulas (`Course.above`), whole ticks only.

So one long gap equals many short ones, an unloaded chunk or a stopped server is only time passed, and server and client agree because both use the same data and the world's own clock. A piece whose stored time is ahead of the clock (brought from another world) stays as it was read, and a hearth whose last pull is ahead of it stands at its own heat.

## The Piece

`anneal:piece` is one item for every work. Its component `anneal:piece` holds the work's ID and the `Piece`: degrees, time, ticks burnt, heats, good blows, cracks, whether it has been in the fire since the last good blow, when its smith was told that it is at its burning limit, and what the quench made of it: its hardness, its warp and the hottest it has been since (`Quenched`).

- **A heat** is counted at the first good blow after the fire, so putting a piece in and out costs nothing.
- **A blow** takes the work's `chill` from the piece. In a band that works it shapes; elsewhere it leaves a crack.
- **The score** starts at 1 and loses the work's `forging` figures for extra heats, cracks and burning, and its `quench` figures for softness and warp. It is the smith's own, whatever the metal.
- **A work with a `quench`** is forged with its last blow, not finished: it is finished as it is lifted off a station, hard and showing a temper colour. A work without one is finished by its last blow.

Laying a blank on a station turns one of it into a piece. A piece nothing has been done to turns back into its blank once it is lifted cold. A name or anything else put on the blank stays on the piece and comes back with it.

## The Stations

`anneal:bloomery`, where ore becomes hot pieces, has [a page of its own](bloomery.md), and so has [the hearth's fire and fuel](hearth.md). The other three:

| Station | Use key | Attack key |
|---|---|---|
| `anneal:forge_hearth` | Lays fuel or a piece in. Then a side pulls the bellows, the top lifts it out | Breaks it, as any block |
| `anneal:quench_trough` | A bucket fills or empties it. Lays a piece over it; then a side is where the line is drawn, the top lifts the piece off | Ends the visit, then breaks it; nothing while the line is being drawn |
| `anneal:smiths_anvil` | Lays a piece on, lifts it off; held on a [plate](plates.md), turns it. With a [pattern](patterns.md) in the main hand, stands that at its foot | With a hammer (`#anneal:hammers`) in the main hand, one blow a press; with anything else, breaks it |

- A piece is carried in either hand, so the hammer can stay in the other.
- **Sneaking with an empty main hand** lifts the piece from any side of any station, whatever the off hand holds (`StationBlock.lifting`). With nothing there to lift, the click is the game's own. The press does nothing more while the key stays down (`StationBlock.usedSneaking`). It is the one gesture for every station of the pack, the bloomery included (`Liftable`).
- A use key held down lays a piece or lifts it off, never both in turn (`StationEntity.stillHeld`): one player's presses less than 6 ticks apart count as one. On a hearth's side, a key held on after laying a piece goes on to pull the bellows; one that laid fuel does not.
- Each of the three holds one piece in its block entity. **No heat is ever stepped by a tick**: only the hearth ticks on the server, for its [fuel](hearth.md#fuel). No hopper or pipe reaches a piece.
- **A machine that clicks as a player does,** such as Create's deployer, works none of the three and takes nothing from one (`StationBlock.machine`): metal can be lost by a hand on it, and only a player reads the word that comes first. It can break one, as any block. At the hearth and the bloomery it only [feeds the fire](bloomery.md#fuel-and-machines).
- Before any hand goes on a station it asks Heddle (`HeddleApi.actions().mayTouch`), so a visit in progress or a claim has the last word.
- The trough holds one bucket, and only of a fluid that a bath file names. A piece over it cools in air.
- Striking and quenching need survival mode, because Stint's visits do. In creative the anvil says so, and a hammer does not break it.

## A Visit to the Anvil

A visit is a Stint on a single-block target (`heddle:block`), begun by the first blow. It holds the anvil for that smith, and ends when the piece is finished, lost or lifted off, or when the smith walks off, stands idle, dies or logs out. **The piece, not the visit, holds what was done**, so ending one loses nothing and anyone may go on. The shipped target and sequence are `data/anneal/stint/target/smiths_anvil.json` and `data/anneal/stint/sequence/strike.json`; the step's one setting, `interval`, is the fewest ticks between two blows.

## The Plunge

A visit to the trough begins as a forged piece lies over a bath, whichever came last. Its sequence, `data/anneal/stint/sequence/quench.json`, has two steps open at once:

- `plunge`, an optional `stint:trace` of one stroke, done within 20 ticks. Its path source `anneal:plunge_line` runs straight down the open side that faces the smith; `from` and `to` are heights on the block. With a block against every side no visit begins, and the smith is told so (`Plunges.missing`).
- `quench`, the required `anneal:quench`. It holds the trough and passes once the line is drawn, the piece is lifted off or the smith leaves. A line not begun by then is skipped, and **the piece is as it was**.

**The first stroke is the only one.** Let go, looked away or too slow, the piece is in as far as the line came, and the smith is told why before what became of the piece (`Plunges.word`), unless it broke or a blow on an anvil has its own word to say. The attack key undoes nothing meanwhile: it neither ends the visit (`Visit.drawing`) nor breaks the trough, though Stint lets the one at a station break it (`Visit.guard`). A sneaking click with an empty main hand begins no stroke: it lifts the piece. A click beside a line not begun draws it anew, on the side the smith stands at. Turning to another station with it half drawn, or being moved away from the trough, is looking away too (`Plunges.turnedAway`). Only a logout, a death, another dimension or a server that stops leaves the piece as it was: none of them ever costs one.

The stroke over, the piece goes in (`Plunges.drawn`, `Piece.plunged`):

| Its colour as the smith began to draw | What the plunge does |
|---|---|
| In the metal's band that `hardens`, or as far from it as the bath `forgives` | Hard, by the bath's `hardness` |
| Under it | It stays as soft as it was |
| Over it | Hard, with a crack more; at the crack limit it breaks |

How straight the line was drawn is the trace's own score, and the rest is warp. A second quench adds its warp to the first. A hard piece shows its **temper colour**, the hottest it has been since the plunge; past the metal's `gone` its hardness is lost, and it wants the quench again.

## When a Piece Is Finished

A work without a `quench` is finished by its last blow, on the anvil. **Where that makes the blank of another work,** the piece goes on as that one (`Definitions.next`, `AnnealItems.goesOn`): the same metal, as hot as it is, with its cracks, its burning, its Purity and its name, and with its blows and heats counted anew. So a raw lump becomes a blade's piece under the hammer, and its smith reads whether it is hot enough for the next blow, and what is close to taking it. The word that it is at its burning limit goes on with it only if that is the next work's limit too; otherwise its smith is told again in time. The heat it brings is not counted among the new piece's. One with a `quench` is finished as it is lifted off any station hard and at a temper colour. Either way the work's `finish` runs on its result, then Heddle's `MadeEvent` is posted with the work's ID and the piece's **Forging** as its score: the smith's score times the metal's `best` for its Purity (`Reading.forging`). The line above the hotbar names both, in the same whole percent as the quale stores. What a listener leaves is what lies on the anvil or comes to the hand, nothing included.

## When Metal Is Lost

Only two things take a piece, and each is a player's own act on one already at a limit (a layer of ore in the bloomery burns away [by the same rule](bloomery.md#when-a-layer-is-lost)):

| Loss | Limit | Happens at | Shown before |
|---|---|---|---|
| Burnt | The work's `burn.limit` in ticks | A pull or a blow while it still burns, once the smith has been told in time | From `burn.warn`: smoke, a red tooltip line, a red line at each pull and blow and when it is lifted off |
| Broken | The work's `crack.limit` | The blow that makes that crack, or a plunge while too bright | From `crack.warn`: a red line at each such blow and as it is laid over the trough, a red tooltip line |

**Told in time** (`Piece.warned`, `Piece.taken`): at its limit a piece says so at the next pull, blow, laying down or lifting off. From that word there are always the ticks from `burn.warn` to `burn.limit` before a pull or a blow takes it. So a piece that burnt while nobody touched it is not taken by the next pull, and a bellows key held down leaves time to let go. The word is given once and goes with the piece for good, from hand to hand: a moment under white buys no more time, and another smith who takes over has the smoke, the sparks and the tooltip.

Time alone never takes a piece: at its burning limit it lies there, smoking, and lifting it out saves it. A crash, a logout, an unloaded chunk or a full pack takes nothing: with no room the piece stays on the station, and a station that is removed drops it once, whatever the game rule for block drops says.

## Never by Colour Alone

| Sign | Where |
|---|---|
| The tooltip names the colour and what it means ("Yellow: ready to strike", or too cold, or too hot), and the blows, heats, cracks and burning so far | The item |
| A note as the colour turns, higher for a hotter band | On a station, and in either hand |
| Sparks and a crackle while it burns | The same |
| A ring for a good blow, higher when hotter; a dull crack for a cold one | The anvil |
| A line above the hotbar: what it becomes and the blows so far, "Too cold now", cracks of how many and why | The anvil |
| A line above the hotbar: "Wait for Cherry red", "Now", "Too dull", and what the plunge made of it, with the cracks | The trough |
| A hiss, higher when hotter, and steam, more when hotter; a dull crack after it when the piece was too bright | The trough |

Every sound has a subtitle.

## Commands

| Command | Does |
|---|---|
| `/anneal setup` | A bloomery, a hearth, a trough of water and an anvil with the blade's pattern ahead of you; a hammer, 4 raw lumps, 8 blanks, ore, charcoal, coal, and flint and steel in your pack; and survival mode |
| `/anneal piece <work> [<degrees>]` | A piece of that work, at that heat or cold |
| `/anneal look` | What the **server** makes of the station you look at or the piece you hold |
| `/annealc look` | The same line, worked out by the **client** |

## Art and Sound Files

The author's own files replace these stand-ins; the bloomery's are on [its page](bloomery.md#art-and-sound-files) and the hearth's models on [its own](hearth.md#art-files). Paths are under `suite/anneal/src/main/resources/assets/anneal/`.

| File | Stands in now |
|---|---|
| `models/block/quench_trough.json` | The game's cauldron. The fluid and the piece are drawn at its rim |
| `models/block/smiths_anvil.json` | The game's anvil; a new shape also needs `SmithsAnvilBlock`'s outline changed |
| `models/item/smiths_hammer.json` | The iron axe's picture |
| `models/item/blade_blank.json` | The iron ingot's picture. Also what the hot piece looks like where its blank has [several works](patterns.md), until the first good blow; keep it pale, since the colour is laid over it |
| `models/item/plain_blade.json` | The iron sword's picture. Also what the hot blade looks like |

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
| `sounds/quench_water.ogg` | A plunge into water | `minecraft:block.fire.extinguish` |
| `sounds/quench_oil.ogg` | A plunge into oil | the same, lower |
| `sounds/finished.ogg` | The last blow, and lifting a finished work off | `minecraft:block.anvil.use` |
