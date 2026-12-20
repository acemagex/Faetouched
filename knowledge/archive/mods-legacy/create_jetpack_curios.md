---
type: Mod
title: "Create: Curios Jetpack & Backtank"
description: Lets Create backtanks and jetpacks be worn in the Curios back slot.
resource: https://modrinth.com/mod/BBhCMftF
tags: [create-addon, equipment, utility]
integrates: [create, create_jetpack, curios]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create_jetpack_curios-1.2.0-neoforge-1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-curios-jetpack
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/BBhCMftF
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.2.0, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- Curios compatibility for Create's backtanks and for [Create Jetpack](/mods/create_jetpack.md), so a jetpack and a chestplate can be worn together.[^page]
- A backtank or jetpack in the back curios slot works as if it were in the chest slot, but gives no protection bonus.[^page]
- No items or blocks of its own appear in the registry dumps.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [Create](/mods/create.md).[^meta]
- The mod page says Curios is also needed, though the jar metadata lists no hard dependency. [Curios](/mods/curios.md) is in the pack.[^page]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): puts Create's copper and netherite backtanks in the Curios `back` item tag, and makes a backtank there work as if worn in the chest slot.[^jar][^page]
- [Create Jetpack](/mods/create_jetpack.md): the same for both jetpacks (optional entries in the tag, so it loads without Create Jetpack).[^jar][^page]
- [Curios API](/mods/curios.md): defines the `back` slot for players and fills it through the `curios` item tag.[^jar]

# Test pack

`test`: glue: lets Create backtanks and jetpacks go in a Curios slot.

# Open questions

- Whether the jetpack really needs Curios at runtime. Test in game.

[^jar]: `neoforge.mods.toml` and data files in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
