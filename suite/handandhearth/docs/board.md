---
title: "Hand and Hearth: The Pattern Board"
summary: "Six patterns on pegs for a station within 3 blocks: hang up, pick, take down; which station it serves, what happens as it breaks or moves, its art files."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/board/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/client/ServedOutline.java
depends_on:
  - suite/heddle/docs/patterns.md
  - suite/helve/docs/index.md
---

# The Pattern Board (0.10.0)

A thin upright board (`handandhearth:pattern_board`) with six pegs, three side by side in two rows. Patterns hang on it, and a click on one picks it for a station nearby. Set against the side of a block it hangs there; set on anything else it stands on feet of its own, in the middle of its block. It needs no support afterwards.

It is no station: it has no file, no clock and no process, and no hopper or pipe reaches it. Each peg is a part of [Helve](../../helve/docs/index.md)'s.

## By Hand

The use key, on a peg:

| The player | Then |
|---|---|
| Holds a pattern, and the peg is free | One of it hangs there. Before the click it shows there as a ghost |
| Clicks a pattern, whatever they hold | It is picked. It comes forward with its top toward them, larger than the others by 40%, and the one picked before hangs flat again. The station is outlined for a moment |
| Clicks the picked one again | Nothing changes |
| Sneaks and clicks a pattern with an empty main hand | They take it down. If it was picked, the station has none any more |

- **Only a pattern that a station within reach goes by can be hung up.** With none near, the board says so, and what hangs there already stays and can be taken down.
- **Words** are its name, and what it is picked for or that no station near goes by it. They show once the board is [accessed](../../heddle/docs/station-words.md), never at a glance.
- **Claims** are asked for all three acts. Taking down the picked one, or picking it for another station, also asks the station that goes by it, so nobody takes it from under a smith at work.

## Which Station

The nearest one within 3 blocks along each axis that goes by this pattern. Of two equally near it is the one more to the left, for somebody who looks at the board. Whoever sets the board up sees the station outlined.

The station alone [remembers what was picked](../../heddle/docs/patterns.md), and the board saves only what hangs there. Each tick it asks the station it knows, and once a second it looks around for one that goes by something here, so after a restart it shows the pick again within a second.

## Broken or Moved

- Broken, blown up or replaced, each pattern falls once, and the station goes by none of them any more. Work already begun there goes on. A command that clears a chest first (`/setblock`, `/fill`, `/clone … move`) clears the board too, and nothing falls.
- A machine such as a Create contraption carries it with its patterns. On the way it can't be clicked, and where it arrives nothing is picked, unless its station came along and both are back where they stood.

## Art Files

Under `suite/handandhearth/src/main/resources/assets/handandhearth/`. Both models use the game's own pictures for now.

| File | Is |
|---|---|
| `models/block/pattern_board.json` | The board on a wall: 2 pixels deep, at the back of its block |
| `models/block/pattern_board_standing.json` | The board on its feet: in the middle of its block. The item shows this one |

The pegs are at the left, the middle and the right, 5 pixels apart, and their patterns are centred 11.8 and 4.8 pixels above the floor (`Pegs`). The sounds are the game's item frame: `minecraft:entity.item_frame.add_item` and `remove_item`.
