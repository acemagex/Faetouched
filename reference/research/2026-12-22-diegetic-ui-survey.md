# Diegetic UI on NeoForge 1.21.1: what exists (2026-12-22)

A survey for [the diegetic UI design](../../knowledge/gameplay/diegetic-ui/index.md). The question: what already lets a player work an in-world object in place of a menu, and what should the suite build on?

Nothing was installed or run. Every statement about behaviour comes from source, documentation or a description, as marked.

# What matters

1. **Diegesis is the only library found that does the whole thing on NeoForge 1.21.1.** It is MIT, so ideas and code can be reused with credit. It is not a safe base for the suite today.
2. **Nothing found offers sockets, captions and controls worked by the crosshair without a camera or VR**, which is what the recommended direction needs.
3. **Heddle already covers most of the hard part:** drawing objects, picking them, and the server checking each click. It lacks text in the world, narration, zoom, and a hold that ends when the player looks away.
4. **LDLib2, installed, draws screens only.**

# How each handles the hard questions

"Unknown" means that it was not found in what was read.

| | Heddle 0.20.0 (ours) | Diegesis 1.0.0-beta.28 | ImmersiveMC 1.6.0-beta1 | Create 6.0.10 |
|---|---|---|---|---|
| Licence | MIT (ours) | MIT | LGPL-3.0-only | Assets all rights reserved |
| Way of working | Crosshair | Camera flies to the block, free cursor | VR hands first; partly without VR | Crosshair, with a small screen for values |
| Item slots | None; props can show items | Yes, with carried items and inventory panels | Yes, as hitboxes with items | Filter slots on block faces |
| Text | HUD row only, none in the world | Captions, tooltips, painted nodes | Unknown | Hover tips |
| Depth | Props are solid; thin drawings need something solid behind them | Real 3D scene | Real objects | On block faces |
| Sodium and Iris | Handled, with notes on what is drawn late | Sodium mixins and shader handling in source | Unknown | Not checked |
| Controllers | Crosshair and use; untested | Support merged for its 26.3 branch on 2026-11-22; no file named for it in the 1.21.1 tag | VR controllers | Not checked |
| Narrator | None | None found on its main branch | Unknown | Not checked |
| Several players | Each client can have its own view of one scene | Several users, or exclusive | Unknown | Normal block use |

# Diegesis

- **Read:** README, station guide, parts of the scene and client docs, `FocusScreen`, `NodePainter`, mixin lists, changelog, issues, all from the main branch (its 1.20.1 source); for the 1.21.1 tag, only its file list and mixins.
- **Size and age:** repository created 2026-11-02, 28 betas in about six weeks, about 77,000 lines of Java, nearly all by one author. About 235,000 downloads.
- **1.21.1 build:** `1.0.0-beta.28`, 2026-12-18, needed on client and server, 42 mixins.
- **What it has:** item slots, knobs, levers, buttons and sliders, tanks, a recipe book, seats, neighbouring stations, stations on other mods' blocks, JSON scenes with hot reload, and turning one object in the hands with the wheel for size.

**Why not build on it now:**

1. A station is a `Screen`. Heddle's picks work only while no screen is open (`client/Picker.java`), so carving, tracing and timed steps can't run in one.
2. Its camera flight is close to answer B of question 97, which the author did not choose for the tracing station. That is a hint of taste, not a ruling for other stations.
3. Issue 19 (2026-12-16, open) reports disconnects from NeoForge 1.21.1 dedicated servers with Citadel and Alex's Caves. **This pack has both enabled.** The cause is only suspected there.
4. A young beta with 42 mixins would become a hard requirement of a published suite mod.

It is the best reference for a camera that flies to a bench, and worth another look once it leaves beta.

# Create

**Read in part.** Value boxes and filter slots sit on block faces. A click with an item sets it; holding use for about five ticks opens a small value screen. Pack players already know "click the slot on the block with the item", so our sockets should feel the same.

# LDLib2 2.2.51

**Class names searched in the installed jar.** No in-world interface was found, which agrees with the [2026-12-10 survey](2026-12-10-suite-library-survey.md).

# ImmersiveMC

**Read:** four API interfaces on its default branch (26.3), not the 1.21.1 branch. Mods can register hitboxes, items and handlers for a block. That some parts work without VR comes from a search summary only.

# Seen only as descriptions

None of these was opened beyond its listing. Licences are as listed.

| Mod | What it says it does | Licence |
|---|---|---|
| Spatial GUI | Draws existing screens as planes in the world | MIT |
| Hologram Panel | Panels in the world | GPL-3.0-only |
| Immersive Crafting | Data-driven in-world crafting | MIT |
| Visual Workbench, Easy Anvils, Easy Magic | Show items on vanilla blocks; menus stay | MPL-2.0 |
| VisorDiegetic | VR addon | MPL-2.0 |
| Veil | Rendering toolkit | LGPL |
| owo-lib | Screen toolkit | MIT |
| Interactic | Item interaction; no 1.21.1 build listed | MIT |
| Controlify | Controller support | LGPL |

# Not done

The author's plan of 2026-12-18 includes a second pass by Gemini. It has not been run.

# What Heddle and Stint already cover

Read in the suite's source.

- **Scenes** hold up to 64 props, 64 drawings and 64 picks, and each client may compose its own.
- **Picks** take attack or use, as a click or a hold, and the server checks reach, rate, order and level. Hovering is reported to the client.
- **HUD pieces** sit in a row near the crosshair.
- **Zoom** exists in Stint's pattern editor (`client/pattern/EditorInput.java`): it eases, and slows the mouse to match.
- **Missing:** text in a scene, narration, tint or glow on props, the scroll wheel.

# Sources

- https://github.com/Pocky-l/diegesis and https://modrinth.com/mod/diegesis-api
- https://github.com/hammy275/immersive-mc and https://modrinth.com/mod/immersivemc
- https://modrinth.com/mod/spatial-gui
- https://github.com/Low-Drag-MC/LDLib2
- Installed jars and `reference/modlist.csv`, 2026-12-22
