# Wicket

The game starts in a castle to walk in instead of the title menu, on a server of its own that starts and ends with the game. NeoForge 1.21.1 (`wicket`, package `dev.acemagex.wicket`, version `0.15.0`, MIT).

**Status:** being built, and off as shipped. The castle's server, a first draft of the castle on its lake, the flight into it at the start of the game, and its door to the player's worlds are here. See what is not tried yet: [the server](docs/index.md#not-tried-yet), [the castle and the flight](docs/castle.md#not-tried-yet), [the world beside it](docs/door.md#not-tried-yet), [the doorway](docs/doorway.md#not-tried-yet).

## For a Player

- **To switch it on:** Mods, Wicket, Config, "Begin in the castle instead of the title menu". With the switch off, Wicket starts nothing and shows nothing.
- **The first time** a page asks about Minecraft's terms, since the castle runs on Minecraft's own server program. Accept them, or play without the castle.
- **From then on** the castle starts while the game loads, and you are taken in as soon as it stands. Nothing needs to be pressed. Escape on the waking screen leads to the ordinary title menu instead.
- **The picture becomes the castle,** its gate opens, and you fly in. Any key takes you into the hall at once. Mods, Wicket, Config, "The way into the castle" makes the flight short or leaves it out.
- **To build on the castle:** `/wicket castle edit` in any world of yours, and `/wicket castle save` in the world it makes ([how](docs/castle-file.md#changing-it-in-the-game)).
- **In the castle** there is no inventory, no hearts or hotbar, and no chat. Escape opens a menu with your worlds, servers, options and mods.
- **Two orbs beside the great door** open into wheels of your worlds and servers, which turn to face you. The small clock beside the worlds leads to the one you played last. While a chosen world loads you walk about: the door's night of stars turns into a whirl, and gold climbs its frame as far as the world has come. Step through once it has opened. A server is joined with the game's own screen as you step through.
- **A new world** is made there too: plus opens a menu in the wheel's place, where you name it, pick how it is played and type a seed. With the mod World Preview, mended, you see its land first. The three dots lead to the game's own page.
- **When you are through,** the castle falls asleep and gives most of its memory back, or ends if little is free ([the choice](docs/index.md#while-the-player-is-away)). It wakes again when you leave the world.
- **On a server** your door stands where you arrive, until you are two blocks away. Other players near you who have Wicket, with its castle on, see it too, if the server has Wicket ([how](docs/free-door.md#what-other-players-see)).
- **With little free memory** the castle ends first, and the world opens with the ordinary loading screen.
- **If there is no castle,** the ordinary title comes, a line on it says why, and a button tries again.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`
- **Optional:** None

## Documentation (`docs/`)

Start at the **[Wicket Documentation Index](docs/index.md)**.
