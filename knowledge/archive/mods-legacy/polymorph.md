---
type: Mod
title: Polymorph
description: Lets you choose the crafting result when several recipes match the same ingredients.
resource: https://modrinth.com/mod/tagwiZkJ
tags: [recipe-info, utility]
mods: { polymorph: "1.2.0+1.21.1" }
integrates: [emi, jei]
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-03T19:13:37Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/polymorph-neoforge-1.2.0+1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/polymorph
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
---

# What it adds

- Resolves recipe conflicts by adding an option to choose the crafting result when more than one is available.[^jar][^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [JEI](/mods/jei.md)

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- [EMI](/mods/emi.md): an `integration/emi` mixin into EMI's recipe filler (`MixinEmiRecipeFiller`).[^meta][^jar]
- [JEI](/mods/jei.md): an optional dependency, with a JEI plugin (`PolymorphJeiPlugin`) and a recipe-transfer helper.[^meta][^jar]
- Also has compat for FastBench and Roughly Enough Items, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- Does the choice UI work cleanly with [EMI](/mods/emi.md) and with Create machines? Check in game.
- Polymorph 1.2.0 required JEI 19.52.0.421 or later; 19.27.0.343 was installed. Not possible with the current mod list: JEI 19.70.0.467 is installed.[^crash1][^crash2]

[^jar]: Installed jar `polymorph-neoforge-1.2.0+1.21.1.jar`: META-INF/neoforge.mods.toml (description, dependencies) and its `integration` classes and mixins.
[^modrinth]: Modrinth project summary for `polymorph`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
[^crash1]: `minecraft/crash-reports/crash-2026-10-06_19.30.58-fml.txt`, read 2026-11-03.
[^crash2]: `minecraft/crash-reports/crash-2026-10-07_01.43.55-fml.txt`, read 2026-11-03.
