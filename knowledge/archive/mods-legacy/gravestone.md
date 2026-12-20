---
type: Mod
title: Gravestone Mod
description: Places a gravestone holding your inventory when you die.
resource: https://modrinth.com/mod/RYtXKJPr
tags: [exploration, adventure, technology, utility]
mods: { gravestone: "1.21.1-1.0.40" }
integrates: [jade]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:31:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/gravestone-neoforge-1.21.1-1.0.40.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/gravestone-mod
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/gravestone-client.toml, ../../../minecraft/config/gravestone-server.toml]
---

# What it adds

- Places a gravestone with your inventory items inside when you die.[^jar][^modrinth]
- It registered 2 items, 1 block and 1 entity type while enabled (the dumps of 2026-11-26; gone from the dumps of 2026-11-27).[^meta]

# Role in the pack

No pack-specific role decided yet. [Keeper Wisps](/mods/keeper_wisps.md), which was tried in its place while it was off, is enabled as well (see History).

# Dependencies

- **Required by:** [Gravestone Curios Compatibility](/mods/gravestonecurioscompat.md)[^meta]
- **Optional / integrates with:** [Jade](/mods/jade.md)[^meta]

# Config

- [minecraft/config/gravestone-client.toml](../../../minecraft/config/gravestone-client.toml): client settings
- [minecraft/config/gravestone-server.toml](../../../minecraft/config/gravestone-server.toml): server settings

# Integration points

- [Jade](/mods/jade.md): an optional dependency, and a Jade plugin in the jar (`integration/waila/PluginGraveStone`) that adds a tooltip for the gravestone block.[^meta][^jar]

# Test pack

`test`: adds 2 items, 1 block, 1 entity type, no recipe types.

# History

Disabled by the author on 2026-11-27, the day they installed [Keeper Wisps](/mods/keeper_wisps.md), a mod-scout pick recorded as one that "may replace Gravestone; its config to be tested" ([Now](/now.md), "Daily mod scout"). [Gravestone Curios Compatibility](/mods/gravestonecurioscompat.md) was disabled with it. The jar and both config files are still in the instance.

Switched back on by the author in his mod revamp of 2026-12-17, together with Gravestone Curios Compatibility.

# Open questions

- Whether the swap is final: answered 2026-12-17, when the author re-enabled both jars in his mod revamp. Keeper Wisps stays enabled too; whether both are meant to run side by side has not been said.
- The differences that matter for the choice are in the Keeper Wisps concept (it keeps items only from level 8 up, by default).
- Jade's sort-order file and the tracked `gravestone-server.toml` name this mod's IDs; noted while it was off, they matter again now that it is on.
- Interaction with death-related pack rules (keep inventory, soulbound items) is not decided or tested.

[^jar]: The jar's metadata, read while it was enabled (description, authors, license, dependencies) and its compat code under `integration/`.
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
