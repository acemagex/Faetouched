# Gobo

The spell editor: Photon's own effects editor with what a spell needs added to it. Client only, NeoForge 1.21.1 (`gobo`, package `dev.acemagex.gobo`, version `0.1.0`, **GPL-3.0**, unlike the rest of the suite). A gobo is the cut plate in a stage lamp that gives its light a shape; the author chose the name.

**Status:** built, and not in the author's game yet. `tools/suite.js install` leaves it out.

A spell's visuals are one text file, `assets/<namespace>/heddle_effects/<name>.spellfx`. Gobo makes it, [Heddle](../heddle/docs/spell-files.md) plays it. Players need no Gobo.

## In the game

| Command | What it does |
|---|---|
| `/gobo` | Opens the editor, or brings it back as it was when you minimised it |
| `/gobo new <namespace>:<name>` | A new spell with its six moments ready. It is written when you save |
| `/gobo open <namespace>:<name>` | Opens a spell file; Tab lists them |

Then: put emitters, lights and the rest of Photon's objects under the moment in which they play, pick **Gem or wood** as the kind of a colour, and save. From the moment the editor is opened, a saved file is in the next cast; nothing needs to be exported or reloaded. How each part works: [The Editor](docs/the-editor.md).

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`, Heddle `>= 0.29.0`, Photon `>= 2.2.14`, LDLib2 `>= 2.2.52`
- **On a server** it does nothing, and a server without it takes players who have it.

## Licence

[GPL-3.0](LICENSE). Its classes extend Photon's, whose jar says GPL-3.0. None of Photon's code is in it. Why it is a mod of its own: [Photon as the Effects Backbone](../../knowledge/technical/photon-effects.md).

## Documentation (`docs/`)

Start at the **[Gobo Documentation Index](docs/index.md)**.
