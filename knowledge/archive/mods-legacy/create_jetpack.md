---
type: Mod
title: Create Jetpack
description: Upgrade a Create backtank into a jetpack that flies on its pressurised air.
resource: https://modrinth.com/mod/UbFnAd4l
tags: [create-addon, equipment, technology]
integrates: [create]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create_jetpack-forge-5.2.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-jetpack
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/UbFnAd4l
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/create_jetpack-client.toml, ../../../minecraft/config/create_jetpack-common.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 5.2.1, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- A jetpack made by upgrading a copper backtank with brass; it uses the backtank's air to propel the player.[^page]
- A hover mode. Like the backtank it sits in the chest slot, feeds air to items such as the extendo-grip, takes the Capacity enchantment and recharges with rotational force.[^page]
- 4 items and 2 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet. [Create: Curios Jetpack & Backtank](/mods/create_jetpack_curios.md) lets it be worn in a curios slot.

# Dependencies

- **Requires:** [Create](/mods/create.md), [Kotlin for Forge](/mods/kotlin-for-forge.md).[^meta]
- **Bundled in the jar:** FlightLib (`flightlib`).[^meta]

# Config

- [create_jetpack-client.toml](../../../minecraft/config/create_jetpack-client.toml): client settings.
- [create_jetpack-common.toml](../../../minecraft/config/create_jetpack-common.toml): shared settings.

# Integration points

- [Create](/mods/create.md): an addon. The jetpack is an upgraded Create backtank, and both jetpacks are in Create's `pressurized_air_sources` item tag, so Create's air-using gear draws from them.[^page][^jar]
- Also has compat for Cold Sweat (an item tag in its namespace), which is not in the pack.[^meta][^jar]

# Test pack

`test`: adds 4 items, 2 blocks, no recipe types.

# Open questions

- Flight can bypass terrain and travel gating. Whether the pack wants it at all is undecided.

[^jar]: `neoforge.mods.toml` and data files in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
