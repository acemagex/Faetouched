---
type: Mod
title: FTB XMod Compat
description: Links the FTB mods to other mods: KubeJS events and stages for FTB Quests, recipe-viewer, Jade and Patchouli support.
resource: https://www.curseforge.com/minecraft/mc-mods/ftb-xmod-compat
tags: [pack-tooling, library]
mods: { ftbxmodcompat: "21.1.15" }
integrates: [ftbquests, ftbteams, jade, jei, kubejs, patchouli]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ftb-xmod-compat-neoforge-21.1.14.jar
    title: Installed jar, META-INF/neoforge.mods.toml and packages, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies)
  - id: choices
    resource: /proposals/exclusive-choices.md
    title: How exclusive choices would work (Fable week F5), FTB XMod Compat read in the installed jar 2026-11-12
---

# What it adds

- Cross-mod support for the main FTB mods; its description: "Provides cross-mod compatibilty/integration for all main FTB mods".[^jar]
- A stage selector for FTB Quests' Stage reward and task: KubeJS stages, Game Stages or vanilla, in that order by default. It does not offer [Astages](/mods/astages.md).[^choices]

# Role in the pack

Carries [FTB Quests](/mods/ftbquests.md)' links to KubeJS, which [exclusive choices](/proposals/exclusive-choices.md) would use: `FTBQuestsEvents.completed` reaches KubeJS with a quest's ID or tags.[^choices]

# Dependencies

- **Requires:** [Architectury](/mods/architectury.md), [FTB Library](/mods/ftblibrary.md).[^meta]
- **Optional:** [FTB Quests](/mods/ftbquests.md), [JEI](/mods/jei.md), [KubeJS](/mods/kubejs.md), [Waystones](/mods/waystones.md); also FTB Chunks, FTB Ranks, FTB Economy, LuckPerms and SG Economy, which are not in the pack.[^jar][^meta]

# Config

Its config (`ftbxmodcompat.snbt`, with `stage_selector: "default"`) lives in the main folder's `minecraft/config/`, not in git yet.[^choices]

# Integration points

- [FTB Quests](/mods/ftbquests.md): stage providers, item filtering, and the recipe-viewer, Jade, Patchouli and KubeJS links below.[^jar]
- [KubeJS](/mods/kubejs.md): FTB Quests events in scripts, and KubeJS stages as the default stage provider.[^jar][^choices]
- [FTB Teams](/mods/ftbteams.md): a KubeJS plugin for teams (`FTBTeamsKubeJSPlugin`, registered in its `kubejs.plugins.txt`), with a team wrapper and a player-team event.[^jar]
- [JEI](/mods/jei.md): FTB Quests support in JEI.[^jar]
- [Jade](/mods/jade.md): FTB Quests support in Jade.[^jar]
- [Patchouli](/mods/patchouli.md): FTB Quests support for Patchouli books.[^jar]
- Also has compat for REI, GuideMe, Game Stages, FTB Chunks and Waystones through FTB Chunks, which are not in the pack (Waystones is, but that link needs FTB Chunks).[^jar]

# Test pack

`full`: adds no blocks, items, fluids or entities.

# Open questions

- What the JEI, Jade and Patchouli links do in detail was not traced; only their packages were read.

[^jar]: Installed jar `ftb-xmod-compat-neoforge-21.1.14.jar`, read 2026-11-17: dependency list and package names.
[^meta]: `reference/mod-meta.json`: dependencies.
[^choices]: [How exclusive choices would work](/proposals/exclusive-choices.md), "The three stage stores" and its `[^xmod]` and `[^xmod-kjs]` footnotes.
