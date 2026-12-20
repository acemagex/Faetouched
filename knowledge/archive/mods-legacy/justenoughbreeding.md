---
type: Mod
title: Just Enough Breeding
description: Recipe viewer plugin that shows breeding information for animals.
resource: https://modrinth.com/mod/9Pk89J3g
tags: [recipe-info, management, mobs, utility]
mods: { justenoughbreeding: "3.3.1" }
integrates: [creeperoverhaul, emi, jei, supplementaries, yungscavebiomes]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:32:01Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/justenoughbreeding-neoforge-1.21.1-3.3.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/justenoughbreeding
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/justenoughbreeding.json, ../../../minecraft/config/justenoughbreeding-offsets.json]
---

# What it adds

- A JEI, REI and EMI plugin that displays breeding information.[^jar][^modrinth]
- Registers 6 recipe types.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

- [minecraft/config/justenoughbreeding.json](../../../minecraft/config/justenoughbreeding.json)
- [minecraft/config/justenoughbreeding-offsets.json](../../../minecraft/config/justenoughbreeding-offsets.json) - display offsets

# Integration points

- [JEI](/mods/jei.md): a JEI plugin that shows its breeding, taming and transformation pages.[^meta][^jar]
- [EMI](/mods/emi.md): an EMI plugin for the same pages.[^meta][^jar][^modrinth]
- [Creeper Overhaul](/mods/creeperoverhaul.md): transformation pages for the badlands and desert creepers, loaded only when Creeper Overhaul is.[^meta][^jar]
- [Critters and Companions](/mods/crittersandcompanions.md): breeding, taming and transformation pages for ferrets, otters, red pandas, dragonflies, jumping spiders and shima enagas, loaded only when the mod is.[^meta][^jar]
- [Supplementaries](/mods/supplementaries.md): a zombie horse transformation page, loaded only when Supplementaries is.[^meta][^jar]
- [YUNG's Cave Biomes](/mods/yungscavebiomes.md): a sand snapper taming page, loaded only when the mod is.[^meta][^jar]
- Also has pages, each behind a `mod_loaded` condition, for about 80 mods that are not in the pack, such as Alex's Mobs, Quark, Twilight Forest and Upgrade Aquatic, and an REI plugin; none of these is in the pack.[^meta][^jar]

# Test pack

`full`: its recipe types only feed the recipe viewer; adds no content.

# Open questions

- How do the breeding pages look in [EMI](/mods/emi.md)? Check in game.
- Does its REI plugin's use of Cloth Config's geometry classes (`Rectangle`, `Point`, in eight classes under `rei/`) count as integration with Cloth Config? It is REI layout code, not a config screen, and REI is not in the pack, so `integrates` leaves Cloth Config out until the author decides.[^jar]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `justenoughbreeding`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
