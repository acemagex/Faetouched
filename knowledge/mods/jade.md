---
type: Mod
title: Jade
description: Shows information about the block or entity you are looking at (a Hwyla fork).
resource: https://modrinth.com/mod/nvQzSEkH
tags: [recipe-info, utility]
mods: { jade: "15.11.0+neoforge" }
integrates: [jei]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/Jade-1.21.1-NeoForge-15.10.6.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/jade
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/jade/]
---

# What it adds

- Shows information about what you are looking at. It is a fork of Hwyla/Waila.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Required by:** [Jade Addons](/archive/mods-legacy/jadeaddons.md).[^meta]

# Config

- [jade/](../../minecraft/config/jade/), with jade.json, plugins.json, sort-order.json, hide-blocks.json and hide-entities.json

# Integration points

- [JEI](/archive/mods-legacy/jei.md): a JEI plugin (`snownee/jade/compat/JEICompat`) with key bindings that open JEI's recipes or uses for the block or entity under the crosshair.[^meta][^jar]
- The other direction: [Astages](/mods/astages.md) ships a Jade integration folder, and so do [The Twilight Forest](/mods/twilightforest.md), [BetterEnd](/mods/betterend.md) and [BetterNether](/mods/betternether.md).[^meta]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- None recorded yet; not yet tested in game.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `jade`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
