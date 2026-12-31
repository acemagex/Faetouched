---
title: "Wicket: the Doorway and the Pictures Beside It"
summary: "What the player sees of the castle's door: the framed worlds and servers, the light that rises while one loads, the world behind the door, and the step through."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/**
  - suite/wicket/src/main/resources/wicket.doorway.mixins.json
  - suite/wicket/src/main/resources/assets/wicket/shaders/core/doorway.*
depends_on:
  - suite/wicket/docs/door.md
---

# The Doorway and the Pictures Beside It

One great door in the castle's wall, and beside it every world and server of the player as a framed picture (the author's choice, 2026-12-30). A click on a picture chooses it, and the door begins to open to it. This half of the door shows and asks; [the other half](door.md) opens worlds. All that the two know of each other is `client.door.Beyond`.

**Not connected yet:** Wicket names neither `Doorstep.listen`, `Frame.build` nor `wicket.doorway.mixins.json`, since the other half doesn't answer `Beyond` yet.

## What the Player Does

| They | What happens |
|---|---|
| Look at a picture | Words beside it, as the game's own list has them. A world: folder, when it was played last, its mode and version. A server: its greeting, how many play there and some of their names |
| Click it (either button) | It is chosen, and the light in the door begins to rise. A button held down counts once |
| Click the chosen one again | It is given up, and the door goes dark |
| Click an arrow, or turn the wheel at a wall with more than one page | The next or last page. A page holds five pictures |
| Click an empty frame | The game's own screen for a new world or a new server |
| Walk into the open door | They step through |
| Walk into the closed door | Nothing: a shallow, dark niche |

- **Order:** the worlds as in the game's list, the last played first and beside the door. The servers as the player has sorted them.
- **What can't be opened** (a world of a newer version, a server while online play is not allowed) is dimmed and says why.
- **If there is no door in this run,** the pictures still work. The line over the door says why, and a click opens the world as ever.
- **The game's own reader** says the words of whatever is looked at.
- **The game's warning** about online play comes before the first server, until the player switches it off there.

**Over the door** stands the name of what is chosen, and under it what is being done, that one may step through, or why it failed.

## What the Door Shows

`Opening` decides it, and plain tests cover it.

| State of the other half | The door |
|---|---|
| Nothing chosen | Dark |
| Loading | Warm light rises from the sill with the real progress, and never falls back. It follows gently, as on [the waking screen](screens.md), and creeps on a little when nothing is said |
| Ready | The light fills it, then thins until the world behind is clear. Only then does the step count |
| Ready, but nothing to show (a server without Wicket) | Pale mist. The step leads to the game's own way of joining |
| Failed | The light dies |

## The World Behind It

Before each picture of the castle, `Sight` draws the other world with the game's own renderer, from where the player's eye would be if the door were one place. That picture has the window's size, or the share of it that the other half names, and each point of the doorway shows its own spot of it (`shaders/core/doorway.*`). So the door needs no portal of another mod.

- **Nothing between the eye and the door over there is drawn:** the near plane is laid into the door.
- **While a world loads it is drawn all the time,** since the game builds land only where it draws. Once it is ready, only while the door is in view.
- **The opening is drawn as a shallow box,** not as a flat plane, so an eye right in the plane still sees it.
- **Immersive Portals** hangs its own work round each picture of a world. `Portals` does the same round this one. It finds those parts by name at the start of the game; if one is missing, there is no door in that run, and the log says so.

**The step** (`Crossing`) counts when the eye is in the niche. The player goes on over there where, how and as fast as they walked. They walk the last bit themselves, so nobody ends in a wall, and the view makes up what was missing within a quarter of a second.

## Reading the Lists

- **The worlds are never read while one is open or closing.** To see whether a world is taken, the game opens its lock file and closes it again. For a save that this game itself holds, that throws, and the game's own list then leaves the world out. On Linux it would even give up the lock.
- **They are read again** when one of the game's screens closes, since a world may have been renamed or deleted there.
- **No server hears anything before the player looks at that wall.** Then all are asked, and again after 30 seconds at the earliest.
- **Pictures** are the save's `icon.png` and the server's icon, 64 by 64 as in the game.

## Placeholders

The castle's look is the author's. These are stand-ins: the stones round the door (`doorway.Frame`), the frames, the colours of light and words (constants in `Gallery` and `doorway.fsh`), and the click, which is the game's own button sound. No file of art or sound is used.

## Not Tried Yet

- The step through, and all of this with the whole pack or a shader pack.
- Worlds on the local network: the game's list finds them, these walls don't.
- A server that is joined through the door.

[The trial](../../../prototypes/wicket-doorway/README.md) plays it in a small test game.
