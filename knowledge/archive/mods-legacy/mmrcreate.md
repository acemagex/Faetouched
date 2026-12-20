---
type: Mod
title: Modular Machinery Reborn Create
description: Kinetic hatches for Modular Machinery Reborn multiblocks (disabled 2026-11-20 with MMR: Multiblocked2 replaced it).
resource: https://modrinth.com/mod/cg3NUlSF
tags: [factory-economy, game-mechanics, technology]
integrates: [create, emi, jei, kubejs, modular_machinery_reborn]
testpack: light
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/mmrcreate-0.1.1.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/modular-machinery-reborn-create
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/cg3NUlSF
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: decision
    resource: ../../decisions/0003-factories-use-mmr.md
    title: "Decision 0003: Factories use Modular Machinery Reborn"
files: [../../../minecraft/config/mmrcreate-common.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 0.1.1, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Tiered, configurable kinetic input and output hatches for [Modular Machinery Reborn](/mods/modular-machinery-reborn.md) multiblocks.[^page]
- Integration with MMR's JSON recipe system and with KubeJS; the project's README has an example machine and recipe.[^page]
- 25 blocks and 25 items.[^meta]

# Role in the pack

None now. It was the kinetic half of the factory design: [decision 0003](/decisions/0003-factories-use-mmr.md) chose MMR with this addon so [factories](/systems/factories.md) could draw Create stress, calling it the least proven piece at version 0.1.1.[^decision] It is covered together with MMR in [Modular Machinery Reborn](/mods/modular-machinery-reborn.md). [Multiblocked2](/mods/mbd2.md), which replaced both, has Create stress and RPM built in.

# Dependencies

- **Requires:** [Create](/mods/create.md), [Modular Machinery Reborn](/mods/modular-machinery-reborn.md).[^meta]

# Config

- [mmrcreate-common.toml](../../../minecraft/config/mmrcreate-common.toml): shared settings, likely hatch tiers.

# Integration points

- [Create](/mods/create.md): a Create addon (hard dependency); its kinetic hatches take in or give out Create rotation and stress.[^meta][^page]
- [Modular Machinery Reborn](/mods/modular-machinery-reborn.md): an MMR addon (hard dependency) that adds the kinetic hatches and a kinetic recipe requirement, and puts its hatches in the `modular_machinery_reborn:all_casing` block and item tags. It also supplies display components for that requirement, which MMR's own recipe-viewer plugins draw.[^meta][^jar]
- [EMI](/mods/emi.md) and [JEI](/mods/jei.md): `integration/EmiKineticComponent` and `integration/JeiKineticComponent` draw the kinetic requirement with each viewer's API.[^jar]
- [KubeJS](/mods/kubejs.md): a mixin into MMR's KubeJS machine recipe builder adds the kinetic requirement, so KubeJS scripts can use it.[^page][^jar]

# Why it's disabled

The author disabled it with [Modular Machinery Reborn](/mods/modular-machinery-reborn.md) on 2026-11-20, when [decision 0013](/decisions/0013-factories-use-mbd2.md) moved factories to Multiblocked2; it can't load without MMR.

# Open questions

- None now. Its hatch tiers and stress rules, read from source before it was disabled, are in [MMR structures](/apis/mmr-structures.md).

[^jar]: Installed jar: `neoforge.mods.toml`, its integration code and data files.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
[^decision]: Decision 0003, Consequences section.
