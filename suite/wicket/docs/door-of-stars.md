---
title: "Wicket: the Stars and the Gold of the Castle's Door"
summary: "What the castle's door looks like: a night with stars while it is shut, a whirl and rising gold while a world loads, and how its middle opens onto it."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/Opening.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/Whirl.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/Lintel.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/Stars.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/Pane.java
depends_on:
  - suite/wicket/docs/doorway.md
  - knowledge/gameplay/lobby-wheel.md
---

# The Stars and the Gold of the Castle's Door

The great door is never black. Shut, it is a deep blue night. While a world loads, its stars are drawn into a whirl, and gold climbs the stones about it. Then the gold fills the opening, and the middle of the whirl opens onto that world. The look is the author's ([their words](../../../knowledge/gameplay/lobby-wheel.md#the-door-itself)), and a [drawing of it](../../../prototypes/wicket-door-look/index.html) runs in any browser. The orbs, the wheels, the world behind the door and the step are on [the doorway's page](doorway.md).

## What the Door Shows

`Opening` decides it from what the other half says (`client.door.Beyond`), and plain tests cover it.

| State of the other half | The opening | The stones about it |
|---|---|---|
| Nothing chosen | A night whose stars drift and twinkle. Nothing is seen behind it, and nobody can step in | Dark grooves: two strands that wind about each other |
| Loading | The stars circle faster and are pulled in, gold dust and comets come into the whirl, and its heart glows. All of it follows the real progress | Gold runs up the strands from both feet to the middle of the top, as high as the world has come |
| Ready | Gold spreads over all of it and goes on turning. Then the middle tears open in the same whirl and grows, faster and faster, until the world is seen in all of it. A few sparks go on drifting before it | All gold, with sparks |
| Ready, but nothing to show (a server) | The same, with pale mist behind it. The step leads to the game's own way of joining | The same |
| Another one is chosen, or none | What was open closes the way it opened, within half a second, and the whirl slows down | The gold runs back down the strands as quickly, and begins anew at the sill |
| Failed | The same, and the whirl dies away to the night | The gold sinks, more slowly |
| The player has just come out of it | Open from the first picture on. The land fades into the night within a second | All gold, and it goes with the land |

- **The step counts from `WIDE` on,** when the hole is as high as a player: about two seconds after the gold is full. So nobody is put into a world that they haven't seen.
- **The progress is never turned back** for one and the same world, and the last bit of it belongs to the moment at which the world is really there. In between it goes on gently, as on [the waking screen](screens.md).
- **The land that was left** stands for as long as the other half says (`Beyond.left`). A step back into it counts while `Beyond.mayStepBack` allows it, and for whoever arrives in the niche only once they have come out of it. `Beyond.nearTheDoor` tells the other half whether the player is within two blocks, and `Beyond.faded` that the land is covered.

**Over the door** stands the name of what was chosen, under it a slim gold bar, and under that what is being done and how far it has come in percent. The bar and the gold on the stones show the same number. `Lintel` hangs all of it over the frame for whoever stands far enough away, and lower the closer they come. Where they hang before the gold they have a dark plate behind them, as the game's own name tags do. From where one arrives the whole frame is in view at the game's own field of view, and all of it over the frame (`LintelTest`); from right before the door one looks up to it.

## How It Is Made

**One small picture, twenty times a second.** `Stars` paints night, whirl, gold and frame into a picture of 96 by 106 points, 16 to a block, with one shader (`shaders/core/stars.fsh`). That is as coarse as the game's own textures, and it ends in a few set colours. It costs the same however large the window is and however near one stands.

| Where the picture goes | How |
|---|---|
| Its middle, into the opening | `Pane` draws the opening as a shallow box. Each point of it shows what the eye's way to it meets in the plane of the door (`doorway.fsh`), so the night lies flat in the frame and its edges meet those of the stones |
| The rest, over the stones | A thin sheet over each block's face about the opening (`leaf.fsh`), only where a whole face of stone is. In a castle whose owner has built there, nothing hangs in the air |

- **Nothing but a few sparks is painted where the world is to be seen.** There the picture has no colour, and `Pane` lets the finely drawn world through. So the world itself is never coarse.
- **Its colours are multiplied already** by how much there is of them. So one picture can hold both what covers (gold, the grooves) and what only adds light (the glow about the gold).
- **The sums are kept outside the shader.** How far the whirl has turned and how far the stars have been pulled in grow faster and faster with the progress. `Whirl` adds them up: a shader that multiplied the time by the speed would leap with every change of it. They begin anew where the picture is the same again, since a float gets coarse in the long run.
- **With a shader pack** the door and its gold are drawn once the pack's picture is done, as [the rest of the doorway](doorway.md#the-world-behind-it).
- **A door that [stands free](free-door.md)** in a joined world has none of this: whoever came by it sees the hall, everybody else mist.

## Tuning It

| What | Where |
|---|---|
| How long the door takes to open, when its middle tears, from when on one may step through, how fast the gold runs down | The constants at the top of `Opening` |
| How fast the whirl turns and the stars fall | `Whirl.turning`, `Whirl.falling` |
| The colours, the strands, the arms of the whirl, how bright each part is | `stars.fsh`. Try it in the drawing first: its shader has the same parts under the same names |
| The words and the bar | `Feel.OVER_*`, `Feel.BAR*` |

## Placeholders

The frame's strands and colours are drawn by the shader, over the blocks of [the castle's file](castle.md). No file of art is used. Somebody's own castle that was saved before 0.10.1 has two stairs in the upper corners of the opening: the gold stays off them.
