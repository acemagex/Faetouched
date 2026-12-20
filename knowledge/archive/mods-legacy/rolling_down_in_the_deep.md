---
type: Mod
title: Rolling Down in the Deep
description: Add-on for Do a Barrel Roll that extends its rolling to swimming and diving.
resource: https://modrinth.com/mod/zQqsEeqy
tags: [exploration, cursed, game-mechanics, transportation]
mods: { rolling_down_in_the_deep: "0.2.1+1.21.1-neoforge" }
integrates: [do_a_barrel_roll, yet_another_config_lib_v3]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:56:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/rolling-down-in-the-deep-0.2.1+1.21.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/rolling-down-in-the-deep
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/rolling_down_in_the_deep-client.json]
---

# What it adds

- Extends Do a Barrel Roll features to swimming and diving.[^jar][^modrinth]
- Registers nothing of its own.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Do a Barrel Roll](/mods/do_a_barrel_roll.md)[^meta]
- **Optional / integrates with:** [YetAnotherConfigLib](/mods/yet_another_config_lib_v3.md)[^meta]

# Config

- [minecraft/config/rolling_down_in_the_deep-client.json](../../../minecraft/config/rolling_down_in_the_deep-client.json): client settings

# Integration points

- [Do a Barrel Roll](/mods/do_a_barrel_roll.md): an add-on that requires it and extends its rolling flight to swimming and diving.[^meta][^modrinth]
- [YetAnotherConfigLib](/mods/yet_another_config_lib_v3.md): an optional dependency; a `compat/yacl` package builds its config screen with YACL.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: cursed, game-mechanics, transportation).

# Open questions

- Nothing about this mod has been playtested; check in game what it does beyond the summary.

[^jar]: Installed jar metadata (description, authors, license, dependencies), plus its compat code.
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
