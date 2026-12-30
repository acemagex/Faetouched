---
title: The Twilight Forest
summary: "An enchanted forest mod; its dimension is closed, and the pack uses its fae-fitting mobs and 12 of its biomes in the overworld."
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/twilightforest-client.toml
  - minecraft/config/twilightforest-common.toml
  - minecraft/kubejs/client_scripts/faetouched_twilight_hidden.js
  - minecraft/kubejs/server_scripts/faetouched_magic_trees.js
  - minecraft/kubejs/data/twilightforest/loot_table/**
---

# The Twilight Forest

**Mod ID:** `twilightforest` `4.8.3345` (`twilightforest-1.21.1-4.8.3345-universal.jar`)

## What it adds

- A dimension, the Twilight Forest, reached through a portal: an item from the `twilightforest:portal/activator` item tag (by default `#c:gems/diamond`) thrown into a pool of water ringed with plants.
- 22 biomes and 21 structures (hollow hills, the Lich tower, the labyrinth, the hydra lair, the knight stronghold, troll caves and more) with boss progression. The dimension and its dimension type are data files, so they always register.
- Registers 80 entity types, 660 items (block items included), 523 blocks and 2 recipe types, `twilightforest:drying` and `twilightforest:uncrafting`; the jar holds 538 recipes and 530 advancements.
- The Uncrafting Table (`twilightforest:uncrafting_table`; disabled entirely in this pack by the author's call, 2026-11-17: `disableUncraftingTable = true`), magic tree cores, wood and stone sets, armour and tools, charms and boss trophies.
- No overworld worldgen of its own: the jar has no biome modifiers. Where the pack places its biomes, their structures, features and locks come along, so the pack holds them back (next section).

## Role in the pack

Installed for its mobs and 12 of its biomes ([0011 Fae and fantasy mobs](../../../decisions/0011-fae-and-fantasy-mobs.md), the author, 2026-10-29). [InControl](../core-and-tooling/incontrol.md) will spawn them in overworld biomes; the dimension is closed and the bosses go unused.

- **Twelve biomes in the overworld,** under their own IDs, because the pattern of the leaves' colour goes by biome ID.
  - Each needs a biome file, an injector, `#minecraft:is_overworld`, and to be taken out of the `valid_*_biomes` tags. Those files need `"replace": true`: tags merge, and without it Twilight's landmarks would stand there.
  - Three more need their lock dropped: swamp, dark forest and fire swamp (`twilight/restrictions/`).
  - The author kept all their plants and left the small ruins out.
  - The dark forest brings its roof of hardened leaves, about 14 blocks above the ground. That is accepted; `biome_mask` of `dark_forest_canopy` switches it off (read in the jar).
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
- **The dimension is closed** (the author, 2026-12-23): `disablePortalCreation = true` under `[Portal Settings]`, so no new portal can be made.
  - A portal made before keeps working, both ways: the setting only stops new ones.
  - `portalUnlockedByAdvancement` stays empty. Pointed at an advancement nobody gets, it would shut existing portals too, in both directions, and trap a survival player who is inside. An ID that doesn't exist is ignored.
  - The dimension still registers, so an operator can still teleport there.
- **Items with no source left are hidden in EMI**, except those our designs name (`NAMED` in the tool: steeleaf, knightmetal, fiery and arctic materials, carminite, naga scale, the stacking-effect berries and a few more), which stay listed; their new sources are [left for later](../../../world/worldgen/dimensions.md#open-material-crop--economy-hooks-unfinalized). The list is in [faetouched_twilight_hidden.js](../../../../minecraft/kubejs/client_scripts/faetouched_twilight_hidden.js); `node tools/twilight-closed.js --data <game folder>` works the list out: it takes the dimension's chests, creatures and terrain out of the recipe graph and keeps what the 12 overworld biomes, the kept mobs (once they spawn, B-022) and recipes still give (`--why <item>` explains one, `--check` compares, `--write` updates). Run `--write` after giving a hidden item a pack source. Hidden items still exist and work, their recipes stay, and spawn eggs stay listed.
- **Drops that only make sense in Twilight Forest**, to replace later: skeleton druids drop `twilightforest:torchberries`, trolls `twilightforest:magic_beans`, deer `twilightforest:raw_venison`, ravens `twilightforest:raven_feather`, and the death tome (`twilightforest:death_tome`, not on the shortlist) `twilightforest:magic_map_focus`. The quest ram pays out Twilight Forest items. Redcaps, kobolds, wraiths, tiny birds, boars and both wolves drop vanilla items or nothing.
- **The four magic trees are out** (the Tree of Time, the Tree of Transformation, the Miner's Tree and the Sorting Tree; the author's call, 2026-11-19): [faetouched_magic_trees.js](../../../../minecraft/kubejs/server_scripts/faetouched_magic_trees.js) removes every recipe that makes something of their woods, other mods' signs, boats, shelves and doors included; the one loot table with their saplings (`tree_cache`) lost them; their core ranges are 0, which stops Twilight's own core blocks, placed ones too (a magic tree that already grew as a Dynamic Tree keeps a working core: that add-on's core block ignores the switch, and only its transformation core reads the range); EMI hides them. The advancement `twilightforest:arborist` can't be earned. The [tree hosts](../../../archive/proposals/tree-hosts.md) skip their Dynamic Trees species.

## Dependencies

- It requires no other pack mod.
- **Required by:** [Dynamic Trees for The Twilight Forest](../../../archive/mods-legacy/dttwilightforest.md), one person's unofficial port (`dannykim2011` on GitHub; the official addon stops at Forge 1.20.1). It comes from a plain link, so Prism never offers an update: look there by hand before a new Twilight Forest goes in.
- **Bundled in the jar** (plain text): s.tf-asm, a nested jar.
- **Used with:** [InControl](../core-and-tooling/incontrol.md), which is to place its mobs (a pack plan, not a dependency).

## Config

- [twilightforest-common.toml](../../../../minecraft/config/twilightforest-common.toml): portal settings (`disablePortalCreation`, `portalUnlockedByAdvancement`, `portalCreationPermission`, `originDimension`, `allowPortalsInOtherDimensions`); new-player settings (`newPlayersSpawnInTF` and `portalForNewPlayer`, both false); the Uncrafting Table (`disableUncrafting`, `disableUncraftingTable`, recipe and mod blacklists); magic tree core ranges; shield parrying; boss drop chests and multiplayer boss scaling. All at defaults except `disablePortalCreation = true`, the four core ranges at 0 and `disableUncraftingTable = true` (the author's call, 2026-11-17).
- [twilightforest-client.toml](../../../../minecraft/config/twilightforest-client.toml): client options such as cicada sounds, screen shake, trophy rotation and locked-biome toasts.
- **Weather from cloud blocks is off** (the author, 2026-12-24): `cloudBlockPrecipitationDistance = 0` in both files, for smoothness. Normal weather stays as it is. The jar reads the setting in three places, each only for its own `CloudBlock`: the rain drawn and heard under one (`CloudEvents`), what one does to the ground below it (`CloudBlock.randomTick`), and an extra to the game's "does it rain here" (`BlockHooks.isRainingAt`), which never turns a yes into a no and at 0 hands the game's answer on unchanged.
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

- How the partial EMI hide looks in the game: untested. Recipes of hidden items may still show when looked up from an ingredient.
- Whether to shut existing portals too (above).
- It loads and runs with the pack: the author saw `spooky_forest` and `enchanted_forest` working in game (2026-11-18) beside Create 6.0.10, Sodium, Iris and C2ME; Distant Horizons is disabled. Open: its mobs outside the dimension, since InControl's rule files (`minecraft/config/incontrol/*.json`) are all empty (2 bytes) and no rules exist yet (B-022).
- Twilight declares no Curios dependency (its `neoforge.mods.toml` lists only neoforge and minecraft); Curios is installed and the pack relies on it (the Beaked Mask's Curios head slot), so Twilight never runs without it.
- Side effects of the always-registered dimension in other mods' dimension lists.
- latest.log: 3 FATAL "Did not find boss room from exit 3 - EPIC FAIL" lines, logged from C2ME worker threads during structure generation; whether C2ME's threading is involved is unknown. Still possible.

## Sources

- Installed jar `twilightforest-1.21.1-4.8.3345-universal.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/twilightforest-client.toml`, `minecraft/config/twilightforest-common.toml`.
