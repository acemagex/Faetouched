---
type: Mod
title: Astages
description: A staging mod that gates content behind stages. Its jar describes it only as a better take on staging.
resource: https://www.curseforge.com/projects/1120180
tags: [pack-tooling]
mods: { astages: "2.5.3-1.21.1" }
integrates: [emi, incontrol, jade, jei, kubejs]
testpack: light
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/astages-2.5.3-1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: classes
    resource: ../../minecraft/mods/astages-2.5.3-1.21.1.jar
    title: Installed jar, class com/alessandro/astages/AStages (the config file names it registers), read 2026-11-17
  - id: drift
    resource: ../../reference/research/2026-11-12-config-drift.md
    title: Config drift report (Fable week item 8), the stale AStages root files, 2026-11-12
files: [../../minecraft/config/astages/astages-client.toml, ../../minecraft/config/astages/astages-common.toml]
---

# What it adds

- A staging mod. Its own description is "Like any other staging mod, but better!"; what a stage can gate is not described in the sources.[^jar]
- The jar has integration folders named for EMI, JEI, Jade, InControl and KubeJS.[^meta]

# Role in the pack

The progression gate: [contracts](/gameplay/progression/contracts-and-choices.md) are FTB Quests quests that grant AStages stages (the author's choice, 2026-10-24). Its recipe gating covers vanilla recipe types only.[^recipes]

# Config

- [astages/astages-common.toml](../../minecraft/config/astages/astages-common.toml) and [astages/astages-client.toml](../../minecraft/config/astages/astages-client.toml): the files AStages 2.5.3 reads; its main class registers them as `astages/astages-common.toml` and `astages/astages-client.toml`.[^classes] The folder also holds a `simple/` subfolder, the store for simple restrictions (the common config's "Read Simple Restrictions").
- `astages-common.toml` and `astages-client.toml` in the config root are stale leftovers from January 2026 that 2.5.3 no longer reads; their keys occur nowhere in the jar.[^drift] They are still in git; removing them is pack content, left for the author.

# Dependencies

- **Required by:** [AStages FTB Quests](/archive/mods-legacy/astages_ftbquests.md).[^meta]

# Integration points

- [EMI](/mods/emi.md): EMI plugin classes for item stages and recipe stages, which by their names hide staged items and recipes.[^meta][^jar]
- [InControl](/mods/incontrol.md): a mixin (`AModRuleCompatibilityLayer`) replaces InControl's gamestage layer (`mcjty.incontrol.compat.ModRuleCompatibilityLayer`): `hasGameStages` is true and `hasGameStage` checks an Astages player stage, so InControl's `gamestage` key tests player stages (not team or server stages). Read from the 2.5.3 jar (2026-11-25; the target from the mixin's name and methods), untested in game.[^meta][^jar]
- [Jade](/mods/jade.md): a Jade plugin with ore, mob and item handlers, by their names for hiding staged things in Jade tooltips.[^meta][^jar]
- [JEI](/archive/mods-legacy/jei.md): JEI plugin classes for item stages and recipe stages, the JEI side of the EMI plugin.[^meta][^jar]
- [KubeJS](/mods/kubejs.md): a KubeJS plugin with wrappers and stage-added and stage-removed events.[^meta][^jar]
- Also has compat for REI and FastWorkbench, which are not in the pack.[^jar]

# Test pack

`light`: KubeJS plugin; stage gating may use its bindings ([the vision](/vision/pack-vision.md)).

# Open questions

- See [contracts](/gameplay/progression/contracts-and-choices.md) for what it can gate, its limits and open questions.
- Astages logs errors on `/reload` (seen 2026-10-09). They're taken to be the mod's own problem, not the pack's; the cause isn't checked.

[^classes]: `node tools/jar.js class` on `com/alessandro/astages/AStages`: the strings `astages/astages-common.toml` and `astages/astages-client.toml`.
[^drift]: Config drift report, finding 2.
[^jar]: Installed jar `astages-2.5.3-1.21.1.jar`: META-INF/neoforge.mods.toml (description, dependencies) and integration class names.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
[^recipes]: Recipe mixins in the jar (astages.mixins.json) cover only vanilla menus and blocks, for example ACraftingMenu, ACampfireBlock, ACrafterMenu, ACrafterBlock, ASmithingMenu, AStonecutterMenu, AAbstractFurnaceBlockEntity.
