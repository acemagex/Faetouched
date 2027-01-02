---
title: "Wicket: the Waking Screen and the Castle's Menu"
summary: "The castle by night that lights up window by window, the menu in the castle, where the title's other buttons went, which mods stay out, what a picture costs."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/picture/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/WakingScreen.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/CastleMenu.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Backdrop.java
depends_on:
  - suite/wicket/docs/index.md
---

# The Waking Screen

A castle by night on a lake, in drifting mist. Its 35 windows light up one after the other, tower by tower and at last the rose window and the gate, and a small light flies from each to the next and wakes it. Below stand "The castle is waking...", what is being done, and what Escape does.

**What it shows of the progress** (`picture.Rise`). The castle says how far it is in jumps, stands still, and may begin anew. The picture never goes back and never jumps: it catches up in about a second. While nothing new is heard it creeps on, by a tenth at most, and never to the end. The mist, the water, the stars and the small light move by the clock alone. After a hitch everything goes on from where it stood.

**Escape** leads to the game's ordinary title, and the line at the foot says so (in a corner where the picture leaves no room for it below the words): at the start of the game, after leaving a world, and on the way in as long as it works (`paint(..., escape)`). A narrator reads it with the title.

**The last window** is lit when the progress is 1. The picture needs one to three seconds to get there, so [the way in](castle.md#the-way-in) waits for it. `WakingScreen.shown()` says how far the picture is. Then the words fade, and the picture melts into the real castle, which stands where the painted one does; the mist alone (`Night.haze`) stays a little longer.

# The Castle's Menu

Worlds, Multiplayer, Options, Mods and Quit, each the game's own screen, and Escape leads from there back to the menu. With no world saved, "Worlds" opens the making of one, as the game does everywhere, and "Cancel" there leads back into the room. The room stays in sight behind night and mist. A small window beside each row lights up when the row is chosen: the keys choose, and so does the mouse by moving onto a row, so never two are lit. A player who may not play with others sees that row dark, with the title's own words for the reason.

## What Else the Title Offers

| On the pack's title | Whose | From the castle |
|---|---|---|
| Globe, figure, the line with the copyright | Minecraft | Options: Language, Accessibility Settings, Credits & Attribution |
| The green gem on "Mods" | NeoForge: a mod has a newer version | Mods: the list marks them |
| Goggles | Create: its settings, a word on its creators | Mods, Create, Config |
| Grey cogwheel | Supplementaries: its settings | Mods, Supplementaries, Config |
| White gear | Dungeon Config: the settings of the mods built on it | Ctrl + K anywhere, or Mods, the mod, Config |
| Minecraft Realms | Minecraft | **Nowhere.** The ordinary title still has it |

Some mods also wait for the first title to do a part of their own start, and KubeJS shows its start-up errors in its place. That is a matter of the way in, not of these screens.

# Where to Change the Look

No picture file is needed: `picture.Painting` paints everything once, when the first picture is drawn. It is a placeholder, and the final picture is the author's. A castle that brings [a picture of its own](castle-file.md#its-picture) is shown in that one, with the same mist, words and menu.

| What | Where |
|---|---|
| The castle, tower by tower; its colours | `Painting.build()`; the lists of six tones at the top |
| The windows and their order | `Lights.ORDER`: a window drawn elsewhere moves its light with it |
| Where the water begins, where the words stand | `Night.SHORE`, `Night.WORDS` |
| Mist: height, grain, speed, colour, thickness | The calls of `Night.mist` |
| How fast the picture catches up, how far it runs ahead | `Rise.EASE`, `Rise.AHEAD`, `Rise.PATIENCE` |
| The rows: width, height, distance; how fast a window lights up | The constants of `CastleMenu` |
| The words | `wicket.waking.*` and `wicket.menu.*` in the language file |

**Sound:** none yet. One for each window that lights up belongs in `WakingScreen.paint`, a hum for the whole of it in `added()` and `removed()`, and one for a row in `CastleMenu.Row.playDownSound`, which plays the game's click today.

# Other Mods

- **FancyMenu** changes only screens that `config/fancymenu/customizablemenus.txt` names, and neither is in it. Its own background comes in where a screen draws the game's (`renderBackground` of `Screen`), which these two never do.
- **Drippy Loading Screen** draws the game's loading overlay alone. That one fades out over whatever screen is there, so it fades into the picture.

# What a Picture Costs

Three sheets are kept on the graphics card, under one megabyte together. A picture is 15 draws with 250 to 500 patches, and no texture, particle or list is made for it.

| At 1280x720 | Processor | Graphics card | Both beside the pack's menu mods, Sodium and Iris |
|---|---|---|---|
| Waking screen | 0.1 to 0.3 ms | 0.95 ms | 0.1 to 0.2 ms, 1.3 ms |
| Menu, with the whole castle behind it | 0.2 to 0.25 ms | 1.5 ms | 0.3 ms, 2.3 ms |
| The game's own title | 0.25 to 0.6 ms | 0.8 ms | 0.3 to 0.6 ms, 3.1 ms |

One computer, 2026-12-30, the mean of 300 pictures, twice each by turns. A picture of the waking screen makes 19 to 25 KB of memory anew, one of the title 57 to 71 KB. Over a room the menu draws the mist alone, which was not measured.

# Tests

`RiseTest`, `LightsTest` and `NightTest` need no game: the order of the windows, never back, still moving in every second of a standstill, the end, no leap after a hitch, the same on slow and fast screens, and how much is drawn. [The trial](../../../prototypes/wicket-waking/README.md) looks at both screens in a small client, alone and beside the mods above.
