# Config drift after mod updates (Fable week item 8, 2026-11-12)

One run of `tools/config-drift.js` on 2026-11-12: git history from branch `reserve/2026-11-18-fable` (which left `main` at c361aba), jars, mod list and live config files from the main instance folder. It changes no config. The tool's own output is the second half of this report; the first half says how to read it and what in it looks worth acting on.

Run it again with `node tools/config-drift.js --out <file.md>` from the main folder (add `--live <instance folder>` from a worktree, which has no jars).

## What the tool compares

For each tracked file under `minecraft/config/` (the pack has no `defaultconfigs` files in git), three things:

1. **Its git history.** The *baseline* is the newest commit of the file in which the owning mod's version, read from `reference/modlist.csv` as committed, did not change. A commit that changes a config together with its mod's version is read as the game rewriting the file after an update, not as the pack's choice. Git history starts on 2026-10-09, so nothing older can be a baseline.
2. **The live file**, which is what the installed jar last wrote. Keys in it and not in the baseline *appeared*; keys in the baseline and not in it *vanished*.
3. **The jar.** A key whose last part occurs in no class of any jar in `minecraft/mods/` is reported as unknown: a setting nothing reads.

Defaults are compared only where the file itself records them, in `# Default:` comment lines. NeoForge writes those for numbers and some mods (JEI) write their own; 89 of the pack's 196 TOML files have at least one. A default that changed for a true/false or text setting in a NeoForge config is invisible to this tool, and so is every default in Create's configs, which carry no such comments. No jar in the pack ships a default config file under the same name as a tracked one, so that check found nothing.

## Findings worth a look

Checked by hand in the jars or the files where it says so; the rest is the tool's word.

1. **Supplementaries changed a default and the pack kept the old value.** `functional.cannon.plunderer.naval_raid_chance` had default 0.75 in 3.9.9 and has 0.4 in 4.0.2; the file still says 0.75, because NeoForge keeps a value that is already there. The setting's meaning changed too (from "chance of a naval wave" to "chance for some of a wave to arrive by boat"), and its neighbour `naval_raid_plunderer_chance` is gone. The pack never chose 0.75: it is the old default, frozen. Both file versions read by hand.
2. **Old config files that nothing reads any more**, each with keys no jar knows:
   - `astages-client.toml` and `astages-common.toml` in the config root. AStages 2.5.3 writes `config/astages/astages-client.toml` and `astages-common.toml` (in git since `32591bb`; corrected 2026-11-17, this said "not in git"); the root files date from January 2026, and the strings `Enable Titles` and `Tick Structure Updating` occur nowhere in the 2.5.3 jar (searched: 0 hits in 578 entries).
   - `platform-client.toml`: `emissive` occurs nowhere in Platform 1.4.2 (0 hits in 330 entries).
   - `emixx/emixx-client.toml`: EMI++ 2.1.0 has `stackGroups` but not `enableStackGroups` or the other three keys.
   - `effortless.toml` and `effortless-client.toml`: 13 of 15 and 5 of 6 keys unknown to Effortless Building 4.2. Not checked by hand.
   - `jei/jei-client.ini` and `jei/jei-debug.ini`: JEI 19.70 keeps its settings in `jei/client/`; the old file's `lowMemorySlowSearchEnabled` is in no class of the jar (0 hits in 2,995 entries).
