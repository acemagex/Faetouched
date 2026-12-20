---
type: Mod
title: Jade Addons
description: Adds support for more mods to Jade.
resource: https://modrinth.com/mod/xuDOzCLy
tags: [recipe-info, utility]
mods: { jadeaddons: "6.1.2+neoforge" }
integrates: [create, curios, jade, supplementaries]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:32:01Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/JadeAddons-1.21.1-NeoForge-6.1.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/jade-addons-forge
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Adds support for additional mods to Jade; the description is just "Jade additional mod supports".[^jar][^modrinth]
- Registers no items, blocks or recipe types of its own.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Jade](/mods/jade.md)

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- [Jade](/mods/jade.md): an add-on; every feature below is a Jade plugin or a Jade target modifier.[^jar]
- [Create](/mods/create.md): a Create plugin with tooltip providers for backtanks, blaze burners, contraption storage and exact blocks, crafting blueprints, filters, goggles, packages, placards and table cloths, plus mixins into Create classes; a target modifier also hides the health bar on `create:package` entities.[^jar]
- [Artifacts](/mods/artifacts.md): a target modifier that shows the `artifacts:mimic` entity as a plain chest, so Jade doesn't give the mimic away.[^jar]
- [Curios API](/mods/curios.md): the equipment check in `addon/general/GeneralPlugin` (`equipment_requirement`) looks for the required item in Curios slots as well as armour slots, through `CuriosApi`.[^jar]
- [Supplementaries](/mods/supplementaries.md): target modifiers that hide the item-storage tooltip on doormats, presents and trapped presents.[^jar]
- Also has compat for Aether, ComputerCraft, Ender IO, Lootr and Oritech, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- None yet; not tested in game.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `jade-addons-forge`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
