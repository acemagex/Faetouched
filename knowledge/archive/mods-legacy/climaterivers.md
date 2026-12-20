---
type: Mod
title: Climate Rivers
description: Changes how rivers look and generate, so they fit the climate around them.
resource: https://modrinth.com/mod/DzZWws4q
tags: [worldgen]
mods: { climaterivers: "21.1.3" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ClimateRivers-v21.1.3-1.21.1-NeoForge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/climate-rivers
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Aims to make rivers look better and "start flowing with style".[^jar][^modrinth] Read from the jar ([worldgen tuning](../../../reference/research/2026-11-04-worldgen-tuning.md)): a mixin into `OverworldBiomeBuilder` adds three river biomes (cold, lukewarm and warm) and a surface rule. In game they cover 1.7% of the overworld (`/biome share` of 2026-11-20). Its surface rule has no biome check on its grass, which is why [TerraBlenderFix](/mods/terrablenderfix.md) clashed with it.
- Marked server-side in the pack list.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Puzzles Lib](/mods/puzzleslib.md), [TerraBlender](/mods/terrablender.md)

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- None found.

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- The in-game comparison with [Streams Reflowing](/mods/streamsreflowing.md) and [Underground Rivers](/mods/underground_rivers.md) is unmade.

[^jar]: Installed jar `ClimateRivers-v21.1.3-1.21.1-NeoForge.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `climate-rivers`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
