---
type: Mod
title: Do a Barrel Roll
description: Flight-simulator style rolling and controls for elytra flight.
resource: https://modrinth.com/mod/6FtRfnLg
tags: [exploration, equipment, transportation]
mods: { do_a_barrel_roll: "3.7.3" }
integrates: [yet_another_config_lib_v3]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-29T07:23:15Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/do_a_barrel_roll-neoforge-3.7.3+1.21.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/do-a-barrel-roll
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/do_a_barrel_roll-client.json, ../../minecraft/config/do_a_barrel_roll-server.json]
---

# What it adds

- Microsoft-flight-simulator style controls for elytra flight.[^jar][^modrinth]
- Registers no items or blocks of its own.[^meta]
- Bundles MixinSquared inside its jar.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Fabric API](/archive/mods-legacy/fabric_api.md)[^meta]
- **Required by:** [Rolling Down in the Deep](/archive/mods-legacy/rolling_down_in_the_deep.md)[^meta]

# Config

- [minecraft/config/do_a_barrel_roll-client.json](../../minecraft/config/do_a_barrel_roll-client.json): client settings
- [minecraft/config/do_a_barrel_roll-server.json](../../minecraft/config/do_a_barrel_roll-server.json): server settings

# Integration points

- [YetAnotherConfigLib](/archive/mods-legacy/yet_another_config_lib_v3.md): a `compat/yacl` package builds its config screen with YACL, used only when YACL is loaded (it is not a declared dependency).[^jar]
- Also ships default controller bindings for Controlify, which is not in the pack.[^jar]
- Its `activation_behaviour` gate sits at the head of `Player.tryToStartFallFlying()`, which [Caelus](/archive/mods-legacy/caelus.md) skipped for Icarus wings; the pack's own [Faetouched Fixes](/mods/faetouched_fixes.md) (`caelus_flight_gate`, B-079) sends Caelus flight through that method, so Triple Jump and the Hybrid modes reach the wings (Triple Jump works in game, the author, 2026-11-29).

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: equipment, transportation).

# Open questions

- Overlaps with Aileron; whether both can be active together is untested.

[^jar]: Installed jar metadata (description, authors, license, dependencies), compat code and assets.
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
