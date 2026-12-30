---
title: FTB Quests
summary: "A quest book with chapters, tasks and rewards, edited in game; the planned home of the pack's contracts and story choices."
kind: reference
status: active
updated: 2026-12-30
---

# FTB Quests

**Mod ID:** `ftbquests` `2101.1.42` (`ftb-quests-neoforge-2101.1.42.jar`)

## What it adds

- A quest book of chapters and quests, made and edited in game; its description is "Lets you easily create and play with quests".
- Task types include item, fluid, energy, kill, location, dimension, biome, structure, advancement, stat, observation, interaction, checkmark, stage and custom; reward types include item, loot, choice, random, command, XP and XP levels, advancement, stage, toast, currency and custom. The currency reward pays nothing here: it needs an economy mod, and the pack has none.
- 2101.1.39 (2026-11-16): quests and images resize and rotate in place; WebP images, animated ones in quest descriptions; dependency lines shown or hidden per dependency; observation tasks accept fluid blocks; custom tasks get a Recipe Focus Item that opens in the recipe viewer; the server no longer trusts the client about observation progress.
- Blocks and items of its own, among them a quest book, loot crates, a loot crate opener, task screens, barrier, stage barrier and detector blocks; the book, opener and screens have crafting recipes in `data/ftbquests/recipe/`.
- Quest progress is held per FTB team, so a party shares it.

## Role in the pack

Installed on 2026-11-04 (in the mod list since commit `c745df2`) for the contracts and the story's choices. [Contracts](../../../gameplay/progression/contracts-and-choices.md) and [exclusive choices](../../../gameplay/progression/contracts-and-choices.md) build on it. That contracts are quests is the author's choice (2026-10-24); how they are gated is open.

## Dependencies

- **Requires:** [Architectury](../../../archive/mods-legacy/architectury.md), [FTB Library](../../../archive/mods-legacy/ftblibrary.md), [FTB Teams](../../../archive/mods-legacy/ftbteams.md).
- **Optional:** [FTB XMod Compat](../../../archive/mods-legacy/ftbxmodcompat.md), which carries its links to other mods.
- **Required by:** [AStages FTB Quests](../../../archive/mods-legacy/astages_ftbquests.md), [EasyNPC x FTB Quests Compat](../../../archive/mods-legacy/easynpc_ftbq_compat.md).

## Config

Its client config lives in the main folder's `minecraft/config/`, not in git yet. No quests exist yet, so there is no `config/ftbquests/` folder.

## Integration points

- None in its own jar beyond item filtering; links to KubeJS, JEI, Jade, Patchouli and stage mods come through [FTB XMod Compat](../../../archive/mods-legacy/ftbxmodcompat.md).
- Its Stage reward writes KubeJS stages (player tags) or FTB team stages, never [Astages](astages.md) stages, so a bridge is needed. The installed one, [AStages FTB Quests](../../../archive/mods-legacy/astages_ftbquests.md), will probably fail when a reward is claimed ([why, and the other way](../../../gameplay/progression/stage-mechanics-reference.md#bridges-into-astages)).

## Test pack

`test`: adds blocks and items.

## Open questions

- Registry counts wait for the next dump; the dumps predate it.
- Where the quest files should live in git (`config/ftbquests/`), once quests exist.

## Sources

- Read in `2101.1.38` (2026-11-17) and the changelog of `2101.1.39`, not reread since; installed version: `reference/modlist.csv`.
