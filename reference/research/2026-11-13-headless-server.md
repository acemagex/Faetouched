# Headless test server: the first real runs (2026-11-13)

Fable week item 12. `tools/headless-test.js` started the pack three times as a dedicated NeoForge 21.1.265 server in `C:/Users/Ace/faetouched-headless`, outside the project, and stopped it each time. Pack content (configs, KubeJS scripts and data) came from the branch `reserve/2026-11-18-fable`; the jars from the main folder's `minecraft/mods`. Nothing in the project, the Prism instance or the author's worlds was written to. How to run it: the README's "Testing the pack on a headless server".

Later (2026-11-21): runs pin other sessions' uncommitted changes to HEAD by default, and the cheap ways to run worldgen checks (the quick surface check, which tier, when to time) are in the testing loop playbook, "Headless server runs" (`knowledge/playbooks/testing-loop.md`).

## What was found

- **The pack runs as a dedicated server.** With only the 30 client-only jars left out (232 of 262 jars), the server was up 57 seconds after launch, made a new world, answered the probe and stopped with exit code 0, 87 seconds in all. No crash report. With the test-pack playbook's tier-full list left out too (164 jars) it took 53 seconds. So a check of scripts and recipes costs about a minute and a half, against the client's much longer launch.
- **The pack's own content loads clean on a server.** KubeJS's startup and server logs hold no errors. All 105 `faetouched:` recipes of the game's last export (2026-11-10) are on the server, none has an ingredient that matches nothing, and none failed to parse. All 228 IDs written in the pack's scripts and data resolve (one more, `minecraft:ore_drops`, is a loot formula name and sits on the ignore list). The pack's 13 loot tables loaded.
- **Other mods' data has faults the client hides in a long log**, all listed below: 33 recipes fail to parse (Dramatic Doors 24 for doors of Biomes We've Gone and Chipped that do not exist, Cosmetic Armours, Create Deco, and the two Regions Unexplored cutting recipes); 11 Beautify loot tables fail to parse, and 158 more Beautify loot tables and 54 recipes sit in the pre-1.21 folders the game never reads, so those tables and recipes do not exist in the game (what the blocks then drop was not tested); Recipes For Create's 7,237 recipes sit in the old folder too, which answers the test-pack playbook's open question: none of them load on 1.21.1.
- **Client classes asked for on the server**, 8 kinds in the full run. From the console output, in both tiers: the `struts` mod's mixin (`RenderSystem`) and BetterX's Wover end biome source (`Screen`, when KubeJS's script engine looked at the class); the source of `MenuScreens$ScreenConstructor` was not traced. In the full run only: C2ME's `uncapvd` mixins (client options and fog), and 166 requests for model classes (`ModelResourceLocation`, `BlockModel`, `BlockColors`) that sit beside 71 ScalableLux errors ("Failed to analyze class ... for dynamic lighting, this will impact performance"), so ScalableLux or LambDynamicLights is the likely source; not confirmed. NeoForge refused each and the server went on.
- **The recipe export differs by 179 recipes**, all `feywild:`, a mod that is not installed (item 9 found the same stale file in the export). Nothing else differs between the client's export and the server in the full run; in the test-tier run Just Enough Breeding's 144 viewer recipes are also absent, as the playbook expects.

## What these runs do not show

- Nothing was played: no player joined, no chunk beyond the spawn area was made, no recipe was crafted, no loot table rolled. "Loads" means the server parsed it and holds it.
- A mod that works on a server only while nobody uses it would pass. The client classes above are the place to look first.
- The ID check reads quoted `namespace:path` strings. IDs built from parts in a script (the metal scripts build most of theirs) are checked only through what they produce: the recipes, items and tags that exist afterwards.
- Recipe files not loaded and with no condition (40: Create Ore Excavation 30, Cosmetic Armours 6, others 4) were not traced to a cause each; the 33 parse failures account for some.
- The main folder has mods the branch's playbook list does not know (FTB Quests, Easy NPC, spark, Chunky and others, added after the list was generated): they were kept in every run.
- Three runs, no repeat for timing; the times are single measurements on this machine (31 GB RAM, 6 GB heap).

## What was downloaded, and the EULA

- `neoforge-21.1.265-installer.jar` (6,992,412 bytes, SHA-1 `25ce1d35d619ccfd3080076fa5758c18e11a9778`, matching the maven's `.sha1`) from `https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.265/`, by `headless-test.js setup`.
- The installer then fetched the Minecraft 1.21.1 server and its libraries itself, as it always does: from `piston-meta.mojang.com`, `piston-data.mojang.com`, `libraries.minecraft.net` and `maven.neoforged.net` (its log: `C:/Users/Ace/faetouched-headless/installer/install-output.log`). Nothing else was downloaded.
- **The runs were made with `--accept-eula`**, which writes `eula=true` in the scratch server: a dedicated server does not start without it. This is the Minecraft EULA the author's game account already runs under, but the author was not asked first; the file is `C:/Users/Ace/faetouched-headless/server/eula.txt`, and deleting the scratch folder removes it.
- The scratch folder holds 833 MB (the server, copies of the jars, three run folders with console output). It can be deleted as a whole.

## The runs

| Run (UTC) | Mods | Result |
|---|---|---|
| 19:18 | test tier, 164 jars | Server up in 56 s and stopped cleanly. The tool's first version reported three false failures, fixed afterwards: the probe called a method KubeJS hides (`Ingredient.getItems`), refused client classes were counted as mod loading errors, and `minecraft:ore_drops` was taken for an ID. |
| 19:21 | test tier, 164 jars | All checks passed; 53 s to up, 84 s in all. 30,764 recipes, 16,326 loot tables, 199 registries. |
| 19:23 | full tier, 232 jars | All checks passed; the tool's report follows, unedited. |

---

## The tool's report of the full-tier run


Result: all 12 checks passed (some are worth a look).

| Check | Result | What was seen |
|---|---|---|
| The server starts | pass | "Done" after 57 s (16.402 s of that making the world) |
| No crash report | pass | none written |
| The server stops cleanly | pass | exit code 0 after the stop command |
| Mods load on a server | pass | 232 jars loaded with no mod loading error |
| No client code is touched | look | 8 client classes were asked for on the server (NeoForge refused them and the server went on) |
| KubeJS loads without errors | pass | 0 errors and 80 warnings in its startup and server logs |
| The probe reports | pass | 200 registries, 30908 recipes, 16326 loot tables |
| Every pack recipe resolves | pass | 105 faetouched: recipes loaded; of the 105 in the game's last export, 0 are missing; of the 0 IDs the scripts write out in full, 0 are missing; 0 have an ingredient that matches nothing; 0 failed to parse |
| Mods' recipes load | look | 30908 recipes loaded; 33 of other mods failed to parse; 40 recipe files in the jars are not loaded and have no condition (removed by a script, or failed); 0 have an ingredient that matches nothing |
| Every ID the pack writes resolves | pass | 228 resolve; 0 do not; 0 belong to mods left out of this run; 1 are on the ignore list |
| Loot tables load | look | 16326 loaded; of 9814 files in the jars and the pack, 0 are not loaded (15 more are switched off by a condition); 11 problems in the log |
| The server log | look | 661 ERROR lines and 1116 WARN lines in logs/latest.log |

### The run

- When: 2026-11-13T19:23:55Z (UTC). Minecraft 1.21.1, NeoForge 21.1.265, Java 21 (`C:/Users/Ace/AppData/Roaming/PrismLauncher/java/java-runtime-delta/bin/java.exe`), 6 GB heap, normal world.
- Pack content from `C:\Users\Ace\reserve-worktrees\Faetouched-fable` (641 files of config, kubejs); jars from `C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched\minecraft\mods`.
- Server folder: `C:\Users\Ace\faetouched-headless\server`, port 58674 on 127.0.0.1 only. The world, logs and copied configs there are made new each run.
- Mods: 262 jars, 232 given to the server, 30 left out (drop list: `full`).
- Time: 92 s in all, 57 s until the server was up. Stopped because the probe finished.

### Mods left out

By the mod's own metadata (client-only) (30):

- `appleskin-neoforge-mc1.21-3.0.9.jar` (appleskin): its neoforge.mods.toml asks for Minecraft and NeoForge on the client side only
- `betterbiomeblend-1.5.2.jar` (betterbiomereblend): Prism's index (from the download site) marks it client-side
- `BetterF3-11.0.3-NeoForge-1.21.1.jar` (betterf3): Prism's index (from the download site) marks it client-side
- `better_climbing-neoforge-4.jar` (better_climbing): Prism's index (from the download site) marks it client-side
- `chunksfadein-neoforge-3.0.26-1.21.jar` (chunksfadein): its neoforge.mods.toml asks for Minecraft and NeoForge on the client side only
- `Controlling-neoforge-1.21.1-19.0.5.jar` (controlling): Prism's index (from the download site) marks it client-side
- `CutThrough-v21.1.0-1.21.1-NeoForge.jar` (cutthrough): Prism's index (from the download site) marks it client-side
- `Ding-1.21-NeoForge-1.5.0.jar` (ding): Prism's index (from the download site) marks it client-side
- `emiffect-neoforge-2.1.6+mc1.21.1.jar` (emiffect): Prism's index (from the download site) marks it client-side
- `emi_accelerator-1.1.4.jar` (emi_accelerator): Prism's index (from the download site) marks it client-side
- `emi_enchanting-0.1.2+1.21+neoforge.jar` (emi_enchanting): Prism's index (from the download site) marks it client-side
- `extra-mod-integrations-all-neoforge-1.0.3+1.21.1.jar` (extra_mod_integrations): Prism's index (from the download site) marks it client-side
- `fast-ip-ping-v1.0.12-mc1.21.1-neoforge.jar` (fastipping): its neoforge.mods.toml asks for Minecraft and NeoForge on the client side only
- `highlight-neoforge-1.21-3.0.0.jar` (highlight): Prism's index (from the download site) marks it client-side
- `ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar` (immediatelyfast): its neoforge.mods.toml asks for Minecraft and NeoForge on the client side only
- `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` (iris): its neoforge.mods.toml asks for Minecraft and NeoForge on the client side only
- `mcqoy-0.4.1+neo-1.21.jar` (mcqoy): Prism's index (from the download site) marks it client-side
- `melody_neoforge_1.0.10_MC_1.21.jar` (melody): Prism's index (from the download site) marks it client-side
- `modelfix-1.21-1.10.jar` (modelfix): Prism's index (from the download site) marks it client-side
- `MouseTweaks-neoforge-mc1.21-2.26.1.jar` (mousetweaks): Prism's index (from the download site) marks it client-side
- `ponderjs-neoforge-1.21.1-2.4.0.jar` (ponderjs): Prism's index (from the download site) marks it client-side
- `reliable_recount-neoforge-1.21.1-2.0.3.jar` (reliable_recount): Prism's index (from the download site) marks it client-side
- `rolling-down-in-the-deep-0.2.1+1.21.1-neoforge.jar` (rolling_down_in_the_deep): Prism's index (from the download site) marks it client-side
- `Searchables-neoforge-1.21.1-1.0.2.jar` (searchables): Prism's index (from the download site) marks it client-side
- `smoothswapping-0.9.3.2-1.21.1-neoforge.jar` (smoothswapping): Prism's index (from the download site) marks it client-side
- `sodium-neoforge-0.8.13+mc1.21.1.jar` (sodium): its neoforge.mods.toml asks for Minecraft and NeoForge on the client side only
- `soundculling-2.1.0.jar` (soundculling): its neoforge.mods.toml asks for Minecraft and NeoForge on the client side only
- `steppy-neoforge-1.21.1-1.3.1.jar` (steppy): Prism's index (from the download site) marks it client-side
- `world_preview-1.3.1.jar` (world_preview): Prism's index (from the download site) marks it client-side
- `yeetusexperimentus-neoforge-87.0.0.jar` (yeetusexperimentus): Prism's index (from the download site) marks it client-side

### Client classes asked for on the server

NeoForge refused each one and the server went on; whatever asked may lack a feature, or may crash later on a path this run did not take. The lines around each in the console output name the mod.

- `com/mojang/blaze3d/systems/RenderSystem` (1 times)
- `net/minecraft/client/Options` (1 times)
- `net/minecraft/client/renderer/LevelRenderer` (1 times)
- `net/minecraft/client/gui/screens/MenuScreens$ScreenConstructor` (1 times)
- `net/minecraft/client/renderer/block/model/BlockModel` (25 times)
- `net/minecraft/client/resources/model/ModelResourceLocation` (126 times)
- `net/minecraft/client/color/block/BlockColors` (15 times)
- `net/minecraft/client/gui/screens/Screen` (2 times)

### KubeJS

Logs found: client.log, server.log, startup.log. Startup: 0 errors, 0 warnings. Server: 0 errors, 80 warnings.

80 of the warnings are other mods' recipes that KubeJS could not read and handed back to the game ("Falling back to vanilla"): createdieselgenerators 28, cosmeticarmoursmod 27, dramaticdoors 24, createdeco 1.

The first warnings:

- KubeRecipe.java#90: Failed to parse recipe 'createdieselgenerators:mixing/biodiesel[create:mixing]'! Falling back to vanilla: Failed to read required component 'ingredients: either<create:sized_fluid_ingredient, ingredient>[]' - java.lang.IllegalStateException
- KubeRecipe.java#90: Failed to parse recipe 'cosmeticarmoursmod:gilded_netherite_crown_rec[minecraft:smithing_transform]'! Falling back to vanilla: Failed to read required component 'template: ingredient' - java.lang.IllegalStateException: Failed to parse eithe
- KubeRecipe.java#90: Failed to parse recipe 'dramaticdoors:tall_bwg_bulbis_door[minecraft:crafting_shaped]'! Falling back to vanilla: Failed to read required component 'key: pattern<optional_ingredient>' - java.lang.IllegalStateException: Failed to parse either
- KubeRecipe.java#90: Failed to parse recipe 'createdieselgenerators:mixing/pink_concrete[create:mixing]'! Falling back to vanilla: Failed to read required component 'ingredients: either<create:sized_fluid_ingredient, ingredient>[]' - java.lang.IllegalStateExcep
- ... and 76 more

### Recipes

30908 recipes loaded: 105 with a `faetouched:` ID, 0 with a `kubejs:` ID (made by a script without an explicit ID).

The scripts build their recipe IDs from parts, so none could be read from the script text.

Against the game's export in `C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched\minecraft\local\visualizer` (written 2026-11-10T21:36:09.145Z), 31087 recipes, 105 of them the pack's: 179 are not on the server (feywild 179); 0 are on the server only (none). The export came from the full pack in the game, so mods left out of this run, and mods changed since, show up here.

Recipes with an ingredient that matches no item (an empty tag or a missing item): 0, of which the pack's: 0.

Recipes that failed to parse, from the log: 33 (dramaticdoors 24, cosmeticarmoursmod 6, fcru 2, createdeco 1).

- `dramaticdoors:tall_bwg_bulbis_door`: com.google.gson.JsonParseException: Map entry '#' : Failed to parse either. First: Not a json array: {"item":"biomeswevegone:bulbis_door"}; Second: No key tag in MapLike[{"item":"biomeswevegone:bulbis_door"}]; Unknown re
- `dramaticdoors:tall_bwg_nightshade_door`: com.google.gson.JsonParseException: Map entry '#' : Failed to parse either. First: Not a json array: {"item":"biomeswevegone:nightshade_door"}; Second: No key tag in MapLike[{"item":"biomeswevegone:nightshade_door"}]; Un
- `cosmeticarmoursmod:copper_helmet_reclaimed_rec`: com.google.gson.JsonParseException: Failed to parse either. First: Not a json array: {"id":"minecraft:vine"}; Second: No key tag in MapLike[{"id":"minecraft:vine"}]; No key item in MapLike[{"id":"minecraft:vine"}]; Faile
- `dramaticdoors:tall_chipped_sliding_warped_door`: com.google.gson.JsonParseException: Map entry '#' : Failed to parse either. First: Not a json array: {"item":"chipped:sliding_warped_door"}; Second: No key tag in MapLike[{"item":"chipped:sliding_warped_door"}]; Unknown 
- `dramaticdoors:short_bwg_ether_door`: com.google.gson.JsonParseException: Failed to parse either. First: Not a json array: {"item":"biomeswevegone:ether_door"}; Second: No key tag in MapLike[{"item":"biomeswevegone:ether_door"}]; Unknown registry key in Reso
- `dramaticdoors:short_bwg_nightshade_door`: com.google.gson.JsonParseException: Failed to parse either. First: Not a json array: {"item":"biomeswevegone:nightshade_door"}; Second: No key tag in MapLike[{"item":"biomeswevegone:nightshade_door"}]; Unknown registry k
- `createdeco:placard`: com.google.gson.JsonParseException: Failed to parse either. First: Not a json array: {"id":"minecraft:white_dye"}; Second: No key tag in MapLike[{"id":"minecraft:white_dye"}]; No key item in MapLike[{"id":"minecraft:whit
- `cosmeticarmoursmod:copper_boots_reclaimed_rec`: com.google.gson.JsonParseException: Failed to parse either. First: Not a json array: {"id":"minecraft:vine"}; Second: No key tag in MapLike[{"id":"minecraft:vine"}]; No key item in MapLike[{"id":"minecraft:vine"}]; Faile
- ... and 25 more

Recipe files in the kept jars and the pack: 14894. Not loaded and with no condition in the file: 40 (a script removed them, another mod replaced or removed them, or they failed). Switched off by a condition: 1433.

Not loaded, by source: createoreexcavation-1.21-1.6.8.jar 30, CosmeticArmours - 1.6.0.0 - 1.21.1 - NeoForge.jar 6, farmers-cutting-regions-unexplored-1.21.1-1.1b-neoforge.jar 2, create-extended-wrenches-1.21.1-2.0.2.jar 1, createdeco-2.1.3.jar 1.

7298 recipe files sit in the pre-1.21 folder `data/<namespace>/recipes/`, which 1.21.1 never reads: Recipes For Create-1.2.1.jar 7237, beautify-neoforge-1.21.1-2.0.2.jar 54, BetterNether-21.0.30.jar 3, supplementaries-1.21.1-4.0.2-neoforge.jar 3, chipped-neoforge-1.21.1-4.0.2.jar 1.

### IDs

Every quoted `namespace:path` in the pack's `kubejs/` scripts and data and in `datapacks/` was looked up in what the server holds: 200 registries (93378 IDs with recipes and loot tables) and 4671 tags.

Resolved: 228. Not resolved: 0.

- none

On the ignore list in `tools/headless-test.json`: `minecraft:ore_drops`.

### Loot tables

16326 loot tables loaded. Files in the kept jars and the pack: 9814. Not loaded: 0. Switched off by a condition: 15.

- none

Loot table problems in the log: 11.

- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/dark_oak_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/dark_oak_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:dark_oak_
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/crimson_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/crimson_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:crimson_tre
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/birch_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/birch_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:birch_trellis",
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/oak_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/oak_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:oak_trellis","prope
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/warped_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/warped_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:warped_trelli
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/acacia_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/acacia_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:acacia_trelli
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/jungle_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/jungle_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:jungle_trelli
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/lamp_jar - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/lamp_jar3","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:lamp_jar","properties":{"fill_l
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/mangrove_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/mangrove_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:mangrove_
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/spruce_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/spruce_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:spruce_trelli
- Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/hanging_pot - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/fern_pot","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:hanging_pot","properties":{"p

208 loot table files sit in the pre-1.21 folder `data/<namespace>/loot_tables/`, which 1.21.1 never reads: beautify-neoforge-1.21.1-2.0.2.jar 158, BetterNether-21.0.30.jar 37, variantsandventures-neoforge-1.0.28+mc1.21.1.jar 7, dtbwg-1.1.0-BETA02.jar 5, endermanoverhaul-neoforge-1.21.1-2.0.3.jar 1.

### The server log

661 ERROR lines, 1116 WARN lines. Other data files that failed to parse: 11. Tags that failed to load: 241.

ERROR lines by the logger that wrote them, with the first of each:

- KubeJS/ (241): Couldn't load tag everycomp:ch/dtbetterend/pythadendron_leaves as it is missing following references: 
- net.neoforged.fml.common.asm.RuntimeDistCleaner/DISTXFORM (172): Attempted to load class com/mojang/blaze3d/systems/RenderSystem for invalid dist DEDICATED_SERVER
- ScalableLux/ (166): Failed to analyze class "class net.minecraft.world.level.block.state.BlockState" for dynamic lighting, this will impact performance.
- net.minecraft.world.item.crafting.RecipeManager/ (33): Parsing error loading recipe dramaticdoors:tall_bwg_bulbis_door: com.google.gson.JsonParseException: Map entry '#' : Failed to parse either. First: Not a json array: {"item":"biomeswevegone:bulbis_door"}; Second: No key tag in MapLike[{"item":"biomeswevegone:bulbis_door"}]; Unknown registry key in R
- Moonlight/ (19): Fabric API detected! This is not a Fabric mod, so please don't report related issues to MoonlightLib or its dependent(s). This can usually happen when using Connector, or when using a mod that does NOT have a native Neoforge implementation. This can easily lead to poor compatibility and other bizarr
- net.minecraft.world.level.storage.loot.LootDataType/ (11): Couldn't parse element ResourceKey[minecraft:root / minecraft:loot_table]:beautify:blocks/dark_oak_trellis - No key value in MapLike[{"type":"minecraft:loot_table","name":"beautify:blocks/dark_oak_lichen_trellis","conditions":[{"condition":"minecraft:block_state_property","block":"beautify:dark_oak_
- Dynamic Trees/ (5): Error whilst loading type "Family" with name "dtru:yellow_bioshroom": [sound] Could not get sound type from "minecraft:cherry_wood".
- Every Compat/ (3): Every Compat registered blocks make up more than one third of your registered blocks, taking up memory and load time.
- bclib/ (3): Failed fixing Level-Data.
- com.dtteam.dynamictrees.api.registry.TypedRegistry/ (2): Error constructing Species 'dtru:willow': Could not find type for 'dynamictrees:swamp_oak' (will use default).
- net.minecraft.server.ServerAdvancementManager/ (2): Parsing error loading custom advancement minecraft:recipes/decorations/chest: No key criteria in MapLike[{}]
- net.neoforged.fml.loading.moddiscovery.ModFile/LOADING (1): Access transformer file META-INF/accesstransformer.cfg provided by mod pride does not exist!
- terrastorage/ (1): Configuration property 'enable_item_favoriting' is missing from the config file, using default value instead.
- patchouli/ (1): Failed to load book betterend:guidebook defined by mod betterend, skipping
- Fabric Resource Conditions/ (1): Failed to parse resource conditions for file of type recipe with id lightingwand:repair, skipping: Unknown resource condition key: lightingwand:repair_recipe

Tags with entries that do not exist, by namespace: everycomp 241. The missing entries follow each "Couldn't load tag" line in the console output.

Data files:

> **Note, 2026-11-17:** this list lost its IDs. The tool's "Couldn't parse element" pattern stopped at the first space, so each entry below is the cut-off `ResourceKey[minecraft:root`; the count is right, and the full lines are in the loot table section above. The pattern is fixed in `tools/headless-test.js` (with a test); the list needs a rerun of the tool to be correct.

- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 
- `ResourceKey[minecraft:root` 

