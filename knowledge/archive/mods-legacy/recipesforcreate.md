---
type: Mod
title: Crafting Recipes For Create
description: Lets Chipped and Rechiseled blocks be crafted with Create's saw (disabled 2026-11-18 with Chipped).
resource: https://modrinth.com/mod/dFK7YEzQ
tags: [create-addon, decoration, utility]
integrates: [chipped, create]
testpack: light
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Recipes For Create-1.2.1.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/crafting-recipes-for-create
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/dFK7YEzQ
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.2.1, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Recipes that let Chipped or Rechiseled blocks be made with Create's saw.[^jar]
- Its page describes it as bringing Chipped blocks into Create's crafting systems.[^page]
- It adds no items or blocks of its own; the registry dumps show nothing under its namespace.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Chipped](/mods/chipped.md), [Create](/mods/create.md).[^meta]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): 7,237 recipes of Create's `create:cutting` type (the mechanical saw).[^meta][^jar]
- [Chipped](/mods/chipped.md): the cutting recipes take Chipped item tags (for example `chipped:acacia_door`) as their input.[^jar]
- Its description also names Rechiseled, which is not in the pack; the jar has no Rechiseled recipes.[^jar]

# Test pack

`light`: adds recipes to Create's saw for Chipped blocks; both are in the light pack.

# Why it's disabled

Disabled on 2026-11-18 along with [Chipped](/mods/chipped.md), whose blocks it exists to saw; its recipes were already unread on 1.21.1 (see [test packs](/playbooks/test-pack.md)).

# Open questions

- The jar description also names Rechiseled, but Rechiseled isn't a hard dependency and isn't in the mod list. Check in game whether only Chipped recipes appear.
- Answered: none of its 7,237 recipes load; 1.21.1 never reads `data/recipesforcreate/recipes/` (the folder name used before Minecraft 1.21 renamed it to `recipe/`; the jar's `pack.mcmeta` declares pack format 15, 1.20.1). Headless server run of 2026-11-13, see [test packs](/playbooks/test-pack.md).[^jar]

[^jar]: Installed jar contents: the `neoforge.mods.toml` description, `pack.mcmeta` and the recipes in `data/recipesforcreate/recipes/`.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
