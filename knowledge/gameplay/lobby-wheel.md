---
title: "The Lobby World: Choosing a World by the Door"
summary: "How a player picks a world or server in the castle: two floating orbs beside the door, each opening into a wheel of thumbnails that is grabbed, flicked and clicked."
kind: proposal
status: draft
date: 2026-12-30
updated: 2026-12-30
depends_on:
  - knowledge/gameplay/lobby-world.md
relates_to:
  - knowledge/gameplay/diegetic-ui/library.md
  - suite/wicket/docs/index.md
---

# The Lobby World: Choosing a World by the Door

One great door stands in the castle ([the lobby](lobby-world.md)). What it opens to is chosen on a wheel in the air beside it. The design is the author's (2026-12-30). Wicket builds it ([how](../../suite/wicket/docs/doorway.md)).

## In the Author's Words

> On either side of the door are two floating, semi-transparent orb buttons with text rendered above them labeled "Singleplayer" and "Multiplayer". When the player hovers over them, they highlight green and enlarge slightly. When right clicked, the button shrinks down to nothing, and a wheel menu, like the price is right wheel, grows out of it in it's place, displaying floating images of the world's thumbnail, with the text for the currently selected world above it. Scrolling the menu can be done by holding right click while looking at the menu, which grabs it, and moving the mouse up or down relative to the grab position. The menu has dampened momentum, so the player can flick the menu up or down reactively. The menu click sound plays whenever the focused world switches into the center area of the wheel. When the wheel's momentum reaches a small enough speed threshold and the mouse is no longer held, it smoothly snaps the nearest world to the dead center of the wheel. The menu can ALSO be scrolled by right or left clicking small floating semi-transparent arrows above the top or bottom of the wheel. Left clicking the selected world loads it. Left clicking a non-selected, but still visible on the wheel, world, quick-scrolls the wheel to that world. The wheel and menu only reverts to it's floating orb state if the player punches outside of the menu entirely, or if the other orb (multiplayer if singleplayer was selected) is opened. When the menu closes, all the elements shrink into the center of it and vanish. The text always moves with the elements, which all appear and disappear smoothly.

> The buttons for adding or deleting a world/server appear next to the wheel, on the left or right, as little floating plus and minus buttons. They only display their text when they are hovered.

The wheel turns round and round: after the last world the first comes up again. With too few worlds to fill it, the other places stay empty, and no world shows twice.

## What Each Action Does

| The player | What happens |
|---|---|
| Looks at an orb | It turns green and grows a little |
| Right clicks an orb | It shrinks away, its wheel grows out of the same place, and the other wheel closes |
| Holds right click on the wheel and moves the mouse | The wheel follows the mouse, up or down from where it was grabbed |
| Lets go while moving | The wheel runs on, slows down, and settles on the nearest world |
| Clicks an arrow, left or right | The wheel goes one world on |
| Left clicks a world beside the centre | The wheel turns to it quickly |
| Left clicks the world in the centre | It loads, and the door opens to it when it is ready |
| Clicks plus | The game's normal screen for a new world or a new server |
| Clicks minus | The game's own question about deleting the one in the centre |
| Punches outside | Everything shrinks into the wheel's centre, and the orb is back |

A click sounds each time another world comes into the centre.

## Read Into It

These follow from the design without being said in it. The author can overrule each.

- While the wheel is held, the player's view stands still.
- The wheel opens with the world played last in the centre.
- Minus never deletes by itself: the game's question, with the world's name, comes first.
- The wheel stays open while a world loads. Choosing another one takes the first one's place.
- Renaming, editing and backing up stay in the normal lists, which Escape reaches.
- A server's name comes with what the normal list says about it: who is online, or that it can't be reached.
- The Singleplayer orb floats to the left of the door, the Multiplayer orb to the right. Plus and minus stand on the side of the wheel away from the door.
- Orbs, arrows, plus and minus all turn green and grow a little under the crosshair, and each word moves, grows and fades with its own part.
- The words of the world in the centre stand over the upper arrow.
- A left click on an orb doesn't open it. With the other wheel open it is a punch outside, which closes that one. Plus and minus take either button.
- A left click on a world that is still passing through the centre brings it to rest there, and only the next click loads it.
- A click on the world that is loading already does nothing, so a double click can't undo it.
- A click among the words or between the parts of the menu does nothing either; only one beside all of it closes it.
- Minus says no to the world that is open behind the door. A server that is chosen is given up first.
- The wheel has seven places at least, and shows about five at once.
- All movement goes by time, not by the game's ticks, so it is equally smooth at any frame rate. The speeds and sizes stand together in one place, to be tuned by feel.
