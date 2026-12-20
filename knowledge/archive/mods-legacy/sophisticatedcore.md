---
type: Mod
title: Sophisticated Core
description: Shared library for Sophisticated Storage, Backpacks and related mods.
resource: https://modrinth.com/mod/nmoqTijg
tags: [library, storage]
mods: { sophisticatedcore: "1.5.49" }
integrates: [configured, craftingtweaks, create, curios, emi, jei, mousetweaks, sophisticatedbackpacks, trashslot]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/sophisticatedcore-1.21.1-1.5.43.2504.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/sophisticated-core
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash1
    resource: ../../../minecraft/crash-reports/crash-2026-10-06_19.30.58-fml.txt
    title: Crash report crash-2026-10-06_19.30.58-fml.txt (not in git)
  - id: crash2
    resource: ../../../minecraft/crash-reports/crash-2026-10-07_01.43.55-fml.txt
    title: Crash report crash-2026-10-07_01.43.55-fml.txt (not in git)
files: [../../../minecraft/config/sophisticatedcore-client.toml, ../../../minecraft/config/sophisticatedcore-common.toml]
---

# What it adds

- A library of shared functionality for the Sophisticated mods.[^jar][^modrinth]
- Two items and two fluids under its namespace.[^meta]
- Data under its own namespace and under `c`, so it adds to common data.[^meta]

# Role in the pack

A library needed by [sophisticatedbackpacks](/mods/sophisticatedbackpacks.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [sophisticatedbackpacks](/mods/sophisticatedbackpacks.md).[^meta]

**Optional / integrates with:** [jei](/mods/jei.md) (optional dependency, covered by [EMI](/mods/emi.md) in the pack).[^meta]

# Config

- [sophisticatedcore-client.toml](../../../minecraft/config/sophisticatedcore-client.toml): client settings.
- [sophisticatedcore-common.toml](../../../minecraft/config/sophisticatedcore-common.toml): common settings.

# Integration points

- [Chipped](/mods/chipped.md): a Block Transformation upgrade that runs Chipped's block-variant recipes inside a storage.[^meta][^jar]
- [Configured](/mods/configured.md): the main class `SophisticatedCore` checks `ModList.isLoaded("configured")` beside its config-screen factory registration.[^jar]
- [Crafting Tweaks](/mods/craftingtweaks.md): Crafting Tweaks buttons on the crafting upgrade's grid.[^meta][^jar]
- [Create](/mods/create.md): Sophisticated storages keep working as mounted storage on Create contraptions.[^meta][^jar]
- [Curios](/mods/curios.md): finds Sophisticated items worn in Curios slots.[^meta][^jar]
- [EMI](/mods/emi.md): an EMI plugin for recipe transfer into crafting and smithing upgrades and drag-and-drop into filter slots.[^meta][^jar]
- [JEI](/mods/jei.md): a JEI plugin with the same recipe-transfer and ghost-ingredient support.[^meta][^jar]
- [Mouse Tweaks](/mods/mousetweaks.md): Mouse Tweaks support in Sophisticated storage screens.[^meta][^jar]
- [Sophisticated Backpacks](/mods/sophisticatedbackpacks.md): its ender-linker recipes carry `mod_loaded` conditions for Sophisticated Backpacks (or Sophisticated Storage, which is not in the pack).[^jar]
- [TrashSlot](/mods/trashslot.md): places the trash slot correctly on Sophisticated storage screens.[^meta][^jar]
- Also has compat for Accessories, FTB Chunks, Inventory Sorter, Item Borders, Open Parties and Claims, Reliquary, Sawmill and REI, which are not in the pack.[^meta][^jar]

# Test pack

`test`: adds 2 items, 2 fluids, no recipe types.

# Open questions

- What each of those integrations does in game is not tested; the descriptions above are read from class names in the jar.
- Sophisticated Core 1.5.7 required JEI 19.32.0.359 or later; 19.27.0.343 was installed. Not possible with the current mod list: JEI 19.70.0.467 is installed.[^crash1][^crash2]

[^jar]: Installed jar sophisticatedcore-1.21.1-1.5.19.2434.jar: its mod metadata (description, authors, license, dependencies), plus its compat code and data.
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
[^crash1]: `minecraft/crash-reports/crash-2026-10-06_19.30.58-fml.txt`, read 2026-11-03.
[^crash2]: `minecraft/crash-reports/crash-2026-10-07_01.43.55-fml.txt`, read 2026-11-03.
