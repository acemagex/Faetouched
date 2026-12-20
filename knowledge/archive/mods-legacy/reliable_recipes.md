---
type: Mod
title: Reliable Recipes
description: Manipulates recipes and tags through simple JSON configuration.
resource: https://modrinth.com/mod/Hl4ARA1z
tags: [pack-tooling]
mods: { reliable_recipes: "3.9.1+1.21.1" }
integrates: [emi, jei, yet_another_config_lib_v3]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/reliable_recipes-3.9.0+1.21.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/reliable-recipes
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/reliable_recipes.json, ../../../minecraft/config/reliable_recipes/]
---

# What it adds

- A lightweight utility for recipe and tag manipulation via simple JSON configuration.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Required by:** [Reliable Remover](/mods/reliable_remover.md).[^meta]
- **Optional / integrates with:** [EMI](/mods/emi.md), [JEI](/mods/jei.md), [Reliable Remover](/mods/reliable_remover.md), [YACL](/mods/yet_another_config_lib_v3.md).[^jar]
- Bundled in the jar (plain text, no concept): mixinconstraints.[^meta]

# Config

- [reliable_recipes.json](../../../minecraft/config/reliable_recipes.json)
- [reliable_recipes/recipe_example.json.disabled](../../../minecraft/config/reliable_recipes/recipe_example.json.disabled), a disabled example

# Integration points

- [JEI](/mods/jei.md): an optional dependency with its own JEI plugin (`compat/jei/ReliableRecipesJeiPlugin`, which hides and restores deleted recipes and filters JEI's categories by the removal rules), `compat/jei/JeiInteractions`, and a mixin into Minecraft's own keyboard handler, active only with JEI, that deletes the recipe hovered in JEI when Delete is pressed.[^jar]
- [EMI](/mods/emi.md): an optional dependency with an EMI plugin (`compat/emi/ReliableRecipesEmiPlugin`) and a mixin into EMI's recipe screen. `compat/emi/EmiInteractions` maps EMI recipe IDs in the `jei`, `emi` or `toomanyrecipeviewers` namespace (such as JEI's recipes shown in EMI) back to the underlying recipe ID before asking the server to delete it.[^meta][^jar]
- [YACL](/mods/yet_another_config_lib_v3.md): an optional dependency; `config/YaclConfigIntegration` builds its config screen with YACL.[^meta][^jar]
- Also has compat for RRV, which is not in the pack.[^jar]

# Test pack

`light`: registers `minecraft:brewing` and `minecraft:crafting_transmute` and edits recipes and tags.

# Open questions

- None yet. The integration claims were rechecked against the installed jar on 2026-11-17 (its file name says 3.8.3; its metadata says 3.8.2).

[^jar]: Installed jar `reliable_recipes-3.8.3+1.21.1-neoforge.jar`: META-INF/neoforge.mods.toml (description, dependencies) and its compat classes and mixins (reread 2026-11-17).
[^modrinth]: Modrinth project summary for `reliable-recipes`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
