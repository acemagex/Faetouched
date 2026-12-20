---
type: Mod
title: FTB Quests
description: A quest book with chapters, tasks and rewards, edited in game; the planned home of the pack's contracts and story choices.
resource: https://www.curseforge.com/minecraft/mc-mods/ftb-quests-forge
tags: [pack-tooling, quests]
mods: { ftbquests: "2101.1.41" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/ftb-quests-neoforge-2101.1.39.jar
    title: Installed jar, META-INF/neoforge.mods.toml, task and reward classes, data folder, read 2026-11-17
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, required_by)
  - id: choices
    resource: /gameplay/progression/contracts-and-choices.md
    title: How exclusive choices would work (Fable week F5), FTB Quests read in the installed jar 2026-11-12
  - id: market
    resource: /archive/proposals/stock-demand-market.md
    title: The market, defined and buildable (Fable week F2)
  - id: cl
    resource: https://www.curseforge.com/minecraft/mc-mods/ftb-quests-forge/files/9650792
    title: FTB Quests 2101.1.39 (CurseForge file 9650792) changelog, read 2026-11-26
---

# What it adds

- A quest book of chapters and quests, made and edited in game; its description is "Lets you easily create and play with quests".[^jar]
- Task types include item, fluid, energy, kill, location, dimension, biome, structure, advancement, stat, observation, interaction, checkmark, stage and custom; reward types include item, loot, choice, random, command, XP and XP levels, advancement, stage, toast, currency and custom.[^jar]
- 2101.1.39 (2026-11-16): quests and images resize and rotate in place; WebP images, animated ones in quest descriptions; dependency lines shown or hidden per dependency; observation tasks accept fluid blocks; custom tasks get a Recipe Focus Item that opens in the recipe viewer; the server no longer trusts the client about observation progress.[^cl]
- Blocks and items of its own, among them a quest book, loot crates, a loot crate opener, task screens, barrier, stage barrier and detector blocks; the book, opener and screens have crafting recipes in `data/ftbquests/recipe/`.[^jar]
- Quest progress is held per FTB team, so a party shares it.[^choices-branches]

# Role in the pack

Installed on 2026-11-04 (in the mod list since commit `c745df2`) for the contracts and the story's choices. [Contracts](/gameplay/progression/contracts-and-choices.md) and [exclusive choices](/gameplay/progression/contracts-and-choices.md) build on it; nothing is decided yet.

# Dependencies

- **Requires:** [Architectury](/archive/mods-legacy/architectury.md), [FTB Library](/archive/mods-legacy/ftblibrary.md), [FTB Teams](/archive/mods-legacy/ftbteams.md).[^meta]
- **Optional:** [FTB XMod Compat](/archive/mods-legacy/ftbxmodcompat.md), which carries its links to other mods.[^meta]
- **Required by:** [AStages FTB Quests](/archive/mods-legacy/astages_ftbquests.md), [EasyNPC x FTB Quests Compat](/archive/mods-legacy/easynpc_ftbq_compat.md).[^meta]

# Config

Its client config lives in the main folder's `minecraft/config/`, not in git yet. No quests exist yet, so there is no `config/ftbquests/` folder.

# Integration points

- None in its own jar beyond item filtering; links to KubeJS, JEI, Jade, Patchouli and stage mods come through [FTB XMod Compat](/archive/mods-legacy/ftbxmodcompat.md).[^jar]
- Its Stage reward writes KubeJS stages (player tags) or FTB team stages, never [Astages](/mods/astages.md) stages, so a bridge is needed for Astages locks.[^choices]
- Its Currency reward has no provider for [Create Numismatics](/archive/mods-legacy/numismatics.md).[^market]

# Test pack

`test`: adds blocks and items.

# Open questions

- Registry counts wait for the next dump; the dumps predate it.
- Where the quest files should live in git (`config/ftbquests/`), once quests exist.

[^jar]: Installed jar `ftb-quests-neoforge-2101.1.38.jar`, read 2026-11-17.
[^meta]: `reference/mod-meta.json`: dependencies and required_by.
[^choices]: [How exclusive choices would work](/gameplay/progression/contracts-and-choices.md), "The three stage stores" and its FTB Quests footnotes.
[^choices-branches]: [How exclusive choices would work](/gameplay/progression/contracts-and-choices.md), "Exclusive branches (FTB Quests)".
[^market]: [The market, defined and buildable](/archive/proposals/stock-demand-market.md).
[^cl]: FTB Quests 2101.1.39 (CurseForge file 9650792) changelog, read 2026-11-26.
