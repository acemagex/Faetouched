---
type: Mod
title: Curios API
description: Flexible accessory and equipment slot API for mods.
resource: https://modrinth.com/mod/vvuO3ImH
tags: [library, equipment, utility]
mods: { curios: "9.6.1+1.21.1" }
integrates: [emi, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:41:05Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/curios-neoforge-9.6.1+1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/curios
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/vvuO3ImH/changelog
    title: Curios API 9.6.0 and 9.6.1 (Modrinth) changelog, read 2026-11-26
files: [../../minecraft/config/curios-client.toml, ../../minecraft/config/curios-common.toml, ../../minecraft/config/curios-server.toml]
---

# What it adds

- API for accessory and equipment slots that other mods add items to.[^modrinth]
- Ships with integration folders for EMI and JEI.[^meta]
- 9.6 (2026-11): quick-moving an item in the Curios screen prefers specific slots over generic `curio` slots, Fortune and Looting hooks moved to NeoForge's events, and it needs NeoForge 21.1.265 or newer, the pack's version.[^cl]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [CosmeticArmours](/archive/mods-legacy/cosmeticarmoursmod.md) and [Icarus](/mods/icarus.md) (and by Gravestone Curios Compatibility, disabled 2026-11-27).[^meta] [Keeper Wisps](/mods/keeper_wisps.md) and [Apothic Attributes](/mods/apothic_attributes.md), both added 2026-11-27, carry optional Curios support.

# Dependencies

- **Required by:** [CosmeticArmours](/archive/mods-legacy/cosmeticarmoursmod.md), [Icarus](/mods/icarus.md); also [Gravestone Curios Compatibility](/archive/mods-legacy/gravestonecurioscompat.md), disabled 2026-11-27.[^meta]
- **Optional / integrates with:** [EMI](/mods/emi.md), [JEI](/archive/mods-legacy/jei.md).[^meta]

# Config

- [curios-client.toml](../../minecraft/config/curios-client.toml)
- [curios-common.toml](../../minecraft/config/curios-common.toml)
- [curios-server.toml](../../minecraft/config/curios-server.toml)

# Integration points

- [EMI](/mods/emi.md): an EMI plugin that keeps EMI's panels clear of the Curios slot area (exclusion areas).[^jar]
- [Just Enough Items (JEI)](/archive/mods-legacy/jei.md): a JEI plugin with a container handler for the Curios screen.[^jar]
- Also has a plugin for REI, which is not in the pack.[^jar]

# Test pack

`test`: required by [Icarus](/mods/icarus.md) and [CosmeticArmours](/archive/mods-legacy/cosmeticarmoursmod.md), which are in the test pack.

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar curios-neoforge-9.5.1+1.21.1.jar: mod metadata (as summarised in reference/mod-meta.json) and its integration classes.
[^modrinth]: Modrinth project summary for curios, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
[^cl]: Curios API 9.6.0 and 9.6.1 (Modrinth) changelog, read 2026-11-26.
