---
title: The Twilight Forest
summary: "An enchanted forest dimension; the pack uses only its fae-fitting mobs, to be spawned in the overworld by InControl."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/twilightforest-client.toml
  - minecraft/config/twilightforest-common.toml
---

# The Twilight Forest

**Mod ID:** `twilightforest` `4.8.3345` (`twilightforest-1.21.1-4.8.3345-universal.jar`)

## What it adds

- A dimension, the Twilight Forest, reached through a portal: an item from the `twilightforest:portal/activator` item tag (by default `#c:gems/diamond`) thrown into a pool of water ringed with plants.
- 22 biomes and 21 structures (hollow hills, the Lich tower, the labyrinth, the hydra lair, the knight stronghold, troll caves and more) with boss progression. The dimension and its dimension type are data files, so they always register.
- Registers 80 entity types, 660 items (block items included), 523 blocks and 2 recipe types, `twilightforest:drying` and `twilightforest:uncrafting`; the jar holds 538 recipes and 530 advancements.
- The Uncrafting Table (`twilightforest:uncrafting_table`; disabled entirely in this pack by the author's call, 2026-11-17: `disableUncraftingTable = true`), magic tree cores, wood and stone sets, armour and tools, charms and boss trophies.
- No overworld worldgen: the jar has no biome modifiers, and its biomes, structures and features are used only by its own generator.

## Role in the pack

Installed only for its mobs ([0011 Fae and fantasy mobs](../../../decisions/0011-fae-and-fantasy-mobs.md), the author, 2026-10-29). [InControl](../core-and-tooling/incontrol.md) will spawn them in overworld biomes; the dimension will be disabled and the bosses go unused. Drops and EMI hiding come later (backlog B-022).

- **Shortlist, strong fae fit** (every ID checked in the entity dump):
  - `twilightforest:redcap`: a hostile small goblin that lights TNT; the redcap is a Border-ballad goblin.
  - `twilightforest:redcap_sapper`: a redcap variant with an ironwood pickaxe.
  - `twilightforest:kobold`: a hostile small goblin that comes in groups and steals bread.
  - `twilightforest:skeleton_druid`: a hostile ranged caster skeleton.
  - `twilightforest:wraith`: a hostile flying ghost.
  - `twilightforest:hostile_wolf` and `twilightforest:mist_wolf`: hostile pale wolves, the second a larger variant.
  - `twilightforest:deer` and `twilightforest:raven`: passive wildlife.
- **Some fit:** `twilightforest:troll`, `twilightforest:tiny_bird`, `twilightforest:boar`, `twilightforest:dwarf_rabbit` and `twilightforest:quest_ram`.
- **Spawning outside the dimension:** their spawn checks are vanilla monster or animal rules, or a light-level check (skeleton druid, hostile wolf). Nothing ties them to the dimension, its structures or its progression lock. Redcaps, kobolds and wraiths otherwise appear only in Twilight Forest structures, so InControl is their only source in the overworld.
- **Ways to disable the dimension** (none set yet):
  - `disablePortalCreation = true` under `[Portal Settings]` turns portal creation off entirely (now `false`).
  - `portalUnlockedByAdvancement` pointed at an advancement nobody gets, as a second lock (now empty, so the portal is open).
  - Emptying the `twilightforest:portal/activator` item tag with KubeJS or a datapack, as a backup.
  - The dimension still registers, so an operator could still teleport there.
- **Drops that only make sense in Twilight Forest**, to replace later: skeleton druids drop `twilightforest:torchberries`, trolls `twilightforest:magic_beans`, deer `twilightforest:raw_venison`, ravens `twilightforest:raven_feather`, and the death tome (`twilightforest:death_tome`, not on the shortlist) `twilightforest:magic_map_focus`. The quest ram pays out Twilight Forest items. Redcaps, kobolds, wraiths, tiny birds, boars and both wolves drop vanilla items or nothing.
- **The four magic trees are to be disabled and hidden** (the Tree of Time, the Tree of Transformation, the Miner's Tree and the Sorting Tree; the author's call, 2026-11-19, backlog B-037): their saplings, logs, cores (`twilightforest:transformation_log_core` and the like) and wood sets, wherever they come from. Until then the pack adds them nowhere: the [tree hosts](../../../archive/proposals/tree-hosts.md) skip their Dynamic Trees species.

## Dependencies

- It requires no other pack mod.
- **Required by:** [Dynamic Trees for The Twilight Forest](../../../archive/mods-legacy/dttwilightforest.md).
- **Bundled in the jar** (plain text): s.tf-asm, a nested jar.
- **Used with:** [InControl](../core-and-tooling/incontrol.md), which is to place its mobs (a pack plan, not a dependency).

## Config

- [twilightforest-common.toml](../../../../minecraft/config/twilightforest-common.toml): portal settings (`disablePortalCreation`, `portalUnlockedByAdvancement`, `portalCreationPermission`, `originDimension`, `allowPortalsInOtherDimensions`); new-player settings (`newPlayersSpawnInTF` and `portalForNewPlayer`, both false); the Uncrafting Table (`disableUncrafting`, `disableUncraftingTable`, recipe and mod blacklists); magic tree core ranges; shield parrying; boss drop chests and multiplayer boss scaling. All at defaults except `disableUncraftingTable = true` (the author's call, 2026-11-17).
- [twilightforest-client.toml](../../../../minecraft/config/twilightforest-client.toml): client options such as cicada sounds, screen shake, trophy rotation and locked-biome toasts.
- [AttributeFix](../../../archive/mods-legacy/attributefix.md) made a folder for it, [attributefix/twilightforest/](../../../../minecraft/config/attributefix/twilightforest/), with three attribute files (clone count, shield strength, minion count).

## Integration points

- [Artifacts](../../../archive/mods-legacy/artifacts.md) *(disabled in pack)*: tags its chests into `artifacts:campsite_chests` (inactive while Artifacts is disabled).
- [Create](../core-and-tooling/create.md): tags its magic log cores, roots, fireflies and cicadas as `create:tree_attachments`, and its fiery block as a passive boiler heater (`create:passive_boiler_heaters`, through `#c:storage_blocks/fiery`).
- [Curios API](../../../archive/mods-legacy/curios.md): compat classes, and the `curios:charm` and `curios:head` item tags (charms of life and keeping; trophies and skull candles).
- [EMI](../core-and-tooling/emi.md) and [JEI](../../../archive/mods-legacy/jei.md): recipe-viewer plugins (`compat/emi`, `compat/jei`) for its recipe types.
- [Farmer's Delight](../../../archive/mods-legacy/farmersdelight.md): adds its content to the `farmersdelight:heat_sources`, `farmersdelight:compost_activators` and `farmersdelight:cabbage_roll_ingredients` tags.
- [Jade](../../../archive/mods-legacy/jade.md): a Jade plugin (`compat/jade`).
- Outside the pack, the jar also carries code or data for The One Probe, REI, Cosmetic Armor Reworked, the Aether, Alex's Caves, Ars Nouveau, Create Crafts & Additions, Forbidden & Arcanus, Immersive Engineering and Randomium.
- [C2ME](../performance/c2me.md) ships its own rule marking two of its options (`optimizeStructureWeightSampler`, `suppressGhostMushrooms`) as incompatible with this Twilight Forest version; both are left at "default" in its config.

## Test pack

`test`: adds 660 items, 523 blocks, 80 entity types and worldgen; its 2 recipe types are not on the closed light list.

## Open questions

- When the portal lock goes in (B-022 step 2). Until then the portal works with the default diamond activator.
- EMI hiding is per item now, since the 12 Twilight biomes keep all their flora in the overworld ([B-035](../../../archive/proposals/twilight-biomes-overworld.md), done 2026-11-21), so the namespace can't be hidden whole: B-022 step 3 must leave the overworld biomes' plants and blocks visible, and B-037 hides the magic trees. How cleanly a partial hide works (items, recipes, the advancement tab) is still to see.
- It loads and runs with the pack: the author saw `spooky_forest` and `enchanted_forest` working in game (2026-11-18) beside Create 6.0.10, Sodium, Iris and C2ME; Distant Horizons is disabled. Open: its mobs outside the dimension, since InControl's rule files (`minecraft/config/incontrol/*.json`) are all empty (2 bytes) and no rules exist yet (B-022).
- Twilight declares no Curios dependency (its `neoforge.mods.toml` lists only neoforge and minecraft); Curios is installed and the pack relies on it (the Beaked Mask's Curios head slot), so Twilight never runs without it.
- Side effects of the always-registered dimension in other mods' dimension lists.
- latest.log: 3 FATAL "Did not find boss room from exit 3 - EPIC FAIL" lines, logged from C2ME worker threads during structure generation; whether C2ME's threading is involved is unknown. Still possible.

## Sources

- Installed jar `twilightforest-1.21.1-4.8.3345-universal.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/twilightforest-client.toml`, `minecraft/config/twilightforest-common.toml`.
