---
type: Mod
title: YUNG's Better End Island
description: Redesigns the main End island where the Ender Dragon fight takes place.
resource: https://modrinth.com/mod/2BwBOmBQ
tags: [worldgen, adventure, decoration]
mods: { betterendisland: "1.21.1-NeoForge-3.1.2" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-04T22:25:26Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/YungsBetterEndIsland-1.21.1-NeoForge-3.1.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/yungs-better-end-island
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/betterendisland-neoforge-1_21.toml]
---

# What it adds

- Redesigns the main End island, making the Ender Dragon fight more interesting.[^jar][^modrinth]
- Its jar carries data under the minecraft namespace, so it changes vanilla data as well as its own.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [yungsapi](/mods/yungsapi.md).

# Config

- [minecraft/config/betterendisland-neoforge-1_21.toml](../../../minecraft/config/betterendisland-neoforge-1_21.toml): the mod's settings

# Integration points

- None found.

# Test pack

`test`: adds worldgen, no recipe types.

# Behaviour to know

A loud bell tolls from the End's centre (a fixed point above the portal, at volume 24) until the Ender Dragon has first spawned, and again at re-summonings.[^bell] The author heard it during the biome shots and left it as it was (2026-10-30), crediting it to BetterEnd; `"Play Bell Sound"` in [the config](../../../minecraft/config/betterendisland-neoforge-1_21.toml) switches it off.

# Open questions

- Not yet tested in game.
- Which vanilla data it overrides is not checked.

[^bell]: Installed jar: `EndDragonFightMixin` (`playBellSound`, `tickBellSound`); the option's comment in `minecraft/config/betterendisland-neoforge-1_21.toml`.
[^jar]: Installed jar `YungsBetterEndIsland-1.21.1-NeoForge-3.1.2.jar`, mod metadata.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
