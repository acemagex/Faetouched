---
title: "Stint: Words Beside the Work"
summary: "The short words a survival player reads beside a workpiece: which work shows which words, where they stand, and their client settings."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/client/BesideWork.java
  - suite/stint/src/main/java/dev/acemagex/stint/client/WordPlace.java
depends_on:
  - suite/stint/docs/carving-and-tracing.md
---
# Words Beside the Work (`0.22.0`)

Short words stand just right of the work a survival player has clicked, and are gone once they have done what the words say. Stint shows them for every mod built on it, so a consumer adds none of its own for these.

**Who only looks past reads nothing** (`0.33.0`). The words show to a player

- **who has clicked it,** with either button, or looks closer at a piece on a tracing table, until they have looked away for 3 seconds ([Heddle's rule](../../heddle/docs/station-words.md)). What was last said stands on beside the work for that long. One's own work is no exception: whoever comes back to it reads nothing before the next click;
- **who holds the tool it asks for:** they read at a look that a right-click starts it or goes on, and nothing else. A piece that asks for no tool, or whose rule this client can't read, waits for the click. So does one that several target files would take with different tools, since none is told then: give each file its [`placed_from` or `pattern`](data-formats-crafts.md#which-workpieces-a-target-file-is-for).

| The work | The words |
|---|---|
| Any of the next three that a player may begin or go on with, while they hold something else than the tool it asks for (`0.24.0`) | The `reason` its `needs` gives, such as "Take a drawknife to it" |
| A whole workpiece with no stint on it that a target file is for | Right-click to start |
| One placed from an item and chipped, or put down half worked; a workpiece whose stint nobody is at; blocks whose carving nobody is at; one's own work whose carving comes next and has not begun | Right-click to go on |
| A carving this player is at, until they have changed the chip once | Sneak and scroll to change the chip |
| A piece on a [tracing table](tracing-table.md) (`0.31.0`) | Trace this side; look closer, until they have once; this side is done; every side is done; take it off the table, while they sneak with an empty hand |
| Work somebody else is at; a workpiece used up or ruined; one that no target file is for; a piece the click would lift off instead; blocks of the world with no carving begun | None: a client is not told which blocks a target file is for |

- They are drawn on the screen at the place where the work is seen (`BesideWork`, `WordPlace`), so nothing in the world covers them; never over the crosshair and never off the screen. With the work all around the player they stand by the crosshair. The [diegetic UI rules](../../../knowledge/gameplay/diegetic-ui/index.md) ask for both. Helve draws its own words the same way; Stint does not depend on Helve.
- `WorkWords` has the rules, `BesideWork` what the player has clicked, `ToolInHand` whether the tool fits.
- What a right-click does on a workpiece with no stint, the server says (`Workpiece.Next`): it goes with the piece's block data, so after a `/reload` a piece is told anew when it changes or its chunk is sent again. In adventure mode nothing stands, since no stint can begin.
- A key other than the right button is called by its name.
- `config/stint-client.toml`: `words.show` switches them off (the chip's name then stands over the hotbar), and `words.chip_known` is what the game sets once the player has changed the chip, in any world.
