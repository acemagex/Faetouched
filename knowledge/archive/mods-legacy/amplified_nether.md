---
type: Mod
title: Amplified Nether
description: Nether terrain with doubled height and amplified terrain.
resource: https://modrinth.com/mod/wXiGiyGX
tags: [worldgen]
mods: { amplified_nether: "1.2.16" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Amplified_Nether_26.2_v1.2.16.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/amplified-nether
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Gives the Nether doubled height and amplified terrain.[^jar][^modrinth]
- Its jar adds data under the `minecraft` namespace, so it changes vanilla worldgen data.[^meta]

# Role in the pack

No pack-specific role decided yet. The taller Nether is live under BetterNether's generator: New World (38)'s Nether uses `wover:betterx` with `minecraft:nether` noise settings, which only this mod overrides (256 tall), and the author saw ceiling formations above Y 194 (session of 2026-10-30). By those settings the bedrock roof sits near Y 250 (noise height 256, roof at `below_top` 0 to 5), not at 128.

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- None found.

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- The jar file name says 26.2 while the pack is on 1.21.1. Confirm the build is meant for 1.21.1.
- Does the taller Nether work with the other Nether mods' content, such as [Hearths](/mods/hearths.md) and [Regions Unexplored](/mods/regions_unexplored.md)? It works under BetterNether's generator (see "Role in the pack"); their Nether content in it is unchecked. Check in game.

[^jar]: Installed jar `Amplified_Nether_26.2_v1.2.16.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `amplified-nether`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