3. **Keys that were renamed or removed by an update** (the old key's value is lost, the new one starts at its default):
   - Amendments 2.1.10 to 2.2.5: `misc.handle_holder_item_size` became `misc.candle_holder_item_size`; `general.no_enhanced_block_entities_warn` is gone.
   - Sound Culling 1.0.0 to 2.1.0: the whole file was replaced. `maxSoundsPerRegion = 3` is gone; 12 new keys, among them a `rules` list and `preset = "CUSTOM"`.
   - JEI 19.57 to 19.70: `advanced.lowMemorySlowSearchEnabled` gone; `lists.drawBackground` changed type, from `false` to `NONE`.
4. **New settings nobody has looked at** (all at their defaults): Sophisticated Building's `BalancedBreaking` section (9 keys, off by default), Supplementaries' grouper, pignata and lead knots, Waystones' `teleports.enableDurability = true` and `warpPlateCooldownTime`, Amendments' fence-to-wall connections and `pets_follow_teleports`, Explorer's Compass' `importXaeroWaypoints`, JEI's 12 new client keys, Better End's `entity.give_guide_book = true`.
5. **Values that changed in an update commit.** Waystones' `warpRequirements` gained two entries (scrolls and fleeting memorials cost no XP), which is the mod's new default list replacing the old one. BCLib's `rendering.fog_density` went from 1 to 0.3 in fc2b06e, a commit about biome pictures: that looks like the pack's or the game's change, not the mod's; worth a glance.
6. **Config files of mods that are disabled or gone**: 10 files, listed below (Distant Horizons, Antique Atlas, Particle Rain and the backpack tab mod are disabled; Custom Machinery, Lean Object and Nature's Compass are not in the mod list).
7. **44 files have no mod the tool can name.** Most were last written in January 2026, before the git history starts, and have names of mods that are not in the mod list (`createsifter`, `createvintageneoforged`, `create_central_kitchen`, `create_dragons_plus`, `easymagic`, `visualworkbench`, `zombieawareness`, `enchantinginfuser`, `tectonic`, `continuity`, `ctov`, and others): probably leftovers of removed mods. Checked by file date only, not one by one.
8. **53 backup files** (`-1.toml.bak` and one `.old`) sit in the instance's config folder, for 38 configs. They are not in git. NeoForge writes one when it replaces a config file it could not read or correct, so each marks a file that was reset at some point; what was lost in each was not examined.

## What is noise in the output

- `everycomp-entries.toml`, `lambdynlights.toml`, `jade/plugins.json`, `jade/sort-order.json`, `biomesoplenty/biome_toggles.json` and JEI's `recipe-category-sort-order.ini` keep one key per block, entity, plugin or biome. Their "appeared" keys are other mods' content showing up (Every Compat picked up 78 leaves types from the Dynamic Trees add-ons), and their "unknown" keys are names built in code. Long runs under one parent are folded into one line.
- "Known only to another jar" is weak in both directions: `create_version` in BCLib's files is read by WorldWeaver (true), `name` in a datapack file matches almost any jar (coincidence).
- `particlerain.json` is checked against a disabled jar.
- The live folder moves while the game or another session runs: two runs of the same tool version half an hour apart gave 13 and 14 drifted files, because JEI's sort order file had changed in between.

## Limits

- Nothing was run in game. "Dead" means "no jar holds the name", not "tested".
- The baseline rule trusts `reference/modlist.csv` as committed. A mod updated without the list being regenerated looks unchanged, and a pack edit made in the same commit as a mod update is read as the mod's rewrite.
- A file is tied to a mod by its name: exact mod ID, the ID plus an ending such as `-common`, or an entry in `tools/config-drift-map.json` (nine entries so far, each mod ID from the mod list; Create's bundled Flywheel and Ponder were confirmed in its `META-INF/jarjar/`). There is no looser guess, after a first version tied `create_central_kitchen-client.toml` to Create.
- Formats read: TOML, JSON, JSON5 and JSON with comments, `.properties`, `.ini`, `.cfg`. Not read: YAML (3 files), `.snbt`, text and data files (29 tracked files in all, listed below).
- Lists are one value: an entry added to a list shows as a changed value, not as a new key.
- Three mistakes found and fixed during this run, all now covered by the tool's tests: Lithium's `mixin.chunk.no_locking` was reported as unknown until class and package names were split at slashes (Lithium's options are the package names of its mixins); JEI's version was taken from a disabled add-on that also lists the mod ID `jei`, which hid JEI's drift; and Explorer's Compass has a disabled row and an enabled row with the same mod ID, so an enabled row now wins. Each was found by reading the output, not by a check: other mods may be mis-read in ways nobody has noticed yet.

## The tool's output

### Summary

- Config files tracked: 481 (452 read, 29 in a format this tool does not read).
- Files whose keys or defaults drifted from their baseline: 16 (156 keys appeared, 6 vanished, 3 defaults changed).
- Files whose values changed while the mod was updated: 5.
- Files with keys no installed jar seems to know: 15.
- Files where the jar ships a default with keys the pack's file lacks: 0.
- Configs of mods that are disabled or gone: 10. Files with no mod named: 44.
- Jars read for their own configs: 152; searched for unknown keys: 268. Jars not found: 0. Files or jars that failed to parse: 0.

### Keys and defaults that drifted

#### minecraft/config/amendments-client.toml

Mod `amendments`: 1.21-2.1.10 to 1.21-2.2.5. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0, fa0509e. Live file: as committed.

- Appeared (5):
  - `misc.candle_holder_item_size` = `0.625` (default `0.625`)
  - `misc.hotbar_slot_animation.speed` = `2.5` (default `2.5`)
  - `misc.hotbar_slot_animation.wrap` = `true`
  - `misc.hotbar_slot_animation.opaque_behavior` = `"IN_BACKGROUND"`
  - `buckets.axolotl_variants` = `true`
- Vanished (2):
  - `general.no_enhanced_block_entities_warn`, was `false`
  - `misc.handle_holder_item_size`, was `0.625`

#### minecraft/config/amendments-common.toml

Mod `amendments`: 1.21-2.1.10 to 1.21-2.2.5. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0, fa0509e. Live file: as committed.

- Appeared (5):
  - `misc.pets_follow_teleports` = `true`
  - `connections.fences_to_walls_and_bars` = `true`
  - `connections.wooden_to_nether_fences` = `true`
  - `connections.wall_signs` = `true`
  - `bubble_column.bubble_column_grates` = `true`

#### minecraft/config/betterend/generator.json

Mod `betterend`: 21.0.36 to 21.0.39. Baseline: 5eb630f (2026-10-09), rewritten with the mod in fa0509e. Live file: as committed.

- Appeared (1):
  - `entity.give_guide_book` = `true`

#### minecraft/config/everycomp-entries.toml

Mod `everycomp`: 1.21-2.11.56, unchanged. Baseline: fa0509e (2026-10-29). Live file: changed since the last commit.

- Appeared (78):
  - `types.leaves_type.dtterralith.*`: 66 keys, such as `tall_dark_oak`
  - `types.leaves_type.dttwilightforest.*`: 12 keys, such as `twilight_oak`

#### minecraft/config/explorerscompass-client.toml

Mod `explorerscompass`: 1.21.1-neoforge-1.6.0 to 1.21.1-neoforge-2.0.01. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (2):
  - `Client.importXaeroWaypoints` = `true`
  - `Client.structurePreviewLootMarkers` = `true`

#### minecraft/config/immersive_paintings/common_config.toml

Mod `immersive_paintings`: 0.7.9 to 0.8.0. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (1):
  - `canOnlyBeDestroyedByPlayer` = `false`

#### minecraft/config/jade/plugins.json

Mod `jade`: 15.10.6+neoforge, unchanged. Baseline: fa0509e (2026-10-29). Live file: changed since the last commit.

- Appeared (1):
  - `ftbquests.barrier` = `true`

#### minecraft/config/jade/sort-order.json

Mod `jade`: 15.10.6+neoforge, unchanged. Baseline: fa0509e (2026-10-29). Live file: changed since the last commit.

- Appeared (1):
  - `ftbquests:barrier` = `null`

#### minecraft/config/jei/client/default/jei-client.ini

Mod `jei`: 19.57.0.451 to 19.70.0.467. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (12):
  - `search.searchCompletionEnabled` = `false` (default `false`)
  - `search.maxSearchCompletionRows` = `5` (default `5`)
  - `lists.shrinkToFit` = `true` (default `true`)
  - `ingredientList.overlaysEnabled` = `true` (default `true`)
  - `ingredientList.compactInventoryEffects` = `true` (default `true`)
  - `ingredientList.hideIngredientsWhenNotSearching` = `false` (default `false`)
  - `input.guiResizeEnabled` = `true` (default `true`)
  - `input.smoothScrollingEnabled` = `true` (default `true`)
  - `recipes.recipeGuiWidth` = `198` (default `198`)
  - `recipes.maxRecipeGuiColumns` = `2` (default `2`)
  - `recipes.navigationMode` = `PAGED` (default `PAGED`)
  - `lookups.maxColumns` = `9` (default `9`)
- Vanished (1):
  - `advanced.lowMemorySlowSearchEnabled`, was `false`
- Default changed (1):
  - `lists.drawBackground`: default `false` to `NONE`; the file has `NONE`

#### minecraft/config/jei/client/jei-client.ini

Mod `jei`: 19.57.0.451 to 19.70.0.467. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (12):
  - `search.searchCompletionEnabled` = `false` (default `false`)
  - `search.maxSearchCompletionRows` = `5` (default `5`)
  - `lists.shrinkToFit` = `true` (default `true`)
  - `ingredientList.overlaysEnabled` = `true` (default `true`)
  - `ingredientList.compactInventoryEffects` = `true` (default `true`)
  - `ingredientList.hideIngredientsWhenNotSearching` = `false` (default `false`)
  - `input.guiResizeEnabled` = `true` (default `true`)
  - `input.smoothScrollingEnabled` = `true` (default `true`)
  - `recipes.recipeGuiWidth` = `198` (default `198`)
  - `recipes.maxRecipeGuiColumns` = `2` (default `2`)
  - `recipes.navigationMode` = `PAGED` (default `PAGED`)
  - `lookups.maxColumns` = `9` (default `9`)
- Vanished (1):
  - `advanced.lowMemorySlowSearchEnabled`, was `false`
- Default changed (1):
  - `lists.drawBackground`: default `false` to `NONE`; the file has `NONE`

#### minecraft/config/jei/client/recipe-category-sort-order.ini

Mod `jei`: 19.57.0.451 to 19.70.0.467. Baseline: 32591bb (2026-10-09), rewritten with the mod in fa0509e. Live file: changed since the last commit.

- Appeared (3):
  - `visible.=feywild` = `fey_altar`
  - `visible.=betternether` = `forge`
  - `visible.=ftbquests` = `quest`

#### minecraft/config/sophisticatedbuilding-client.toml

Mod `sophisticatedbuilding`: 5.0.2 to 5.1.2. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (1):
  - `Gameplay.balancedBreaking` = `false`

#### minecraft/config/sophisticatedbuilding-server.toml

Mod `sophisticatedbuilding`: 5.0.2 to 5.1.2. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (9):
  - `BalancedBreaking.*`: 9 keys, such as `enabled`

#### minecraft/config/soundculling.json

Mod `soundculling`: 1.0.0 to 2.1.0. Baseline: 5eb630f (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (12):
  - `configVersion` = `2`
  - `enabled` = `true`
  - `preset` = `"CUSTOM"`
  - `adaptiveCulling` = `true`
  - `adaptiveStartPerSecond` = `50`
  - `adaptiveFullPerSecond` = `180`
  - `adaptiveStrength` = `0.8`
  - `directionalPriority` = `true`
  - `distancePriority` = `true`
  - `protectPlayerSounds` = `true`
  - `spatialNeighborRadius` = `1`
  - `rules` = `[{"pattern":"minecraft:entity.player.attack.*","a…`
- Vanished (1):
  - `maxSoundsPerRegion`, was `3`

#### minecraft/config/supplementaries-common.toml

Mod `supplementaries`: 1.21.1-3.9.9 to 1.21.1-4.0.2. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (9):
  - `redstone.grouper.enabled` = `true`
  - `redstone.grouper.compare_entities` = `true`
  - `functional.rope.lead_knots` = `true`
  - `functional.cannon.plunderer.naval_raid_when_no_land` = `true`
  - `functional.cannon.plunderer.naval_raid_min_boats` = `1` (default `1`)
  - `functional.cannon.plunderer.naval_raid_max_boats` = `2` (default `2`)
  - `building.blackboard.connected_gui` = `true`
  - `building.pignata.enabled` = `true`
  - `building.pignata.heal_interval` = `10` (default `10`)
- Vanished (1):
  - `functional.cannon.plunderer.naval_raid_plunderer_chance`, was `0.5`
- Default changed (1):
  - `functional.cannon.plunderer.naval_raid_chance`: default `0.75` to `0.4`; the file has `0.75`, the value it had before

#### minecraft/config/waystones-common.toml

Mod `waystones`: 21.1.33 to 21.1.46. Baseline: 5eb630f (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

- Appeared (4):
  - `general.allowEveryoneToManageGlobalWaystones` = `false`
  - `general.warpPlateCooldownTime` = `20`
  - `teleports.enableDurability` = `true`
  - `compatibility.fixVanillaTeleportBug` = `false`

### Values that changed while the mod was updated

A value that differs from the baseline in a file whose mod has a new version: the mod reset or migrated it, or the pack changed it in the same commit as the update.

#### minecraft/config/bclib/client.json

Mod `bclib`: 21.0.26 to 21.0.28. Baseline: 5eb630f (2026-10-09), rewritten with the mod in fc2b06e. Live file: as committed.

  - `rendering.fog_density`: `1` to `0.3`

#### minecraft/config/betterend/generator.json

Mod `betterend`: 21.0.36 to 21.0.39. Baseline: 5eb630f (2026-10-09), rewritten with the mod in fa0509e. Live file: as committed.

  - `modify_version`: `"21.0.36"` to `"21.0.39"`

#### minecraft/config/jei/client/default/jei-client.ini

Mod `jei`: 19.57.0.451 to 19.70.0.467. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

  - `lists.drawBackground`: `false` to `NONE`

#### minecraft/config/jei/client/jei-client.ini

Mod `jei`: 19.57.0.451 to 19.70.0.467. Baseline: 32591bb (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

  - `lists.drawBackground`: `false` to `NONE`

#### minecraft/config/waystones-common.toml

Mod `waystones`: 21.1.33 to 21.1.46. Baseline: 5eb630f (2026-10-09), rewritten with the mod in 0ed61a0. Live file: as committed.

  - `worldGen.wildWaystonesDimensionAllowList`: `["minecraft:the_end", "minecraft:overwo…` to `["minecraft:overworld", "minecraft:the_…`
  - `teleports.warpRequirements`: `["[is_not_interdimensional] scaled_add_…` to `["[is_not_interdimensional] scaled_add_…`

### Keys no installed jar seems to know

The last part of the key appears in no class of any jar in the mods folder, compared without case or punctuation. Such a setting is probably dead, unless the mod builds its key names in code. Keys that are data (IDs, numbers) are not checked. A file where more than a quarter of the keys are unknown is probably data or built in code: it gets one line.

- `minecraft/config/astages-client.toml` (`astages`, 2 of 2): `Client Configs for AStages Mod.Enable Experiments for LevelChunk`, `Client Configs for AStages Mod.Enable Experiments for LevelChunkSecti…`
- `minecraft/config/astages-common.toml` (`astages`, 2 of 4): `Configs for AStages Mod.Enable Titles`, `Configs for AStages Mod.Tick Structure Updating`
- `minecraft/config/everycomp-entries.toml` (`everycomp`, 223 of 1036): `types.wood_type.betternether.gloomwood_transition`, `types.leaves_type.biomeswevegone.flowering_spirit`, `types.leaves_type.chipped.apple_acacia`, `types.leaves_type.chipped.cherry_acacia`, `types.leaves_type.chipped.dead_acacia`, `types.leaves_type.chipped.frosted_acacia`, `types.leaves_type.chipped.golden_acacia`, `types.leaves_type.chipped.golden_apple_acacia`, `types.leaves_type.chipped.golden_cherry_acacia`, `types.leaves_type.chipped.magenta_flower_acacia`, `types.leaves_type.chipped.orange_acacia`, `types.leaves_type.chipped.red_acacia`, ...
- `minecraft/config/jei/jei-client.ini` (`jei`, 1 of 49): `performance.lowMemorySlowSearchEnabled`
- `minecraft/config/jei/jei-debug.ini` (`jei`, 2 of 7): `debug.crashingTestItemsEnabled`, `debug.crashingTestRecipesEnabled`
- `minecraft/config/jei/recipe-category-sort-order.ini` (`jei`, 2 of 11): `adeptcraft`, `custommachinery`
- `minecraft/config/lambdynlights.toml` (`lambdynlights`, 6 of 263): `light_sources.settings.entities.minecraft.spawner_minecart`, `light_sources.settings.entities.minecraft.llama_spit`, `light_sources.settings.entities.minecraft.evoker_fangs`, `light_sources.settings.entities.minecraft.command_block_minecart`, `light_sources.settings.entities.minecraft.ominous_item_spawner`, `light_sources.settings.entities.minecraft.fishing_bobber`
- `minecraft/config/particlerain.json` (`particlerain`, 2 of 42): `wind.strengthVariance`, `ripple.useResourcepackResolution`
- `minecraft/config/platform-client.toml` (`platform`, 1 of 1): `Emissive Textures.emissive_textures`

Mostly unknown (not listed key by key):

- `minecraft/config/biomesoplenty/biome_toggles.json` (`biomesoplenty`): 69 of 69
- `minecraft/config/effortless-client.toml` (`effortlessbuilding`): 5 of 6
- `minecraft/config/effortless.toml` (`effortlessbuilding`): 13 of 15
- `minecraft/config/emixx/emixx-client.toml` (`emixx`): 4 of 4
- `minecraft/config/jei/client/recipe-category-sort-order.ini` (`jei`): 4 of 15
- `minecraft/config/watut-item-arm-adjustments.json` (`watut`): 9 of 10

#### Known only to another jar

Not in the mod's own jar, but the name occurs in another one: usually a library the mod uses, sometimes a coincidence. Weak evidence either way.

- `astages` (`minecraft/config/astages-common.toml`): 2 key names, such as `Title color`, `Enable Logs`; found in `Terrastorage-1.3.2+1.21-1.21.1.jar`, `entityculling-neoforge-1.11.3-mc1.21.1.jar`
- `bclib` (2 files, such as `minecraft/config/bclib/client.json`): 2 key names, such as `create_version`, `modify_version`; found in `worldweaver-21.0.30.jar`
- `betterend` (4 files, such as `minecraft/config/betterend/biomes_toggle.json`): 2 key names, such as `create_version`, `modify_version`; found in `worldweaver-21.0.30.jar`
- `betterfortresses` (`minecraft/config/betterfortresses/neoforge-1_21/itemframes.json`): 1 key names, such as `defaultItem`; found in `YungsApi-1.21.1-NeoForge-5.1.9.jar`
- `betternether` (5 files, such as `minecraft/config/betternether/biomes_toggle.json`): 2 key names, such as `create_version`, `modify_version`; found in `worldweaver-21.0.30.jar`
- `effortlessbuilding` (`minecraft/config/effortless.toml`): 1 key names, such as `blacklistedItems`; found in `Item-Obliterator-NeoForge-MC1.21.1-2.3.0.jar`
- `enchdesc` (`minecraft/config/enchdesc.json`): 2 key names, such as `translate`, `color`; found in `BetterEnd-21.0.39.jar`
- `everycomp` (`minecraft/config/everycomp-entries.toml`): 297 key names, such as `white_sandstone`, `blue_sandstone`, `black_sandstone`; found in `BiomesOPlenty-neoforge-1.21.1-21.1.0.14.jar`, `stonezone-1.21-2.11.21-neoforge.jar` and 34 more
- `jade` (`minecraft/config/jade/plugins.json`): 28 key names, such as `framed_item_frame`, `framed_block_generic`, `backtank_capacity`; found in `FramedBlocks-10.6.3.jar`, `JadeAddons-1.21.1-NeoForge-6.1.2.jar` and 14 more
- `jei` (2 files, such as `minecraft/config/jei/client/recipe-category-sort-order.ini`): 14 key names, such as `=create_mechanical_extruder`, `=createdieselgenerators`, `=createoreexcavation`; found in `create_mechanical_extruder-1.21.1-2.2.2-6.0.10.jar`, `createdieselgenerators-1.21.1-1.3.15.jar` and 6 more
- `lambdynlights` (`minecraft/config/lambdynlights.toml`): 212 key names, such as `zombie_horse`, `axolotl`, `egg`; found in `FarmersDelight-1.21.1-1.3.4.jar`, `Jade-1.21.1-NeoForge-15.10.6.jar` and 36 more
- `particlerain` (`minecraft/config/particlerain.json`): 3 key names, such as `blockVolume`, `resolution`, `renderStyle`; found in `Jade-1.21.1-NeoForge-15.10.6.jar`, `Explorer's Compass Enhance-1.21.1-neoforge-2.0.1.jar` and 1 more
- `paxi` (2 files, such as `minecraft/config/paxi/datapacks/adeptcraft_machines/data/adeptcraft/machine/test_machine.…`): 7 key names, such as `name`, `block`, `components`; found in `AI-Improvements-1.21-0.5.3.jar`, `BetterEnd-21.0.39.jar` and 1 more
- `solonion` (`minecraft/config/solonion.json`): 2 key names, such as `entries`, `isWhitelist`; found in `BetterEnd-21.0.39.jar`, `CreativeCore_NEOFORGE_v2.13.51_mc1.21.1.jar`
- `sophisticatedbackpacks` (`minecraft/config/sophisticatedbackpacks-server.toml`): 14 key names, such as `additionalCompactingShapes`, `additionalCompactingShapeOverrides`, `voidAlwaysEnabled`; found in `sophisticatedcore-1.21.1-1.5.19.2434.jar`
- `supplementaries` (`minecraft/config/supplementaries-client.toml`): 3 key names, such as `collision_force`, `collision_inertia`, `collision_considers_entity_hitbox`; found in `amendments-1.21-2.2.5-neoforge.jar`

### Default files shipped in the jar

No jar ships a default with keys the pack's file lacks.


### Configs of mods that are disabled or gone

- `minecraft/config/DistantHorizons.toml`: `distanthorizons` is disabled
- `minecraft/config/antique-atlas.toml`: `antique_atlas` is disabled
- `minecraft/config/custommachinery-common.toml`: `custommachinery` is not in the mod list now
- `minecraft/config/leanobject.toml`: `leanobject` is not in the mod list now
- `minecraft/config/naturescompass-client.toml`: `naturescompass` is not in the mod list now
- `minecraft/config/naturescompass-common.toml`: `naturescompass` is not in the mod list now
- `minecraft/config/particlerain.json`: `particlerain` is disabled
- `minecraft/config/particlerain/config.json`: `particlerain` is disabled
- `minecraft/config/yukamibackpacktab-client.toml`: `yukamibackpacktab` is disabled
- `minecraft/config/yukamibackpacktab/screen_offsets.json`: `yukamibackpacktab` is disabled

### Not looked at

- No mod named (44), so no version or jar check: `minecraft/config/SoundPhysicsPerfected.json5`, `minecraft/config/bc_particle/config.json5`, `minecraft/config/better-advanced-tooltips-client.toml`, `minecraft/config/borninconfiguration-general.toml`, `minecraft/config/colorwheel-client.toml`, `minecraft/config/configlibtxf-example.json5`, `minecraft/config/connector.json`, `minecraft/config/continuity.json`, `minecraft/config/create_central_kitchen-client.toml`, `minecraft/config/create_central_kitchen-common.toml`, `minecraft/config/create_dragons_plus-client.toml`, `minecraft/config/create_dragons_plus-common.toml`, `minecraft/config/create_dragons_plus-server.toml`, `minecraft/config/createsifter-client.toml`, `minecraft/config/createsifter-server.toml`, `minecraft/config/createvintageneoforged-client.toml`, `minecraft/config/createvintageneoforged-common.toml`, `minecraft/config/createvintageneoforged-server.toml`, `minecraft/config/ctov-common.toml`, `minecraft/config/easymagic-client.toml`, `minecraft/config/easymagic-common.toml`, `minecraft/config/easymagic-server.toml`, `minecraft/config/enchantinginfuser-server.toml`, `minecraft/config/fabric/indigo-renderer.properties`, `minecraft/config/fml.toml`, `minecraft/config/inventorymending.json5`, `minecraft/config/jeresources-common.toml`, `minecraft/config/midnightlib.json`, `minecraft/config/more_chest_variants.json5`, `minecraft/config/neoforge-client.toml`, `minecraft/config/neoforge-common.toml`, `minecraft/config/neoforge-server.toml`, `minecraft/config/tectonic.json`, `minecraft/config/transition.json`, `minecraft/config/trender.json`, `minecraft/config/vanillin-client.toml`, `minecraft/config/visualworkbench-client.toml`, `minecraft/config/visualworkbench-common.toml`, `minecraft/config/whitenoise-client.toml`, `minecraft/config/zombieawareness/ClientConfig.toml`, `minecraft/config/zombieawareness/Features.toml`, `minecraft/config/zombieawareness/General.toml`, `minecraft/config/zombieawareness/MobLists.toml`, `minecraft/config/zombieawareness/PlayerRulesAndLists.toml`
- Format not read (29): `minecraft/config/bettercaves/README.txt`, `minecraft/config/bettercaves/neoforge-1_21_1/README.txt`, `minecraft/config/betterfortresses/README.txt`, `minecraft/config/betterfortresses/neoforge-1_21/README.txt`, `minecraft/config/drippyloadingscreen/options.txt`, `minecraft/config/emi-accelerator/emi-accelerator.txt`, `minecraft/config/emi.css`, `minecraft/config/fancymenu/custom_gui_screens.txt`, `minecraft/config/fancymenu/customizablemenus.txt`, `minecraft/config/fancymenu/legacy_checklist.txt`, `minecraft/config/fancymenu/options.txt`, `minecraft/config/fancymenu/user_variables.db`, `minecraft/config/kiwi-client.yaml`, `minecraft/config/kiwi-common.yaml`, `minecraft/config/konkrete/locals/de_de.local`, `minecraft/config/konkrete/locals/en_us.local`, `minecraft/config/konkrete/locals/pl_pl.local`, `minecraft/config/konkrete/locals/pt_br.local`, `minecraft/config/lightingwand-common.yaml`, `minecraft/config/paxi/datapacks/adeptcraft_machines/pack.mcmeta`, `minecraft/config/reliable_recipes/recipe_example.json.disabled`, `minecraft/config/reliable_remover/removal_example.json.disabled`, `minecraft/config/streamsreflowing/bank_features/.guide_version`, `minecraft/config/streamsreflowing/bank_features/.withdrew_2_13_2`, `minecraft/config/streamsreflowing/bank_features/GUIDE.md`, `minecraft/config/streamsreflowing/bank_features/README.md`, `minecraft/config/streamsreflowing/bank_styles/.guide_version`, `minecraft/config/streamsreflowing/bank_styles/GUIDE.md`, `minecraft/config/streamsreflowing/bank_styles/README.md`
- Jars not found (0): none
- Failed to parse (0): none
- In the instance but never committed (13): `minecraft/config/chunky`, `minecraft/config/craftingtweaks`, `minecraft/config/defaultoptions`, `minecraft/config/easy_npc`, `minecraft/config/ftblibrary-client.snbt`, `minecraft/config/ftbquests-client.snbt`, `minecraft/config/ftbteams-server.snbt`, `minecraft/config/ftbxmodcompat.snbt`, `minecraft/config/inventoryessentials`, `minecraft/config/resourceful-config-web.json`, `minecraft/config/spark`, `minecraft/config/world_preview`, `minecraft/config/zfastnoise.mixin.properties`
- Backup files in the instance (53): `amendments-client`, `amendments-common`, `bits_n_bobs-common`, `bits_n_bobs-server`, `craftingtweaks-common`, `create-client`, `create-server`, `createcobblestone-common`, `createdieselgenerators-server`, `create_jetpack-common`, `crittersandcompanions-common.toml`, `ctov-common`, `defaultoptions-common`, `dynamictrees-server`, `everycomp-client`, `everycomp-common`, `everycomp-entries`, `everycomp-hazardous`, `explorerscompass-client`, `explorerscompass-common`, `farmersdelight-client`, `farmersdelight-common`, `forgivingvoid-common`, `gravestonecurioscompat-common`, `inventoryessentials-common`, `moonlight-client`, `moonlight-common`, `naturescompass-common`, `neoforge-common`, `sophisticatedbackpacks-server`, `sophisticatedbuilding-client`, `sophisticatedbuilding-common`, `sophisticatedbuilding-server`, `sophisticatedcore-client`, `stonezone-hazardous`, `supplementaries-client`, `supplementaries-common`, `waystones-common`
