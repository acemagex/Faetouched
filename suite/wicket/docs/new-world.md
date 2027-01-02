---
title: "Wicket: a New World in the Wheel's Place"
summary: "How a new world is named, set, looked at and made in the castle, on the game's own page that is never shown, with World Preview's map in the middle where a mod vouches for it."
kind: spec
status: active
updated: 2026-12-31
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/newworld/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/NewWorld.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/Board.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/Wish.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/Line.java
depends_on:
  - suite/wicket/docs/doorway.md
  - knowledge/gameplay/lobby-new-world.md
---

# A New World in the Wheel's Place

Plus on the wheel of worlds has the wheel shrink into its middle, and the menu for a new world grows out of it ([the design](../../../knowledge/gameplay/lobby-new-world.md)). It stands upright before its reader, as far out as the wheel's buttons, and turns green, grows, sounds and is clicked as those are. The farther away it is read from, the larger it is, up to a limit (`Board`): wider, it would reach into the way through the door. With a map it is then as high as the wheel between its arrows.

## Behind It Stands the Game's Own Page

`Making` makes the game's page for a new world (`CreateWorldScreen`), gives it everything a page gets, and never shows it. What the player picks is written into it, and its own button makes the world.

**Keep it that way.** Other mods hang on this page and on what its button calls: the usual difficulty, their own settings, their marks for a new world, World Preview's map. Making a world without the page is shorter, and would leave all of them out without a word.

| Class | What it does |
|---|---|
| `client.newworld.Reading` | Reads the game's data for a new world on [Wicket's own thread](door.md#how-a-world-opens), so the castle goes on. Its log names three item tags of Wall-Jump as missing where an opened world doesn't: the page reads without that mod's optional pack `walljump/enchantments`, as the game's own page does, and a world that opens brings it in |
| `client.newworld.Making` | Closes, reads, keeps the page, makes the world, or shows the page |
| `client.newworld.Typing` | A line that takes the keys: while somebody types, no key walks or opens anything |
| `client.newworld.Land` | World Preview's map, drawn into a picture for the room |
| `doorway.Board` | Where the parts are, and which one is looked at |
| `doorway.Wish` | What was picked, and what the game makes of it |
| `client.doorway.NewWorld` | The menu: all of these together, drawn |

- **What waits behind the door is given up first,** at the click on plus and not at "Make it". Before there is a page or a map, the game reads all its data anew, and many mods remember the data read last once for the whole game: KubeJS the registries of its scripts, others their own lists. A world that went on waiting would go on with what isn't its own. Closed, it is saved as after playing. A quiet World Preview doesn't change this, since the reading comes before its map.
- **Everything can be picked at once,** while the data is still read. Only "Make it" and the three dots wait for it.
- **The page hears of name, kind of game, difficulty and commands only at the end.** World Preview works out its whole map anew after any change on the page. Only the seed goes there at once, when the typing ends or rests for 0.9 seconds (`PAUSE_MS`).
- **What another mod sets as the usual value** is taken over from the page, unless the player has picked something else by then.
- **Back to the wheel** keeps what was picked and read. Another world or server that is chosen ends it, and the page is closed as usual, so mods can tidy up.
- **None of the game's loading pages is seen** while the world is made. A question the game has, such as one about experimental settings, does come up. A "no" to it leads to the game's page, with everything that was picked.
- **Nothing else is opened while data is read.** Another world or server that is chosen waits for the end of it, and so do the game's own lists of worlds and servers (`NewWorld.opening`), from which one can be opened without the door. The line over the door says what is waited for.
- **The new world** is chosen like any other, and the wheel turns to it as soon as the list knows it.
- **The three dots** show that page with everything that was picked. Its lines for the name and the seed are filled in by hand, since the page writes them only once, when it is built.
- **With no way through the door** in this run, plus opens the game's page as ever.

## The Map

The map is [World Preview](https://modrinth.com/mod/world-preview-neoforged-unofficial)'s own, with its colours, its settings and its words. The mod hangs a tab on the game's page, and its map is a widget of the game's kind. So `Land` needs two names of that mod, and nothing in it is changed or copied: the tab is chosen as a click would, and the map draws itself, into a picture of its own instead of the window.

- **Only where a mod vouches for it.** By itself World Preview's map is wrong for most lands of a modpack. A mod that mends it sends Wicket a message of NeoForge's (`InterModComms`, method `true_map`). Without World Preview or without that word, the menu has no map: the rest moves together, and from close up it is a fifth larger. It never shows a wrong one. The same goes for a map that fails while it is shown.
- **"Make it" waits for a map that is still being read,** since many mods remember the data read last. The message can carry a `BooleanSupplier` that says whether such a reading goes on, also for a map that was put away since. With any other content nobody waits.
- **An empty seed line** says "any", and the page gets a seed all the same. So the land that is shown is the land that is made.
- **What is looked at** has its name under the map: a biome, or a structure where World Preview's settings show those.
- **Held with either button,** the map is dragged with the look. A click brings out the biome under it, as on World Preview's page.
- **It is drawn 25 times a second at most,** and only while the menu is there.
- **The map is put away** before the world is made, when another one is chosen and with the castle, and with it the server that World Preview keeps for it.

## Placeholders

The kinds of game, the difficulties and the commands are shown by the game's own pictures (a pickaxe, grass, a hardcore heart, a poppy, three swords, a slash). The die, the arrow, the three dots, the frame and the plate of "Make it" are plain shapes, and the colours are constants in `NewWorld`. No file of art is used.

## Not Tried Yet

- Letters that are put together by an input method (Chinese, Japanese, Korean).
- A page for a new world that another mod has replaced by its own.
- World Preview with its maps kept in files (its setting `cacheInNew`, off by default).

[The trial](../../../prototypes/wicket-doorway/README.md) plays it, and holds the map against the worlds made from it.
