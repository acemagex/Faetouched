# Wicket

A castle to walk in beside the title menu, on a server of its own that starts and ends with the game. NeoForge 1.21.1 (`wicket`, package `dev.acemagex.wicket`, version `0.1.1`, MIT).

**Status:** being built, and off as shipped. The first step is here: the castle's server, its button on the title, and one plain room. The title menu itself is unchanged. It works in a small test game and with the whole pack; [what is not tried yet](docs/index.md#not-tried-yet).

## For a Player

- **To switch it on:** Mods, Wicket, Config, "A castle beside the title menu". With the switch off, Wicket starts nothing and shows nothing.
- **The first time** a page asks about Minecraft's terms, since the castle runs on Minecraft's own server program. Accept them, or play without the castle.
- **"To the castle"** lights up to the right of the menu once the castle stands. Escape leads back. In the castle there is no inventory, no hearts or hotbar, and no chat.
- **When you open a world,** the castle ends and gives its memory back. It starts again when you return to the title.
- **If there is no castle,** a line above the menu says why, and the button tries again.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`
- **Optional:** None

## Documentation (`docs/`)

Start at the **[Wicket Documentation Index](docs/index.md)**.
