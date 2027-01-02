---
title: "Wicket: Back Through the Door, Both Ways"
summary: "From a joined world back into the castle while its door stands there, and from the castle back into a world just left: what stays open, what mods hear, what closes it."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/door/Vigil.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/Stands.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/Leaving.java
depends_on:
  - suite/wicket/docs/door.md
  - suite/wicket/docs/sessions.md
---

# Back Through the Door, Both Ways

Two steps lead back, and neither loads anything. For both the castle and the world stay open, one before the player and one behind the door. How the door in the world looks and when a step through it counts is on [its own page](free-door.md).

## From the World Into the Castle

**The castle lives on behind whoever came through its door** (`Beside`, stage `BEHIND`), and its door stands where they came out (`Stands`). Both end together, for good, when its owner

- is two blocks or more away from the door's opening (`Doorway.NEAR`), however they got there,
- goes to another dimension or dies,
- opens the world to others (LAN), since from then on it can't stand still for its owner alone,
- or when memory runs short, or the castle's line ends.

**One who walks back** (`Beside.goBack`) stands in the hall in the very next picture, and the living world is behind its door as it was before the first step. Their body stays over there (`Vigil.AWAY`): it can be hurt, a blow brings them back to it, and the castle's menu stops that world.

**A deadly blow is a death like any other then.** Half a heart is left only to somebody who has never been in the world since it was opened. Whoever dies over there is led to that world's own page of death, and its door is gone.

## From the Castle Into the World They Left

**"Save and Quit" leaves a world of one's own standing behind the castle's door** (`Beside.stepOut`), open with its server, its line and the player in it.

1. The save is written whole, and the game waits for that, before anything of the castle is joined. A game that is killed from then on has lost nothing.
2. The world's server sleeps as with the menu open: no tick, and nobody can be hurt (`Vigil.STANDS`).
3. The castle is joined. If it still lives behind the door, the player is simply in it again.
4. **Until the land fades, a step leads back in,** and the world goes on from where it stood.
5. Three seconds after they can walk the land fades, and from then on no step counts. When the fading is over, about a second later, the world is closed.

**Whoever has walked and is within two blocks of the castle's door holds it open.** One who only stands where they were put doesn't, or the world might never close by itself.

**Closed in order, and at once:** when another world is chosen, the game or the castle ends, memory runs short, or its line breaks. If that comes before the castle has the player, the world's last picture goes at once (`Leaving.lost`): they see the castle being joined, and come into it as from the title.

**The world is left in the way before 0.10.0,** closed first and with only its land behind the door, if it is open to others (LAN), its player is dead, or what waited for them isn't told yet. With less than 1.5 GB free its land isn't kept either.

## What Other Mods Hear

**A world stays the one that mods know for as long as it is open** (`Sessions.known`), wherever its player is. Its server tells each mod its data only once for each line, and it would be missing after a farewell.

| Moment | What is told |
|---|---|
| The first step into the world | Farewell to the castle, its land is gone, greeting in the world |
| Each step back, in both ways, and each step in again | The player has another body, as after a change of dimension |
| The world closes while its player is in the castle | Farewell to the world, its land is gone, greeting in the castle |

- **What mods send to the castle while they know the world** isn't sent, and what the castle's server tells them waits until the world is closed (`Guard`).
- **The castle can't change what the game has only once.** Joining a server puts its tags, settings, data maps and numbers of blocks in the place of the game's own, and a world that is open uses those. While one is, the castle's are left out (`Sessions.sparesTheWorld`). A mod that sends such things of its own while a player joins isn't covered; SpectreLib's are thrown away at the step back in.
- **EMI begins its book again** if it was still filling it at "Save and Quit" and the player steps back in (`OtherMods.emiReadsAgain`). It reads for some seven seconds after one comes into a world, on a thread of its own, and until the castle is there the game has no land to ask. In the whole pack it then lacked 30,000 of 109,000 recipes, or broke off. In an ordinary start the next world has it read everything anew; here none comes.
- **What a server tells a mod while two sessions are open** is heard on the game's own thread, in its session (`Guard.waits`). Just Enough Structures 1.4.1 asks for the player on the line's thread. On the way back the game has none for a moment, so NeoForge threw and the world's line was cut, and its last picture stood for 90 s.
- **What the world still had to say** as the player leaves is heard in the world and not in the castle (`Sessions.finish`).

## What Was Tried

By `prototypes/wicket-title/run.js`, 2027-01-01, in the small game, and `door` in the whole pack too:

| Part | What it plays |
|---|---|
| `door back` | Back and in again, gone two blocks away, hurt and killed from the castle, another world chosen, the menu |
| `door stand` | Back in after "Save and Quit", with the castle closed and still open, faded, held open, another world chosen, the world opened to others, the game closed while the castle is being joined, and the save as a killed game leaves it |
| `door cut` | The moment on the way back in which the game has no player: a message that asks for one, and in another world its line cut. Then a third world, as ever |
| `door` | A world that was walked out of and stepped back into in both ways leaves the save, the settings and the chat of an ordinary opening |

**In the whole pack:**

- After "Save and Quit" the player is back in the hall in 2.8 to 4.2 s (three times; at most 5 are allowed).
- No picture takes longer than 100 ms in the seconds after a step back in, though EMI reads again. After the first step some do, the longest 0.25 to 0.55 s: JEI starts then, and the [item groups](sessions.md#the-item-groups-at-the-step) are built. The second time these are ready.

## Not Tried Yet

- How long it takes to let the castle go in the whole pack, now that it can fall into play.
- Whether JEI's start could come before the first step. For the item groups it gained nothing.
- Whether it is Just Enough Structures that has EMI begin again by itself, some 70 to 130 ms after a step back in. It fits: whoever leaves a world within two seconds finds 3,919 of 109,270 recipes missing, that mod took 0 ms in every such list and in no full one, and EMI read again once they were back in the world. It cost no slow picture.
- **A world with settings of its own for a SpectreLib mod** (Comforts): a file in the world's `serverconfig` folder. After a step back in it goes on with the settings for all worlds until it is opened anew, since the castle's are thrown away with the world's (`OtherMods.forgetTheCastlesSettings`). The file stays as it is.
- Going back to a castle from a server. The castle ends before a server is joined.
