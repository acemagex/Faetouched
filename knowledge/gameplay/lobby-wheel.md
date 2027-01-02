---
title: "The Lobby World: Choosing a World by the Door"
summary: "How a player picks a world or server in the castle: two orbs beside the door, each a wheel of pictures turned by hand, and a door of stars that fills with gold."
kind: proposal
status: draft
date: 2026-12-30
updated: 2027-01-01
depends_on:
  - knowledge/gameplay/lobby-world.md
relates_to:
  - knowledge/gameplay/diegetic-ui/library.md
  - suite/wicket/docs/index.md
  - suite/wicket/docs/door-of-stars.md
---

# The Lobby World: Choosing a World by the Door

One great door stands in the castle ([the lobby](lobby-world.md)). What it opens to is chosen on a wheel in the air beside it. The design is the author's (2026-12-30). Wicket builds it ([how](../../suite/wicket/docs/doorway.md)).

## In the Author's Words

> On either side of the door are two floating, semi-transparent orb buttons with text rendered above them labeled "Singleplayer" and "Multiplayer". When the player hovers over them, they highlight green and enlarge slightly. When right clicked, the button shrinks down to nothing, and a wheel menu, like the price is right wheel, grows out of it in it's place, displaying floating images of the world's thumbnail, with the text for the currently selected world above it. Scrolling the menu can be done by holding right click while looking at the menu, which grabs it, and moving the mouse up or down relative to the grab position. The menu has dampened momentum, so the player can flick the menu up or down reactively. The menu click sound plays whenever the focused world switches into the center area of the wheel. When the wheel's momentum reaches a small enough speed threshold and the mouse is no longer held, it smoothly snaps the nearest world to the dead center of the wheel. The menu can ALSO be scrolled by right or left clicking small floating semi-transparent arrows above the top or bottom of the wheel. Left clicking the selected world loads it. Left clicking a non-selected, but still visible on the wheel, world, quick-scrolls the wheel to that world. The wheel and menu only reverts to it's floating orb state if the player punches outside of the menu entirely, or if the other orb (multiplayer if singleplayer was selected) is opened. When the menu closes, all the elements shrink into the center of it and vanish. The text always moves with the elements, which all appear and disappear smoothly.

> The buttons for adding or deleting a world/server appear next to the wheel, on the left or right, as little floating plus and minus buttons. They only display their text when they are hovered.

And after they had played with it (2026-12-31):

> -The bubbles should have soft edges
>
> -The wheel should orient to the player when it appears
>
> -The currently selected world should have a gold outline on the frame, which animates when loading, and changes in some related way when loaded
>
> -There should be a button on the right of the wheel that allows you to navigate to your most recently played world automatically

> Also, when right or left clicking a menu, the player should punch like normal. When scrolling the wheel, right click should not be locked, it makes it feel less tangible. It should feel like they're spinning the wheel manually.

The wheel turns round and round: after the last world the first comes up again. With too few worlds to fill it, the other places stay empty, and no world shows twice.

## What Each Action Does

| The player | What happens |
|---|---|
| Looks at an orb | It turns green and grows a little |
| Right clicks an orb | It shrinks away, its wheel grows out of the same place and faces the player, and the other wheel closes |
| Holds right click on the wheel and looks up or down | The view turns as always, and the wheel turns with it: what was grabbed stays under the crosshair |
| Lets go while moving | The wheel runs on, slows down, and settles on the nearest world |
| Clicks an arrow, left or right | The wheel goes one world on |
| Left clicks a world beside the centre | The wheel turns to it quickly |
| Left clicks the world in the centre | It loads, and the door opens to it when it is ready. The gold about its picture shows both |
| Clicks the button on the right, left or right | The wheel turns to the world played last |
| Clicks plus | [The menu for a new world](lobby-new-world.md) grows in the wheel's place. For a server it is the game's normal screen |
| Clicks minus | The game's own question about deleting the one in the centre |
| Punches outside | Everything shrinks into the wheel's centre, and the orb is back |

A click sounds each time another world comes into the centre. Every click on an orb, the wheel or its buttons swings the player's arm.

