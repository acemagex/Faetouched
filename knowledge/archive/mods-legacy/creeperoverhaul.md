---
type: Mod
title: Creeper Overhaul
description: Replaces the vanilla creeper with biome-specific creeper variants, some friendlier than others.
resource: https://modrinth.com/mod/MI1LWe93
tags: [mobs, adventure]
mods: { creeperoverhaul: "4.0.6" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:58:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/CreeperOverhaul-neoforge-1.21.1-4.0.6.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/creeper-overhaul
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/MI1LWe93
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/creeperoverhaul.jsonc, ../../../minecraft/config/crepperoverhaul-client.jsonc]
---

# What it adds

- Replaces the vanilla creeper with a variety of biome-specific creeper types, some friendlier than others.[^jar][^page]
- Registers 16 entity types, 17 items and 2 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [geckolib](/mods/geckolib.md), [resourcefulconfig](/mods/resourcefulconfig.md).

**Bundled in the jar:** Resourceful Cosmetics (a bundled jar, not a separate pack mod).

# Config

- [minecraft/config/creeperoverhaul.jsonc](../../../minecraft/config/creeperoverhaul.jsonc): the mod's settings
- [minecraft/config/crepperoverhaul-client.jsonc](../../../minecraft/config/crepperoverhaul-client.jsonc): client settings, judging by the file name (it is spelled this way on disk)

# Integration points

- None found.

# Test pack

`test`: adds 17 items, 2 blocks, 16 entity types, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `CreeperOverhaul-neoforge-1.21.1-4.0.6.jar`, mod metadata.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
