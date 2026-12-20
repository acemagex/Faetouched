---
type: Mod
title: Highlight
description: Gives some vanilla blocks selection outlines that follow their real model shape.
resource: https://modrinth.com/mod/Vz96hXMh
tags: [interface, decoration]
mods: { highlight: "3.0.0" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-10T04:00:40Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/highlight-neoforge-1.21-3.0.0.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/highlight
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: outlines
    resource: ../../../minecraft/mods/highlight-neoforge-1.21-3.0.0.jar
    title: Installed jar, assets/minecraft/resourcefullib/highlights/ (the sign entries and shapes), read 2026-12-09 for B-128
  - id: rlib
    resource: ../../../minecraft/mods/resourcefullib-neoforge-1.21-3.0.12.jar
    title: Installed Resourceful Lib jar, HighlightHandler, HighlightStates and ResourcefulLibNeoForgeClient bytecode, read 2026-12-09 for B-128
---

# What it adds

- Changes the selection and highlight shapes of certain vanilla blocks from rigid boxes to more defined, angled ones.[^jar]
- Aims for selections that line up with the block models.[^modrinth]
- Client-side only.[^modrinth]
- Bundles its own copy of resourcefullib in a nested jar.[^meta]

# Role in the pack

- Its standing and wall sign outlines for the vanilla woods are replaced by the pack's own five shape files in `minecraft/kubejs/assets/minecraft/resourcefullib/highlights/` (`tools/sign-outlines.js`, B-128), drawn where [Amendments](/mods/amendments.md)' `pixel_consistent` signs draw the board; Highlight's own trace vanilla's board, which sat 1 1/3 px above Amendments'. They hold only while `pixel_consistent = true` and `sign_blacklist` is empty in `amendments-client.toml`: with either changed, those signs are drawn by vanilla again and the outline sits 1 1/3 px below the board's top.[^outlines][^rlib]

# Dependencies

- **Bundled in the jar (plain text):** its own copy of resourcefullib (the pack also has a separate [resourcefullib](/mods/resourcefullib.md) concept)[^meta]

# Config

No config files.

# Integration points

- None found. The bundled copy of Resourceful Lib is a library, not an integration.[^meta]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: decoration).

# Open questions

- Which blocks it affects: its jar's `highlights/` folder lists signs and wall signs (vanilla woods), heads and skulls, rails, wall torches and the lectern (read 2026-12-09); its optional `highlight_extended` pack (doors, beds and more) is not enabled in `options.txt`. How each of the non-sign outlines fits the pack's other model changes is unchecked.[^outlines]

[^jar]: Installed jar `highlight-neoforge-1.21-3.0.0.jar`, its mod metadata and description.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
[^outlines]: Installed jar `highlight-neoforge-1.21-3.0.0.jar`, `assets/minecraft/resourcefullib/highlights/`: each vanilla wood's `*_sign` (16 rotations) and `*_wall_sign` (4 facings) point at `sign_shape_0`-`3` and `wall_sign_shape`, whose lines trace vanilla's rendered board (9 1/3-17 1/3 px high on a standing sign); read 2026-12-09 for B-128.
[^rlib]: Installed `resourcefullib-neoforge-1.21-3.0.12.jar` (newer than the copy nested in Highlight): `ResourcefulLibNeoForgeClient.onHighlight` draws the matching lines on NeoForge's `RenderHighlightEvent.Block` and cancels vanilla's outline; `HighlightHandler` loads the folder as a `SimpleJsonResourceReloadListener`, so the top resource pack's file of a path wins; read 2026-12-09 for B-128.
