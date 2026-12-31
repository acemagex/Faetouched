# Wicket

The game starts in a castle to walk in instead of the title menu, on a server of its own that starts and ends with the game. NeoForge 1.21.1 (`wicket`, package `dev.acemagex.wicket`, version `0.3.0`, MIT).

**Status:** being built, and off as shipped. The first step is here: the castle's server, the way in at the start of the game, and one plain room. See [what is not tried yet](docs/index.md#not-tried-yet).

## For a Player

- **To switch it on:** Mods, Wicket, Config, "Begin in the castle instead of the title menu". With the switch off, Wicket starts nothing and shows nothing.
- **The first time** a page asks about Minecraft's terms, since the castle runs on Minecraft's own server program. Accept them, or play without the castle.
- **From then on** the castle starts while the game loads, and you are taken in as soon as it stands. Nothing needs to be pressed. Escape on the waking screen leads to the ordinary title menu instead.
- **In the castle** there is no inventory, no hearts or hotbar, and no chat. Escape opens a menu with your worlds, servers, options and mods.
- **When you open a world,** the castle ends and gives its memory back. It wakes again when you leave the world.
- **If there is no castle,** the ordinary title comes, a line on it says why, and a button tries again.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`
- **Optional:** None

## Documentation (`docs/`)

Start at the **[Wicket Documentation Index](docs/index.md)**.
