---
type: Mod
title: Sophisticated Backpacks
description: Upgradable, colourable backpacks that can be worn or placed in the world.
resource: https://modrinth.com/mod/TyCTlI4b
tags: [storage-inventory, storage]
mods: { sophisticatedbackpacks: "3.26.27" }
integrates: [configured, create, curios, emi, farmersdelight, jei, mcwroofs, mcwwindows]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/sophisticatedbackpacks-1.21.1-3.26.23.2263.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/sophisticated-backpacks
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/TyCTlI4b
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/sophisticatedbackpacks-common.toml, ../../../minecraft/config/sophisticatedbackpacks-server.toml]
---

# What it adds

- Backpacks in six tiers (Leather to Netherite); higher tiers add storage and upgrade slots.[^page]
- Open with the Open Backpack key or by right-clicking; worn in the chest slot, or in a Curios back slot when Curios is present.[^page]
- Placed backpacks act as containers that hoppers and pipes can fill; they take a main and an accent colour and many functional upgrades.[^page]
- Backpacks and some upgrades turn up in loot chests, and mobs rarely spawn wearing them.[^page]
- Adds about 78 items, 6 blocks and one entity type.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Sophisticated Core](/mods/sophisticatedcore.md).[^meta]
- **Optional / integrates with:** [Chipped](/mods/chipped.md), [Create](/mods/create.md), [Curios](/mods/curios.md), [Farmer's Delight](/mods/farmersdelight.md), [Macaw's Roofs](/mods/mcwroofs.md), [Macaw's Windows](/mods/mcwwindows.md).[^meta]

# Config

- [sophisticatedbackpacks-common.toml](../../../minecraft/config/sophisticatedbackpacks-common.toml)
- [sophisticatedbackpacks-server.toml](../../../minecraft/config/sophisticatedbackpacks-server.toml)

# Integration points

- [Chipped](/mods/chipped.md): seven backpack upgrades that work like Chipped's workbenches (carpenter's table, mason table, glassblower and others), with recipes loaded only when Chipped is present.[^meta][^jar]
- [Configured](/mods/configured.md): the main class `SophisticatedBackpacks` checks `ModList.isLoaded("configured")` beside its config-screen factory registration.[^jar]
- [Create](/mods/create.md): a tool-swapper mapping for Create's blocks (`registry/compat/create/block_tools.json`).[^meta][^jar]
- [Curios](/mods/curios.md): backpacks go in the Curios back slot (`curios:back` item tag) and render there.[^meta][^jar][^page]
- [EMI](/mods/emi.md): an EMI plugin showing backpack tier-upgrade, smithing and dye recipes.[^meta][^jar]
- [Farmer's Delight](/mods/farmersdelight.md): tool-swapper mappings for its blocks and entities.[^meta][^jar]
- [JEI](/mods/jei.md): a JEI plugin showing backpack tier-upgrade, smithing and dye recipes.[^meta][^jar]
- [Macaw's Roofs](/mods/mcwroofs.md): a tool-swapper mapping for its blocks.[^meta][^jar]
- [Macaw's Windows](/mods/mcwwindows.md): a tool-swapper mapping for its blocks.[^meta][^jar]
- Also has compat for Accessories, Carry On, Sawmill, REI and about 35 other mods (mostly tool-swapper mappings), which are not in the pack.[^meta][^jar]
- The disabled [Yukami's Sophisticated Backpack Tab](/mods/yukamibackpacktab.md) is an add-on for it (per its own concept).

**For scripts** (seen in game by the test world, 2026-12-01; [the A2 test](../../../minecraft/kubejs/server_scripts/test_world/tests/a2_mark_survives.js)): a backpack that has never been opened gives an empty item handler and takes nothing in, until it has a contents UUID, which opening it gives it. A script that fills a fresh backpack sets it up the way opening would. Once set up, 8 pieces of raw iron carrying a custom-data component went in and out with the component intact.

# Test pack

`test`: adds 78 items, 6 blocks, 1 entity type, no recipe types.

# Open questions

- None yet.

[^jar]: Installed jar `sophisticatedbackpacks-1.21.1-3.26.17.2232.jar`: compat code, data and metadata (reread 2026-11-17).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