## The Door Itself

The author chose its look from a [drawing that moves](../../prototypes/wicket-door-look/README.md) (2027-01-01). Wicket builds it ([how](../../suite/wicket/docs/door-of-stars.md)). Their words on the way there:

> The star whirlpool isn't bad, but the frame filling up in blocks isn't complex or smooth enough, and I want more effects integrated into the whirlpool as it loads.

> The look needs to be pixelated, like minecraft expects.

> The sunburst explosion at the end is not what I'd prefer, I think I'd like the gold swirl to continue swirling while filling up the frame completely, while the center of the starburst, in a similar organic swirling pattern, quickly accelerates while expanding, revealing the world behind.

- **A shut door is never black:** it is night blue, with gold as its second colour.
- **Nothing is seen through it, and nobody steps in,** until the middle of the whirl has opened.
- **A new world's door waits for all of its land,** however long that takes. It opens early only for a world that is stuck: once no new land has come for a whole minute, or after five minutes in all.
- **Under the world's name** is a slim bar with the percentage and what is being done.
- **After a way out** the land fades into the night, not into the dark.
- **The door that others see** in a joined world keeps its plain mist.

## Read Into It

These follow from the design without being said in it. The author can overrule each.

**Their later notes are read so:**

- **The bubbles** are the two orbs: glass that is densest near its rim and fades into nothing there. Arrows, plus, minus and the new button are flat signs and stay as they are.
- **The wheel turns once, as it opens,** to where the player stands. It stays so while they walk about, and everything on it turns along. From far to the side it turns 48 degrees at most: any more, and its words would reach into the wall.
- **The selected world** is the one in the centre: it always has an even gold outline, plain to see without a glow. The one the door leads to has a wider one with a glow about it, which goes along with it when the wheel is turned.
    - While it loads, that outline fills from below up both sides, as high as the gold on the door's frame, and a gleam runs round it.
    - Once the world is there, the whole outline is bright and swells and sinks calmly.
    - If it fails, the gold goes out with the door's, and the plain outline is back.
- **The button** is a small clock on the wheel of worlds, on the side towards the door. Its word, "Last played", shows only while it is looked at. It turns the wheel and loads nothing, which the author chose when asked (2026-12-31). While the world played last is in the centre already, it isn't there. Servers have none: the game doesn't note when one was played.
- **The arm** swings once for each press, also among the words, where a click does nothing. A button held down doesn't make it swing on.
- **The grip** goes on when the look leaves the wheel, up to 25 degrees beside it, so one long look turns it by several worlds. Farther away it slips out of the hand and runs on. Walking with the wheel in the hand turns it too.

**The rest of it:**

- The wheel opens with the world played last in the centre.
- Minus never deletes by itself: the game's question, with the world's name, comes first.
- The wheel stays open while a world loads. Choosing another one takes the first one's place.
- Renaming, editing and backing up stay in the normal lists, which Escape reaches.
- A server's name comes with what the normal list says about it: who is online, or that it can't be reached.
- The Singleplayer orb floats to the left of the door, the Multiplayer orb to the right. Plus and minus stand on the side of the wheel away from the door.
- Orbs, arrows, plus and minus all turn green and grow a little under the crosshair, and each word moves, grows and fades with its own part.
- The words of the world in the centre stand over the upper arrow.
- A left click on an orb doesn't open it. With the other wheel open it is a punch outside, which just closes that one; a right click opens the orb's own (the author's choice, 2027-01-01). Plus and minus take either button.
- Minecraft Realms is left out of the castle (the author's choice, 2027-01-01). The ordinary title still has it.
- A left click on a world that is still passing through the centre brings it to rest there, and only the next click loads it.
- A click on the world that is loading already does nothing, so a double click can't undo it.
- A click among the words or between the parts of the menu does nothing either; only one beside all of it closes it.
- Minus says no to the world that is open behind the door. A server that is chosen is given up first.
- The wheel has seven places at least, and shows about five at once.
- All movement goes by time, not by the game's ticks, so it is equally smooth at any frame rate. The speeds and sizes stand together in one place, to be tuned by feel.
