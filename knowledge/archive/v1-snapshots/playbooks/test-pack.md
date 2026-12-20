---
type: Playbook
title: Test packs
description: The tier rules for the lighter "test" and "light" test instances, and the generated lists of mods each one disables.
tags: [testing, mods, launch-time]
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T03:04:26Z }
files: [../../tools/testpack-list.ps1, ../../tools/test-testpack-list.js, ../../tools/headless-test.json, ../../reference/mod-meta.json]
sources:
  - id: headless
    resource: ../../reference/research/2026-11-13-headless-server.md
    title: Testing the pack on a headless server (Fable week item 12), the pre-1.21 folder counts, 2026-11-13
---

# Why

The full pack takes a long time to launch. Most tests touch only recipes, scripts or factories, so two lighter instances skip the mods a test doesn't need:

- **test**: keeps recipes, scripts, factories and every mod that adds any blocks, items, fluids or entities, worldgen included. It drops client visuals, interface, maps, menus, audio and cosmetic tweaks.
- **light**: keeps only scripts, recipes and factories (and what they need to load). For KubeJS, recipe and factory (Multiblocked2) work.

Building the two Prism instances is not done yet (backlog B-007).

# Tiers

Each enabled [Mod concept](/technical/mods/index.md) has `testpack: light | test | full`: the smallest pack it belongs in.

| Tier | In packs | Which mods |
|---|---|---|
| `light` | light, test, full | KubeJS and its addons; Multiblocked2 (the factory engine); any mod with a recipe type or a machine that processes recipes ([recipe types](/technical/scripting/recipe-types.md)); the launch-time mods modernfix and ferritecore; EMI and JEI (pinned) |
| `test` | test, full | Every other mod that adds blocks, items, fluids or entities, including worldgen-only mods |
| `full` | full | Client visuals, shaders, interface, HUDs, maps, menus, audio, cosmetic tweaks, and gameplay tweaks with no content |

The first rule that matches wins, checked light, then test, then full: any block, item, fluid or entity outranks "cosmetic". The light and override lists are closed (set 2026-10-20 after a spec check); add to them deliberately:

- **light**, recipe types (not the viewer-only or no-field ones in [recipe types](/technical/scripting/recipe-types.md)): amendments, create, create_mechanical_extruder, createdieselgenerators, createoreexcavation, farmersdelight, framedblocks, modestmagic, multibeds, reliable_recipes.
- **light**, KubeJS plugins (a `kubejs.plugins.txt` in the jar): kubejs, kubejs_create, dg_js, ponderjs, astages, mechanicals, mbd2, ldlib2. Three more jars carry one (create_mechanical_extruder, createdieselgenerators, createoreexcavation) and are light for their recipe types anyway.
- **light**, factory machines that aren't recipe-driven: createcobblestone, createliquidfuel. (Chipped and Crafting Recipes For Create were light until they were disabled on 2026-11-18.)
- **light**, launch time: modernfix, ferritecore only. Other optimization mods are `full`.
- **light**, pinned: emi and jei, so recipes (and Multiblocked2's structure previews) can be checked in the light pack (Create and several addons ship JEI plugins only). **Pending the author's confirmation.**
- **test**, overrides: faetouched_fixes (the author's call, 2026-12-12, B-164: its `citadel_tick_rate` keeps `/tick rate` holding beside Citadel on headless runs); aileron and create_trimmed (data-driven content: enchantments, trim materials); data-only add-ons for test-pack mods (fcbop, mr_farmers_cuttingohthebiomeswevegone, mr_farmers_cuttingregionsunexplored, technonw, create_jetpack_curios; gravestonecurioscompat too until it was disabled on 2026-11-27); featurerecycler (guards worldgen feature order).
- **full**, overrides: justenoughbreeding (its recipe types only feed the viewer); architectury, balm and platform (their biome modifier files are stubs, not worldgen). These are own tiers: propagation then moves all three to `test`, since test-pack mods require them.
- Otherwise: `test` if the registry dumps give it items, blocks, fluids or entity types, or its jar has `data/*/worldgen/` or `data/*/structure/`; else `full`.

Open for the author: whether numismatics (Stock Demand pays its coins from a KubeJS script), paxi and lmft (keeps tags loading when entries are missing) should be pinned to light. Paxi's condition holds now: pack datapacks load through it (the Structure Dev world type and dev functions in `minecraft/config/paxi/datapacks/faetouched_structure_dev/`, since 2026-11-23, [Structure Dev](/playbooks/structure-dev.md)), and with Paxi at `full` the test pack would drop them.

A mod must load in every pack that holds a mod requiring it. So a library, or any required mod, is moved down to the smallest tier among the enabled mods that hard-depend on it (`required_by` in [mod-meta.json](../../reference/mod-meta.json)), repeated until nothing changes. Each concept's `# Test pack` section gives the one-line reason.

# Updating the lists

After a mod change (or a changed `testpack`), refresh the reference data ([refresh reference](/playbooks/refresh-reference.md)), then:

    powershell -ExecutionPolicy Bypass -File tools\testpack-list.ps1 -Write

It fails, listing the concepts and writing nothing, when a concept has no `testpack` or a tier larger than a mod requiring it allows. `-Fix` moves those down and rewrites their `# Test pack` line; check the result before committing. Two problems are warnings instead (B-164): a concept without exactly one `# Test pack` section (none, or more than one; its tier comes from the frontmatter) and an enabled jar with no concept (left off the lists, so every tier keeps it); the lists are still written, the run exits 0, and its last line counts the warnings. `-Strict` makes them errors that write nothing; a run that stops on an error prints its warnings too. Its tests: `node tools/test-testpack-list.js`.

A mod kept on every tier whatever its `testpack` says goes in `keep` in `tools/headless-test.json`, with the reason: Unium (B-164; the author, 2026-12-12: "We can leave it in the test tiers unless it causes problems"), whose concept says `full` but which test and light runs had loaded since it was installed. An explicit `--drop-mod` still wins over `keep` (`prototypes/unium-bench/run.js`'s "Unium out" variants pass `--drop-mod unium`).

# Open questions

Tier doubts raised while the concepts were written (2026-10-20), for the author:

- **Pins:** confirm EMI and JEI in light. Also pin [Create Numismatics](/archive/mods-legacy/numismatics.md) (Stock Demand pays its coins from a KubeJS script), [Paxi](/archive/mods-legacy/paxi.md) (pack datapacks load through it since the Structure Dev world, 2026-11-23, so it belongs in `test` at least) or [Load My F***ing Tags](/archive/mods-legacy/lmft.md) (turns tag-loading failures into warnings, which smaller packs will hit)?
- **[Crafting Recipes For Create](/archive/mods-legacy/recipesforcreate.md)** is light, but its 7,237 cutting recipes sit in the pre-1.21 `data/recipesforcreate/recipes/` folder, which 1.21.1 never reads (it reads `recipe/`), so none of them load: the mod is inert. Answered by the headless server run of 2026-11-13, which counted every jar's files in the old folders;[^headless] not yet seen in EMI. Settled: the author disabled it with Chipped on 2026-11-18.
- **Maybe `test` rather than `full`:** [Structurify](/technical/mods/worldgen/structurify.md) (structure placement from `minecraft/config/structurify.json`: the pack's structure removals, B-025) and [Mending + Infinity](/archive/mods-legacy/mr_mending_infinitybyuiinpui.md) (enchantment compatibility through `minecraft` data), for the author. [Better Combat](/technical/mods/mobs-and-combat/bettercombat.md) (weapon behaviour from JSON data) and [AttributeSetter](/archive/mods-legacy/attributesetter.md) (datapack-driven) stay `full` until the pack writes their data: it writes none (checked 2026-11-25 in `minecraft/kubejs/data/` and Paxi's datapacks).
- **Light pack size:** the recipe-type rule put Chipped (about 7,000 blocks; disabled 2026-11-18), Framed Blocks, Amendments, Multi Beds and Modest Magic in light. Time the light launch (B-007) to see what they cost.
- **Untested:** whether the test pack needs Feature Recycler or Connectivity; whether the light pack launches with no missing-dependency screens.
[^headless]: Headless server report, "What was found" and the tool report's "Recipes" section.

# Drop lists

<!-- drop-lists:start -->
Generated by `tools/testpack-list.ps1` from `reference/testpack-tiers.json`; don't edit by hand. Tiers of the 280 enabled mods: light 35, test 124, full 121.

## Disable for the test pack (tier full)

121 mods:

- [Addons Lib](/archive/mods-legacy/addonslib.md) (full): `addonslib-neoforge-1.21.1-1.14.jar`
- [AI Improvements](/archive/mods-legacy/aiimprovements.md) (full): `AI-Improvements-1.21-0.5.3.jar`
- [Almanac](/archive/mods-legacy/almanac.md) (full): `almanac-neoforge-1.21.1-1.26.11.1.jar`
- [Apothic Attributes](/technical/mods/mobs-and-combat/apothic_attributes.md) (full): `ApothicAttributes-1.21.1-2.11.0.jar`
- [AppleSkin](/archive/mods-legacy/appleskin.md) (full): `appleskin-neoforge-mc1.21-3.0.9.jar`
- [AStages FTB Quests](/archive/mods-legacy/astages_ftbquests.md) (full): `astages_ftbquests-2.1.0-1.21.1.jar`
- [Athena](/archive/mods-legacy/athena.md) (full): `athena-neoforge-1.21.1-4.0.6.jar`
- [AttributeFix](/archive/mods-legacy/attributefix.md) (full): `attributefix-neoforge-1.21.1-21.1.3.jar`
- [AttributeSetter](/archive/mods-legacy/attributesetter.md) (full): `attributesetter-2.3-neoforge.jar`
- [Bad Wither No Cookie Reloaded](/archive/mods-legacy/bwncr.md) (full): `bwncr-neoforge-1.21.1-3.20.4.jar`
- [BadOptimizations](/archive/mods-legacy/badoptimizations.md) (full): `BadOptimizations-3.0.1-1.20.6-1.21.8.jar`
- [Better Biome Reblend](/archive/mods-legacy/betterbiomereblend.md) (full): `betterbiomeblend-1.5.2.jar`
- [Better Climbing](/archive/mods-legacy/better_climbing.md) (full): `better_climbing-neoforge-4.jar`
- [Better Combat](/technical/mods/mobs-and-combat/bettercombat.md) (full): `bettercombat-neoforge-2.4.0+1.21.1.jar`
- [Better Days](/archive/mods-legacy/betterdays.md) (full): `betterdays-1.21.1-3.3.6.3-NEOFORGE.jar`
- [BetterF3](/archive/mods-legacy/betterf3.md) (full): `BetterF3-11.0.3-NeoForge-1.21.1.jar`
- [Bookshelf](/archive/mods-legacy/bookshelf.md) (full): `bookshelf-neoforge-1.21.1-21.1.81.jar`
- [Chunks Fade In](/archive/mods-legacy/chunksfadein.md) (full): `chunksfadein-neoforge-3.0.30-1.21.jar`
- [Chunky](/archive/mods-legacy/chunky.md) (full): `Chunky-NeoForge-1.4.23.jar`
- [Cloth Config API](/archive/mods-legacy/cloth_config.md) (full): `cloth-config-15.0.166-neoforge.jar`
- [Clumps](/archive/mods-legacy/clumps.md) (full): `Clumps-neoforge-1.21.1-19.0.0.1.jar`
- [Cobweb](/archive/mods-legacy/cobweb.md) (full): `cobweb-neoforge-1.21-1.4.0.jar`
- [Collective](/archive/mods-legacy/collective.md) (full): `collective-1.21.1-9.2.jar`
- [Command Structures](/archive/mods-legacy/command_structures.md) (full): `command_structures-4.4.2+1.21.1.jar`
- [Concurrent Chunk Management Engine](/technical/mods/performance/c2me.md) (full): `c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124.jar`
- [Configurable](/archive/mods-legacy/configurable.md) (full): `configurable-3.5.3+1.21.1-neoforge.jar`
- [Configured](/archive/mods-legacy/configured.md) (full): `configured-neoforge-1.21.1-2.6.3.jar`
- [Connectivity Mod](/archive/mods-legacy/connectivity.md) (full): `connectivity-1.21.1-7.7.jar`
- [Controlling](/archive/mods-legacy/controlling.md) (full): `Controlling-neoforge-1.21.1-19.0.7.jar`
- [Crafting Tweaks](/archive/mods-legacy/craftingtweaks.md) (full): `craftingtweaks-neoforge-1.21.1-21.1.11.jar`
- [CreateBetterFps](/archive/mods-legacy/createbetterfps.md) (full): `createbetterfps-1.21.1-1.1.6.jar`
- [Cupboard mod](/archive/mods-legacy/cupboard.md) (full): `cupboard-1.21.1-4.2.jar`
- [Cut Through](/archive/mods-legacy/cutthrough.md) (full): `CutThrough-v21.1.0-1.21.1-NeoForge.jar`
- [Default Options](/archive/mods-legacy/defaultoptions.md) (full): `defaultoptions-neoforge-1.21.1-21.1.8.jar`
- [Ding](/archive/mods-legacy/ding.md) (full): `Ding-1.21-NeoForge-1.5.0.jar`
- [Do a Barrel Roll](/archive/mods-legacy/do_a_barrel_roll.md) (full): `do_a_barrel_roll-neoforge-3.7.3+1.21.jar`
- [Double Doors](/archive/mods-legacy/doubledoors.md) (full): `doubledoors-1.21.1-7.5.jar`
- [Drippy Loading Screen](/archive/mods-legacy/drippyloadingscreen.md) (full): `drippyloadingscreen_neoforge_3.2.1_MC_1.21.1.jar`
- [Dynamic FPS](/archive/mods-legacy/dynamic_fps.md) (full): `dynamic-fps-3.11.4+minecraft-1.21.0-neoforge.jar`
- [Dynamic Sound Culling](/archive/mods-legacy/soundculling.md) (full): `soundculling-2.1.0.jar`
- [Easy NPC](/archive/mods-legacy/easy_npc_bundle.md) (full): `easy_npc_bundle-neoforge-1.21.1-7.22.2.jar`
- [EasyNPC x FTB Quests Compat](/archive/mods-legacy/easynpc_ftbq_compat.md) (full): `easynpc-x-ftb-quests-compat-neoforge-1.21.1-1.0.2.jar`
- [EMI Addon: Extra Mod Integrations](/archive/mods-legacy/extra_mod_integrations.md) (full): `extra-mod-integrations-all-neoforge-1.0.3+1.21.1.jar`
- [EMI Enchanting](/archive/mods-legacy/emi_enchanting.md) (full): `emi_enchanting-0.1.2+1.21+neoforge.jar`
- [EMI Loot](/archive/mods-legacy/emi_loot.md) (full): `emi_loot-0.7.10+1.21+neoforge.jar`
- [EMI Ores](/archive/mods-legacy/emi_ores.md) (full): `emi_ores-1.3+1.21.1+neoforge.jar`
- [EMI++](/technical/mods/content-and-qol/emixx.md) (full): `emixx-2.1.0.jar`
- [EMIffect](/archive/mods-legacy/emiffect.md) (full): `emiffect-neoforge-2.1.6+mc1.21.1.jar`
- [EnchantmentDescriptions](/archive/mods-legacy/enchdesc.md) (full): `enchdesc-neoforge-1.21.1-21.1.11.jar`
- [EntityCulling](/archive/mods-legacy/entityculling.md) (full): `entityculling-neoforge-1.12.3-mc1.21.1.jar`
- [FancyMenu](/archive/mods-legacy/fancymenu.md) (full): `fancymenu_neoforge_3.11.2_MC_1.21.1.jar`
- [Fast IP Ping](/archive/mods-legacy/fastipping.md) (full): `fast-ip-ping-v1.0.13-mc1.21.1-neoforge.jar`
- [Fast Noise](/archive/mods-legacy/zfastnoise.md) (full): `zfastnoise-1.0.13+1.21.1+neoforge.jar`
- [Forgified Fabric API](/archive/mods-legacy/fabric_api.md) (full): `forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar`
- [Forgiving Void](/archive/mods-legacy/forgivingvoid.md) (full): `forgivingvoid-neoforge-1.21.1-21.1.7.jar`
- [FTB XMod Compat](/archive/mods-legacy/ftbxmodcompat.md) (full): `ftb-xmod-compat-neoforge-21.1.15.jar`
- [GeckoBetterFPS](/archive/mods-legacy/gbf.md) (full): `gbf-1.21.1-1.1.0.jar`
- [Harvest with ease](/archive/mods-legacy/harvest_with_ease.md) (full): `harvest-with-ease-neoforge-1.21-9.4.0.jar`
- [Highlight](/archive/mods-legacy/highlight.md) (full): `highlight-neoforge-1.21-3.0.0.jar`
- [Huge Structure Blocks](/archive/mods-legacy/hugestructureblocks.md) (full): `huge-structure-blocks-neoforge-1.1.6.jar`
- [iChunUtil](/archive/mods-legacy/ichunutil.md) (full): `iChunUtil-1.21-NeoForge-1.0.3.jar`
- [Icon Exporter](/archive/mods-legacy/iconexporter.md) (full): `iconexporter-1.21.1-neoforge-1.4.2-220.jar`
- [ImmediatelyFast](/archive/mods-legacy/immediatelyfast.md) (full): `ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar`
- [InControl](/technical/mods/core-and-tooling/incontrol.md) (full): `incontrol-1.21-10.4.0.jar`
- [Inventory Essentials](/archive/mods-legacy/inventoryessentials.md) (full): `inventoryessentials-neoforge-1.21.1-21.1.20.jar`
- [Iris](/technical/mods/performance/iris.md) (full): `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`
- [Item Obliterator](/archive/mods-legacy/item_obliterator.md) (full): `Item-Obliterator-NeoForge-MC1.21.1-2.3.0.jar`
- [Jade](/archive/mods-legacy/jade.md) (full): `Jade-1.21.1-NeoForge-15.11.0.jar`
- [Jade Addons](/archive/mods-legacy/jadeaddons.md) (full): `JadeAddons-1.21.1-NeoForge-6.1.2.jar`
- [Journeymap-NeoForge](/archive/mods-legacy/journeymap.md) (full): `journeymap-neoforge-1.21.1-6.0.11.jar`
- [Just Enough Breeding](/archive/mods-legacy/justenoughbreeding.md) (full): `justenoughbreeding-neoforge-1.21.1-3.3.1.jar`
- [Just Enough Structures](/technical/mods/content-and-qol/justenoughstructures.md) (full): `JustEnoughStructures-neoforge-1.21.1-1.3.1.jar`
- [Konkrete](/archive/mods-legacy/konkrete.md) (full): `konkrete_neoforge_1.9.9_MC_1.21.jar`
- [Ksyxis](/archive/mods-legacy/ksyxis.md) (full): `Ksyxis-1.4.6.jar`
- [LambDynamicLights](/archive/mods-legacy/lambdynlights.md) (full): `lambdynamiclights-4.8.12+1.21.1.jar`
- [Leaves Be Gone](/archive/mods-legacy/leavesbegone.md) (full): `LeavesBeGone-v21.1.1-1.21.1-NeoForge.jar`
- [Let Me Despawn](/archive/mods-legacy/letmedespawn.md) (full): `letmedespawn-neoforge-1.21.1-1.26.11.1.jar`
- [Lithium](/technical/mods/performance/lithium.md) (full): `lithium-neoforge-0.15.4+mc1.21.1.jar`
- [Load My F***ing Tags](/archive/mods-legacy/lmft.md) (full): `lmft-1.1.1+1.21.9-neoforge.jar`
- [McQoy](/archive/mods-legacy/mcqoy.md) (full): `mcqoy-0.4.1+neo-1.21.jar`
- [Melody](/archive/mods-legacy/melody.md) (full): `melody_neoforge_1.0.10_MC_1.21.jar`
- [Mending + Infinity](/archive/mods-legacy/mr_mending_infinitybyuiinpui.md) (full): `mending-+-infinity-(by-uiinpui)-1.21-26.2.jar`
- [Model Gap Fix](/archive/mods-legacy/modelfix.md) (full): `modelfix-1.21-1.10.jar`
- [More Culling](/archive/mods-legacy/moreculling.md) (full): `moreculling-neoforge-1.21.1-1.0.11.jar`
- [Mouse Tweaks](/archive/mods-legacy/mousetweaks.md) (full): `MouseTweaks-neoforge-mc1.21-2.26.1.jar`
- [Necronomicon API](/archive/mods-legacy/necronomicon.md) (full): `Necronomicon-NeoForge-1.6.0+1.21.jar`
- [Neruina](/archive/mods-legacy/neruina.md) (full): `neruina-3.3.5+1.21.1-neoforge.jar`
- [NetherPortalFix](/archive/mods-legacy/netherportalfix.md) (full): `netherportalfix-neoforge-1.21.1-21.1.1.jar`
- [No Villager Trades](/archive/mods-legacy/mr_no_villagertrades.md) (full): `no-villager-trades-4.jar`
- [Particle Rain](/archive/mods-legacy/particlerain.md) (full): `particlerain-4.0.5+1.21.1-neoforge.jar`
- [Paxi](/archive/mods-legacy/paxi.md) (full): `Paxi-1.21.1-NeoForge-5.1.3.jar`
- [Photon](/technical/mods/content-and-qol/photon.md) (full): `photon-neoforge-1.21.1-2.2.13-all.jar`
- [Placebo](/archive/mods-legacy/placebo.md) (full): `Placebo-1.21.1-9.9.4.jar`
- [playerAnimator](/archive/mods-legacy/playeranimator.md) (full): `player-animation-lib-forge-2.0.4+1.21.1.jar`
- [Polymorph](/archive/mods-legacy/polymorph.md) (full): `polymorph-neoforge-1.2.0+1.21.1.jar`
- [Prickle](/archive/mods-legacy/prickle.md) (full): `prickle-neoforge-1.21.1-21.1.11.jar`
- [Reliable Recount](/archive/mods-legacy/reliable_recount.md) (full): `reliable_recount-neoforge-1.21.1-2.0.3.jar`
- [Reliable Remover](/archive/mods-legacy/reliable_remover.md) (full): `reliable_remover-3.10.1+1.21.1-neoforge.jar`
- [Rolling Down in the Deep](/archive/mods-legacy/rolling_down_in_the_deep.md) (full): `rolling-down-in-the-deep-0.2.1+1.21.1-neoforge.jar`
- [ScalableLux](/archive/mods-legacy/scalablelux.md) (full): `ScalableLux-neoforge-0.3.0-alpha.0.8-all.jar`
- [Searchables](/archive/mods-legacy/searchables.md) (full): `Searchables-neoforge-1.21.1-1.0.2.jar`
- [Sinytra Connector](/archive/mods-legacy/connector.md) (full): `connector-2.0.0-beta.17+1.21.1-full.jar`
- [Smooth Loading Screen](/archive/mods-legacy/smoothloadingscreen.md) (full): `smoothloadingscreen-1.1.3+1.21.1-neoforge.jar`
- [Smooth Swapping](/archive/mods-legacy/smoothswapping.md) (full): `smoothswapping-0.9.3.2-1.21.1-neoforge.jar`
- [Sodium](/technical/mods/performance/sodium.md) (full): `sodium-neoforge-0.8.15+mc1.21.1.jar`
- [Sound Physics Remastered](/archive/mods-legacy/sound_physics_remastered.md) (full): `sound-physics-remastered-neoforge-1.21.1-1.5.5.jar`
- [spark](/archive/mods-legacy/spark.md) (full): `spark-1.10.124-neoforge.jar`
- [Steppy](/archive/mods-legacy/steppy.md) (full): `steppy-neoforge-1.21.1-1.3.1.jar`
- [Structure Layout Optimizer](/technical/mods/performance/structure_layout_optimizer.md) (full): `structure_layout_optimizer-neoforge-1.0.13.jar`
- [Structurify](/technical/mods/worldgen/structurify.md) (full): `structurify-neoforge-2.0.43+mc1.21.1.jar`
- [Surveyor Map Framework](/archive/mods-legacy/surveyor.md) (full): `surveyor-1.2.4+1.21.jar`
- [Tendon](../../suite/tendon/docs/index.md) (full): `tendon-0.3.1.jar`
- [Terrastorage](/archive/mods-legacy/terrastorage.md) (full): `Terrastorage-1.3.2+1.21-1.21.1.jar`
- [Tooltip Overhaul](/archive/mods-legacy/tooltipoverhaul.md) (full): `tooltipoverhaul-neoforge-1.21.1-2.2.0.jar`
- [TrashSlot](/archive/mods-legacy/trashslot.md) (full): `trashslot-neoforge-1.21.1-21.1.11.jar`
- [Unium](/technical/mods/performance/unium.md) (full): `unium-neoforge-1.21.1-2.1.jar`
- [Wall-Jump TXF](/archive/mods-legacy/walljump.md) (full): `walljump-1.21.1-1.3.8-neoforge.jar`
- [What Are They Up To (Watut)](/archive/mods-legacy/watut.md) (full): `watut-neoforge-1.21.0-1.2.7.jar`
- [WITS](/archive/mods-legacy/wits.md) (full): `wits-neoforge-1.3.1.jar`
- [World Preview NeoForged](/archive/mods-legacy/world_preview.md) (full): `world_preview-1.3.1.jar`
- [Yeetus Experimentus](/archive/mods-legacy/yeetusexperimentus.md) (full): `yeetusexperimentus-neoforge-87.0.0.jar`

## Disable for the light pack (tiers test and full)

245 mods:

- [Addons Lib](/archive/mods-legacy/addonslib.md) (full): `addonslib-neoforge-1.21.1-1.14.jar`
- [AgriCraft Create Compat](/archive/mods-legacy/agcraftcompat.md) (test): `agcraftcompat-1.0.0.jar`
- [AgriCraft ReReloaded](/technical/mods/content-and-qol/agricraft.md) (test): `AgriCraft-neoforge-1.21.1-4.0.31.jar`
- [AI Improvements](/archive/mods-legacy/aiimprovements.md) (full): `AI-Improvements-1.21-0.5.3.jar`
- [Aileron](/archive/mods-legacy/aileron.md) (test): `aileron-1.21.1-neoforge-1.1.4.jar`
- [Alex's Caves Neo](/technical/mods/mobs-and-combat/alexscaves.md) (test): `alexscaves-2.0.4.jar`
- [Almanac](/archive/mods-legacy/almanac.md) (full): `almanac-neoforge-1.21.1-1.26.11.1.jar`
- [Amplified Nether](/archive/mods-legacy/amplified_nether.md) (test): `Amplified_Nether_26.2_v1.2.16.jar`
- [Apothic Attributes](/technical/mods/mobs-and-combat/apothic_attributes.md) (full): `ApothicAttributes-1.21.1-2.11.0.jar`
- [AppleSkin](/archive/mods-legacy/appleskin.md) (full): `appleskin-neoforge-mc1.21-3.0.9.jar`
- [Architectury](/archive/mods-legacy/architectury.md) (test): `architectury-13.0.12-neoforge.jar`
- [AStages FTB Quests](/archive/mods-legacy/astages_ftbquests.md) (full): `astages_ftbquests-2.1.0-1.21.1.jar`
- [Athena](/archive/mods-legacy/athena.md) (full): `athena-neoforge-1.21.1-4.0.6.jar`
- [AttributeFix](/archive/mods-legacy/attributefix.md) (full): `attributefix-neoforge-1.21.1-21.1.3.jar`
- [AttributeSetter](/archive/mods-legacy/attributesetter.md) (full): `attributesetter-2.3-neoforge.jar`
- [Azimuth API](/technical/mods/performance/azimuth.md) (test): `azimuth-1.4.10.jar`
- [Bad Wither No Cookie Reloaded](/archive/mods-legacy/bwncr.md) (full): `bwncr-neoforge-1.21.1-3.20.4.jar`
- [BadOptimizations](/archive/mods-legacy/badoptimizations.md) (full): `BadOptimizations-3.0.1-1.20.6-1.21.8.jar`
- [BaguetteLib](/archive/mods-legacy/baguettelib.md) (test): `baguettelib-1.21.1-NeoForge-2.0.7.jar`
- [Balm](/archive/mods-legacy/balm.md) (test): `balm-neoforge-1.21.1-21.0.68.jar`
- [BCLib: New Dawn](/technical/mods/worldgen/bclib.md) (test): `bclib-21.0.35.jar`
- [Beautify!](/archive/mods-legacy/beautify.md) (test): `beautify-neoforge-1.21.1-2.0.2.jar`
- [Better Biome Reblend](/archive/mods-legacy/betterbiomereblend.md) (full): `betterbiomeblend-1.5.2.jar`
- [Better Climbing](/archive/mods-legacy/better_climbing.md) (full): `better_climbing-neoforge-4.jar`
- [Better Combat](/technical/mods/mobs-and-combat/bettercombat.md) (full): `bettercombat-neoforge-2.4.0+1.21.1.jar`
- [Better Days](/archive/mods-legacy/betterdays.md) (full): `betterdays-1.21.1-3.3.6.3-NEOFORGE.jar`
- [BetterEnd: New Dawn](/technical/mods/worldgen/betterend.md) (test): `BetterEnd-21.0.44.jar`
- [BetterF3](/archive/mods-legacy/betterf3.md) (full): `BetterF3-11.0.3-NeoForge-1.21.1.jar`
- [BetterNether: New Dawn](/technical/mods/worldgen/betternether.md) (test): `BetterNether-21.0.35.jar`
- [Biomes O' Plenty](/technical/mods/worldgen/biomesoplenty.md) (test): `BiomesOPlenty-neoforge-1.21.1-21.1.0.14.jar`
- [Bookshelf](/archive/mods-legacy/bookshelf.md) (full): `bookshelf-neoforge-1.21.1-21.1.81.jar`
- [Caelus API](/archive/mods-legacy/caelus.md) (test): `caelus-neoforge-7.0.1+1.21.1.jar`
- [Cantrip](../../suite/cantrip/docs/index.md) (test): `cantrip-0.5.0.jar`
- [Chimes](/archive/mods-legacy/chimes.md) (test): `Chimes-v2.1.1-1.21.1-NeoForge.jar`
- [Chunks Fade In](/archive/mods-legacy/chunksfadein.md) (full): `chunksfadein-neoforge-3.0.30-1.21.jar`
- [Chunky](/archive/mods-legacy/chunky.md) (full): `Chunky-NeoForge-1.4.23.jar`
- [Citadel](/archive/mods-legacy/citadel.md) (test): `citadel-2.7.1-1.21.1.jar`
- [Climate Rivers](/archive/mods-legacy/climaterivers.md) (test): `ClimateRivers-v21.1.3-1.21.1-NeoForge.jar`
- [Cloth Config API](/archive/mods-legacy/cloth_config.md) (full): `cloth-config-15.0.166-neoforge.jar`
- [Clumps](/archive/mods-legacy/clumps.md) (full): `Clumps-neoforge-1.21.1-19.0.0.1.jar`
- [Cobweb](/archive/mods-legacy/cobweb.md) (full): `cobweb-neoforge-1.21-1.4.0.jar`
- [Collective](/archive/mods-legacy/collective.md) (full): `collective-1.21.1-9.2.jar`
- [Comforts](/archive/mods-legacy/comforts.md) (test): `comforts-neoforge-9.0.5+1.21.1.jar`
- [Command Structures](/archive/mods-legacy/command_structures.md) (full): `command_structures-4.4.2+1.21.1.jar`
- [Common Network](/technical/mods/performance/commonnetworking.md) (test): `common-networking-neoforge-1.0.21-1.21.1.jar`
- [Concurrent Chunk Management Engine](/technical/mods/performance/c2me.md) (full): `c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124.jar`
- [Configurable](/archive/mods-legacy/configurable.md) (full): `configurable-3.5.3+1.21.1-neoforge.jar`
- [Configured](/archive/mods-legacy/configured.md) (full): `configured-neoforge-1.21.1-2.6.3.jar`
- [Connectivity Mod](/archive/mods-legacy/connectivity.md) (full): `connectivity-1.21.1-7.7.jar`
- [Controlling](/archive/mods-legacy/controlling.md) (full): `Controlling-neoforge-1.21.1-19.0.7.jar`
- [CorgiLib](/archive/mods-legacy/corgilib.md) (test): `Corgilib-NeoForge-1.21.1-5.0.0.10.jar`
- [CoroUtil](/archive/mods-legacy/coroutil.md) (test): `coroutil-neoforge-1.21.0-1.3.8.jar`
- [CosmeticArmours](/archive/mods-legacy/cosmeticarmoursmod.md) (test): `CosmeticArmours - 1.6.0.3 - 1.21.1 - NeoForge.jar`
- [Crafting Tweaks](/archive/mods-legacy/craftingtweaks.md) (full): `craftingtweaks-neoforge-1.21.1-21.1.11.jar`
- [Create Bits 'n' Bobs](/archive/mods-legacy/bits_n_bobs.md) (test): `bits_n_bobs-2.3.5.jar`
- [Create Deco](/archive/mods-legacy/createdeco.md) (test): `createdeco-2.1.3.jar`
- [Create: Bells & Whistles](/archive/mods-legacy/bellsandwhistles.md) (test): `bellsandwhistles-0.4.7-1.21.1.jar`
- [Create: Better Belt](/archive/mods-legacy/create_better_belt.md) (test): `create_better_belt-neoforge-1.21.1-0.1.4.jar`
- [Create: Copycats+](/archive/mods-legacy/copycats.md) (test): `copycats-3.0.11+mc.1.21.1-neoforge.jar`
- [Create: Gas canisters](/archive/mods-legacy/oilcanister.md) (test): `oilcanister-2.0.0.jar`
- [Create: Mobile Packages](/archive/mods-legacy/create_mobile_packages.md) (test): `create_mobile_packages-1.21.1-0.7.8.jar`
- [Create: Power Loader](/archive/mods-legacy/create_power_loader.md) (test): `create_power_loader-2.0.5-mc1.21.1.jar`
- [Create: Trimmed](/archive/mods-legacy/create_trimmed.md) (test): `create_trimmed.jar`
- [CreateBetterFps](/archive/mods-legacy/createbetterfps.md) (full): `createbetterfps-1.21.1-1.1.6.jar`
- [CreativeCore](/archive/mods-legacy/creativecore.md) (test): `CreativeCore_NEOFORGE_v2.13.59_mc1.21.1.jar`
- [Creeper Overhaul](/archive/mods-legacy/creeperoverhaul.md) (test): `CreeperOverhaul-neoforge-1.21.1-4.0.6.jar`
- [Cupboard mod](/archive/mods-legacy/cupboard.md) (full): `cupboard-1.21.1-4.2.jar`
- [Curios API](/archive/mods-legacy/curios.md) (test): `curios-neoforge-9.6.1+1.21.1.jar`
- [Cut Through](/archive/mods-legacy/cutthrough.md) (full): `CutThrough-v21.1.0-1.21.1-NeoForge.jar`
- [Cyclops Core](/archive/mods-legacy/cyclopscore.md) (test): `cyclopscore-1.21.1-neoforge-1.30.4-1307.jar`
- [Default Options](/archive/mods-legacy/defaultoptions.md) (full): `defaultoptions-neoforge-1.21.1-21.1.8.jar`
- [Ding](/archive/mods-legacy/ding.md) (full): `Ding-1.21-NeoForge-1.5.0.jar`
- [Do a Barrel Roll](/archive/mods-legacy/do_a_barrel_roll.md) (full): `do_a_barrel_roll-neoforge-3.7.3+1.21.jar`
- [Double Doors](/archive/mods-legacy/doubledoors.md) (full): `doubledoors-1.21.1-7.5.jar`
- [Dramatic Doors](/archive/mods-legacy/dramaticdoors.md) (test): `DramaticDoors-NeoQuiFab-1.21.1-3.3.2.jar`
- [Drippy Loading Screen](/archive/mods-legacy/drippyloadingscreen.md) (full): `drippyloadingscreen_neoforge_3.2.1_MC_1.21.1.jar`
- [Dynamic FPS](/archive/mods-legacy/dynamic_fps.md) (full): `dynamic-fps-3.11.4+minecraft-1.21.0-neoforge.jar`
- [Dynamic Sound Culling](/archive/mods-legacy/soundculling.md) (full): `soundculling-2.1.0.jar`
- [Dynamic Trees](/technical/mods/worldgen/dynamictrees.md) (test): `dynamictrees-neoforge-1.21.1-1.7.2.jar`
- [Dynamic Trees - BetterEnd](/archive/mods-legacy/dtbetterend.md) (test): `dtbetterend-1.21.1-2.4.0h2.jar`
- [Dynamic Trees - BetterNether](/archive/mods-legacy/dtbetternether.md) (test): `dtbetternether-1.21.1-2.4.0h2.jar`
- [Dynamic Trees - Biomes O' Plenty](/archive/mods-legacy/dtbop.md) (test): `dtbop-3.4.0.jar`
- [Dynamic Trees - Oh The Biomes We've Gone](/archive/mods-legacy/dtbwg.md) (test): `dtbwg-1.1.0-BETA02.jar`
- [Dynamic Trees - Terralith](/technical/mods/worldgen/dtterralith.md) (test): `dtterralith-1.3.0.jar`
- [Dynamic Trees for Regions Unexplored](/technical/mods/worldgen/dtru.md) (test): `dtru-1.1.2.jar`
- [Dynamic Trees for The Twilight Forest](/archive/mods-legacy/dttwilightforest.md) (test): `dttwilightforest-1.21.1-1.0.0.jar`
- [Dynamic Trees Plus](/archive/mods-legacy/dynamictreesplus.md) (test): `DynamicTreesPlus-neoforge-1.21.1-1.3.2.jar`
- [Easy Anvils](/archive/mods-legacy/easyanvils.md) (test): `EasyAnvils-v21.1.0-1.21.1-NeoForge.jar`
- [Easy Model Entities](/archive/mods-legacy/easy_model_entities.md) (test): `easy_model_entities-neoforge-1.21.1-2.7.0.jar`
- [Easy NPC](/archive/mods-legacy/easy_npc_bundle.md) (full): `easy_npc_bundle-neoforge-1.21.1-7.22.2.jar`
- [Easy NPC: Config UI](/archive/mods-legacy/easy_npc_config_ui.md) (test): `easy_npc_config_ui-neoforge-1.21.1-7.22.2.jar`
- [Easy NPC: Core](/technical/mods/core-and-tooling/easy_npc.md) (test): `easy_npc-neoforge-1.21.1-7.22.2.jar`
- [EasyNPC x FTB Quests Compat](/archive/mods-legacy/easynpc_ftbq_compat.md) (full): `easynpc-x-ftb-quests-compat-neoforge-1.21.1-1.0.2.jar`
- [Effortless Building](/archive/mods-legacy/effortlessbuilding.md) (test): `effortlessbuilding-4.2+1.21.1.jar`
- [Effortless Building Expanded](/archive/mods-legacy/effortlessbuildingexpanded.md) (test): `effortlessbuildingexpanded-neoforge-1.21.1-7.1.0.jar`
- [EMI Addon: Extra Mod Integrations](/archive/mods-legacy/extra_mod_integrations.md) (full): `extra-mod-integrations-all-neoforge-1.0.3+1.21.1.jar`
- [EMI Enchanting](/archive/mods-legacy/emi_enchanting.md) (full): `emi_enchanting-0.1.2+1.21+neoforge.jar`
- [EMI Loot](/archive/mods-legacy/emi_loot.md) (full): `emi_loot-0.7.10+1.21+neoforge.jar`
- [EMI Ores](/archive/mods-legacy/emi_ores.md) (full): `emi_ores-1.3+1.21.1+neoforge.jar`
- [EMI++](/technical/mods/content-and-qol/emixx.md) (full): `emixx-2.1.0.jar`
- [EMIffect](/archive/mods-legacy/emiffect.md) (full): `emiffect-neoforge-2.1.6+mc1.21.1.jar`
- [EnchantmentDescriptions](/archive/mods-legacy/enchdesc.md) (full): `enchdesc-neoforge-1.21.1-21.1.11.jar`
- [EntityCulling](/archive/mods-legacy/entityculling.md) (full): `entityculling-neoforge-1.12.3-mc1.21.1.jar`
- [Explorer's Compass Enhance](/archive/mods-legacy/explorerscompass.md) (test): `Explorer's Compass Enhance-1.21.1-neoforge-2.0.1.jar`
- [Extended Wrenches](/archive/mods-legacy/extendedwrenches.md) (test): `create-extended-wrenches-1.21.1-2.0.2.jar`
- [Faetouched Fixes](../../fixes/docs/index.md) (test): `faetouched_fixes-1.16.0.jar`
- [Fairy Lights](/archive/mods-legacy/fairylights.md) (test): `fairylights-neoforge-1.21.1-1.2.4.jar`
- [FancyMenu](/archive/mods-legacy/fancymenu.md) (full): `fancymenu_neoforge_3.11.2_MC_1.21.1.jar`
- [Farmer's Cutting: Biomes O' Plenty](/archive/mods-legacy/fcbop.md) (test): `farmers-cutting-biomes-o-plenty-2.0.0.jar`
- [Farmer's Cutting: Oh The Biomes We've Gone](/archive/mods-legacy/mr_farmers_cuttingohthebiomeswevegone.md) (test): `farmers-cutting-oh-the-biomes-weve-gone-1.21.1-2.1-neoforge.jar`
- [Farmer's Cutting: Regions Unexplored](/archive/mods-legacy/mr_farmers_cuttingregionsunexplored.md) (test): `farmers-cutting-regions-unexplored-1.21.1-1.1b-neoforge.jar`
- [Fast IP Ping](/archive/mods-legacy/fastipping.md) (full): `fast-ip-ping-v1.0.13-mc1.21.1-neoforge.jar`
- [Fast Noise](/archive/mods-legacy/zfastnoise.md) (full): `zfastnoise-1.0.13+1.21.1+neoforge.jar`
- [Feature Recycler](/archive/mods-legacy/featurerecycler.md) (test): `Feature-Recycler-neoforge-2.0.0.jar`
- [Forgified Fabric API](/archive/mods-legacy/fabric_api.md) (full): `forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar`
- [Forgiving Void](/archive/mods-legacy/forgivingvoid.md) (full): `forgivingvoid-neoforge-1.21.1-21.1.7.jar`
- [FTB Library](/archive/mods-legacy/ftblibrary.md) (test): `ftb-library-neoforge-2101.1.41.jar`
- [FTB Quests](/technical/mods/core-and-tooling/ftbquests.md) (test): `ftb-quests-neoforge-2101.1.41.jar`
- [FTB Teams](/archive/mods-legacy/ftbteams.md) (test): `ftb-teams-neoforge-2101.1.12.jar`
- [FTB XMod Compat](/archive/mods-legacy/ftbxmodcompat.md) (full): `ftb-xmod-compat-neoforge-21.1.15.jar`
- [Fzzy Config](/archive/mods-legacy/fzzy_config.md) (test): `fzzy_config-0.7.7+fix1+1.21+neoforge.jar`
- [GeckoBetterFPS](/archive/mods-legacy/gbf.md) (full): `gbf-1.21.1-1.1.0.jar`
- [GlitchCore](/archive/mods-legacy/glitchcore.md) (test): `GlitchCore-neoforge-1.21.1-2.1.0.2.jar`
- [Gravestone Curios Compatibility](/archive/mods-legacy/gravestonecurioscompat.md) (test): `gravestonecurioscompat-1.21.1-NeoForge-4.2.1.jar`
- [Gravestone Mod](/archive/mods-legacy/gravestone.md) (test): `gravestone-neoforge-1.21.1-1.0.40.jar`
- [Hang Glider](/archive/mods-legacy/hangglider.md) (test): `HangGlider-v21.1.0-1.21.1-NeoForge.jar`
- [Harvest with ease](/archive/mods-legacy/harvest_with_ease.md) (full): `harvest-with-ease-neoforge-1.21-9.4.0.jar`
- [Highlight](/archive/mods-legacy/highlight.md) (full): `highlight-neoforge-1.21-3.0.0.jar`
- [Huge Structure Blocks](/archive/mods-legacy/hugestructureblocks.md) (full): `huge-structure-blocks-neoforge-1.1.6.jar`
- [Icarus](/archive/mods-legacy/icarus.md) (test): `Icarus-NeoForge-4.8.1.jar`
- [Icarus: Re-Winged](/archive/mods-legacy/icarusrewinged.md) (test): `icarusrewinged-1.1.3-1.21.1-neoforge.jar`
- [iChunUtil](/archive/mods-legacy/ichunutil.md) (full): `iChunUtil-1.21-NeoForge-1.0.3.jar`
- [Icon Exporter](/archive/mods-legacy/iconexporter.md) (full): `iconexporter-1.21.1-neoforge-1.4.2-220.jar`
- [ImmediatelyFast](/archive/mods-legacy/immediatelyfast.md) (full): `ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar`
- [Immersive Melodies](/archive/mods-legacy/immersive_melodies.md) (test): `immersive_melodies-neoforge-0.8.6+1.21.1.jar`
- [Immersive Paintings](/archive/mods-legacy/immersive_paintings.md) (test): `immersive_paintings-neoforge-1.21.1-0.8.2.jar`
- [InControl](/technical/mods/core-and-tooling/incontrol.md) (full): `incontrol-1.21-10.4.0.jar`
- [Inventory Essentials](/archive/mods-legacy/inventoryessentials.md) (full): `inventoryessentials-neoforge-1.21.1-21.1.20.jar`
- [Iris](/technical/mods/performance/iris.md) (full): `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`
- [Item Obliterator](/archive/mods-legacy/item_obliterator.md) (full): `Item-Obliterator-NeoForge-MC1.21.1-2.3.0.jar`
- [Jade](/archive/mods-legacy/jade.md) (full): `Jade-1.21.1-NeoForge-15.11.0.jar`
- [Jade Addons](/archive/mods-legacy/jadeaddons.md) (full): `JadeAddons-1.21.1-NeoForge-6.1.2.jar`
- [Journeymap-NeoForge](/archive/mods-legacy/journeymap.md) (full): `journeymap-neoforge-1.21.1-6.0.11.jar`
- [Joy of Painting](/archive/mods-legacy/xercapaint.md) (test): `xercapaint-neoforge-1.21.1-2.0.1.jar`
- [Just Enough Breeding](/archive/mods-legacy/justenoughbreeding.md) (full): `justenoughbreeding-neoforge-1.21.1-3.3.1.jar`
- [Just Enough Structures](/technical/mods/content-and-qol/justenoughstructures.md) (full): `JustEnoughStructures-neoforge-1.21.1-1.3.1.jar`
- [Keeper Wisps](/technical/mods/mobs-and-combat/keeper_wisps.md) (test): `keeper-wisps-1.0.4+1.21.1+neoforge.jar`
- [Kiwi Library](/archive/mods-legacy/kiwi.md) (test): `Kiwi-1.21.1-NeoForge-15.8.9.jar`
- [Konkrete](/archive/mods-legacy/konkrete.md) (full): `konkrete_neoforge_1.9.9_MC_1.21.jar`
- [Kotlin for Forge](/archive/mods-legacy/kotlin-for-forge.md) (test): `kotlinforforge-5.13.0-all.jar`
- [Ksyxis](/archive/mods-legacy/ksyxis.md) (full): `Ksyxis-1.4.6.jar`
- [LambDynamicLights](/archive/mods-legacy/lambdynlights.md) (full): `lambdynamiclights-4.8.12+1.21.1.jar`
- [Leaves Be Gone](/archive/mods-legacy/leavesbegone.md) (full): `LeavesBeGone-v21.1.1-1.21.1-NeoForge.jar`
- [Let Me Despawn](/archive/mods-legacy/letmedespawn.md) (full): `letmedespawn-neoforge-1.21.1-1.26.11.1.jar`
- [Lighting Wand](/archive/mods-legacy/lightingwand.md) (test): `LightingWand-1.21.1-NeoForge-9.0.3.jar`
- [Lithium](/technical/mods/performance/lithium.md) (full): `lithium-neoforge-0.15.4+mc1.21.1.jar`
- [Lithostitched](/technical/mods/worldgen/lithostitched.md) (test): `lithostitched-1.8.1-neoforge-21.1.jar`
- [Load My F***ing Tags](/archive/mods-legacy/lmft.md) (full): `lmft-1.1.1+1.21.9-neoforge.jar`
- [Lode](../../suite/lode/docs/index.md) (test): `lode-0.2.3.jar`
- [Longwings](/technical/mods/mobs-and-combat/longwings.md) (test): `Longwings-v0.9.5-1.21.1-NeoForge.jar`
- [Macaw's Bridges](/archive/mods-legacy/mcwbridges.md) (test): `mcw-bridges-3.1.2-mc1.21.1neoforge.jar`
- [Macaw's Doors](/archive/mods-legacy/mcwdoors.md) (test): `mcw-doors-1.1.5-mc1.21.1neoforge.jar`
- [Macaw's Fences and Walls](/archive/mods-legacy/mcwfences.md) (test): `mcw-mcwfences-1.2.1-mc1.21.1neoforge.jar`
- [Macaw's Lights and Lamps](/archive/mods-legacy/mcwlights.md) (test): `mcw-lights-1.1.5-mc1.21.1neoforge.jar`
- [Macaw's Roofs](/archive/mods-legacy/mcwroofs.md) (test): `mcw-roofs-2.3.2-mc1.21.1neoforge.jar`
- [Macaw's Stairs](/archive/mods-legacy/mcwstairs.md) (test): `mcw-mcwstairs-1.0.2-mc1.21.1neoforge.jar`
- [Macaw's Windows](/archive/mods-legacy/mcwwindows.md) (test): `mcw-mcwwindows-2.4.2-mc1.21.1neoforge.jar`
- [McQoy](/archive/mods-legacy/mcqoy.md) (full): `mcqoy-0.4.1+neo-1.21.jar`
- [Melody](/archive/mods-legacy/melody.md) (full): `melody_neoforge_1.0.10_MC_1.21.jar`
- [Mending + Infinity](/archive/mods-legacy/mr_mending_infinitybyuiinpui.md) (full): `mending-+-infinity-(by-uiinpui)-1.21-26.2.jar`
- [Model Gap Fix](/archive/mods-legacy/modelfix.md) (full): `modelfix-1.21-1.10.jar`
- [More Chests Variants (MCV)](/archive/mods-legacy/lolmcv.md) (test): `MoreChestVariants-1.5.15+1.21.1-Neo.jar`
- [More Culling](/archive/mods-legacy/moreculling.md) (full): `moreculling-neoforge-1.21.1-1.0.11.jar`
- [Mouse Tweaks](/archive/mods-legacy/mousetweaks.md) (full): `MouseTweaks-neoforge-mc1.21-2.26.1.jar`
- [Necronomicon API](/archive/mods-legacy/necronomicon.md) (full): `Necronomicon-NeoForge-1.6.0+1.21.jar`
- [Neruina](/archive/mods-legacy/neruina.md) (full): `neruina-3.3.5+1.21.1-neoforge.jar`
- [NetherPortalFix](/archive/mods-legacy/netherportalfix.md) (full): `netherportalfix-neoforge-1.21.1-21.1.1.jar`
- [No Villager Trades](/archive/mods-legacy/mr_no_villagertrades.md) (full): `no-villager-trades-4.jar`
- [Oh The Biomes We've Gone](/technical/mods/worldgen/biomeswevegone.md) (test): `Oh-The-Biomes-Weve-Gone-NeoForge-2.6.4.jar`
- [Oh The Trees You'll Grow](/archive/mods-legacy/ohthetreesyoullgrow.md) (test): `Oh-The-Trees-Youll-Grow-neoforge-1.21.1-5.3.6.jar`
- [Particle Rain](/archive/mods-legacy/particlerain.md) (full): `particlerain-4.0.5+1.21.1-neoforge.jar`
- [Patchouli](/archive/mods-legacy/patchouli.md) (test): `Patchouli-1.21.1-93-NEOFORGE.jar`
- [Paxi](/archive/mods-legacy/paxi.md) (full): `Paxi-1.21.1-NeoForge-5.1.3.jar`
- [Photon](/technical/mods/content-and-qol/photon.md) (full): `photon-neoforge-1.21.1-2.2.13-all.jar`
- [Placebo](/archive/mods-legacy/placebo.md) (full): `Placebo-1.21.1-9.9.4.jar`
- [Platform](/archive/mods-legacy/platform.md) (test): `Platform-neoforge-1.21.1-1.4.2.jar`
- [playerAnimator](/archive/mods-legacy/playeranimator.md) (full): `player-animation-lib-forge-2.0.4+1.21.1.jar`
- [Polymorph](/archive/mods-legacy/polymorph.md) (full): `polymorph-neoforge-1.2.0+1.21.1.jar`
- [Prickle](/archive/mods-legacy/prickle.md) (full): `prickle-neoforge-1.21.1-21.1.11.jar`
- [Puzzles Lib](/archive/mods-legacy/puzzleslib.md) (test): `puzzleslib-v21.1.66-mc1.21.1+neoforge.jar`
- [Quad](/archive/mods-legacy/quad.md) (test): `Quad-1.2.9+1.21.1-Neo.jar`
- [Regions Unexplored](/technical/mods/worldgen/regions_unexplored.md) (test): `regions-unexplored-0.6.3-neoforge-21.1.jar`
- [Reliable Recount](/archive/mods-legacy/reliable_recount.md) (full): `reliable_recount-neoforge-1.21.1-2.0.3.jar`
- [Reliable Remover](/archive/mods-legacy/reliable_remover.md) (full): `reliable_remover-3.10.1+1.21.1-neoforge.jar`
- [Resourceful Config](/archive/mods-legacy/resourcefulconfig.md) (test): `resourcefulconfig-neoforge-1.21-3.0.11.jar`
- [Rolling Down in the Deep](/archive/mods-legacy/rolling_down_in_the_deep.md) (full): `rolling-down-in-the-deep-0.2.1+1.21.1-neoforge.jar`
- [ScalableLux](/archive/mods-legacy/scalablelux.md) (full): `ScalableLux-neoforge-0.3.0-alpha.0.8-all.jar`
- [Searchables](/archive/mods-legacy/searchables.md) (full): `Searchables-neoforge-1.21.1-1.0.2.jar`
- [Sinytra Connector](/archive/mods-legacy/connector.md) (full): `connector-2.0.0-beta.17+1.21.1-full.jar`
- [Smooth Loading Screen](/archive/mods-legacy/smoothloadingscreen.md) (full): `smoothloadingscreen-1.1.3+1.21.1-neoforge.jar`
- [Smooth Swapping](/archive/mods-legacy/smoothswapping.md) (full): `smoothswapping-0.9.3.2-1.21.1-neoforge.jar`
- [Sodium](/technical/mods/performance/sodium.md) (full): `sodium-neoforge-0.8.15+mc1.21.1.jar`
- [Sophisticated Backpacks](/archive/mods-legacy/sophisticatedbackpacks.md) (test): `sophisticatedbackpacks-1.21.1-3.26.27.2292.jar`
- [Sophisticated Core](/archive/mods-legacy/sophisticatedcore.md) (test): `sophisticatedcore-1.21.1-1.5.49.2524.jar`
- [Sound Physics Remastered](/archive/mods-legacy/sound_physics_remastered.md) (full): `sound-physics-remastered-neoforge-1.21.1-1.5.5.jar`
- [spark](/archive/mods-legacy/spark.md) (full): `spark-1.10.124-neoforge.jar`
- [Sparkweave Engine](/archive/mods-legacy/sparkweave.md) (test): `Sparkweave-NeoForge-0.510.0.jar`
- [Spice of Life Onion](/archive/mods-legacy/solonion.md) (test): `Spice of Life Onion_NEOFORGE_v1.5.7_mc1.21.1.jar`
- [Steppy](/archive/mods-legacy/steppy.md) (full): `steppy-neoforge-1.21.1-1.3.1.jar`
- [Stony Cliffs Are Cool](/archive/mods-legacy/stonycliffs.md) (test): `Stony Cliffs FML v1.1.2.jar`
- [Streams Reflowing](/technical/mods/worldgen/streamsreflowing.md) (test): `StreamsReflowing-1.21.1-neoforge-2.17.5.jar`
- [Structure Generation Improver (SGI: Foundations!)](/technical/mods/worldgen/structure_generation_improver.md) (test): `structure_generation_improver-2.1.3-neoforge-1.21.1.jar`
- [Structure Layout Optimizer](/technical/mods/performance/structure_layout_optimizer.md) (full): `structure_layout_optimizer-neoforge-1.0.13.jar`
- [Structurify](/technical/mods/worldgen/structurify.md) (full): `structurify-neoforge-2.0.43+mc1.21.1.jar`
- [Strut Your Stuff (Struts)](/archive/mods-legacy/struts.md) (test): `struts-1.3.1.jar`
- [Supplementaries](/technical/mods/content-and-qol/supplementaries.md) (test): `supplementaries-1.21.1-4.1.7-neoforge.jar`
- [Supplementaries Squared](/archive/mods-legacy/suppsquared.md) (test): `suppsquared-neoforge-1.21-1.2.18.jar`
- [Surveyor Map Framework](/archive/mods-legacy/surveyor.md) (full): `surveyor-1.2.4+1.21.jar`
- [Tendon](../../suite/tendon/docs/index.md) (full): `tendon-0.3.1.jar`
- [TerraBlender](/technical/mods/worldgen/terrablender.md) (test): `TerraBlender-neoforge-1.21.1-4.1.0.8.jar`
- [Terralith](/technical/mods/worldgen/terralith.md) (test): `Terralith_1.21.1_v2.6.2_Neoforge.jar`
- [Terralith: No Structures](/archive/mods-legacy/terralith_no_structures.md) (test): `Terralith_No_Structures_v1.1.jar`
- [Terrastorage](/archive/mods-legacy/terrastorage.md) (full): `Terrastorage-1.3.2+1.21-1.21.1.jar`
- [The Twilight Forest](/technical/mods/mobs-and-combat/twilightforest.md) (test): `twilightforest-1.21.1-4.8.3345-universal.jar`
- [Tooltip Overhaul](/archive/mods-legacy/tooltipoverhaul.md) (full): `tooltipoverhaul-neoforge-1.21.1-2.2.0.jar`
- [TrashSlot](/archive/mods-legacy/trashslot.md) (full): `trashslot-neoforge-1.21.1-21.1.11.jar`
- [Trellis](../../suite/trellis/docs/index.md) (test): `trellis-0.2.0.jar`
- [Underground Rivers](/archive/mods-legacy/underground_rivers.md) (test): `underground-rivers-1.0.3-neoforge-21.1.jar`
- [Unium](/technical/mods/performance/unium.md) (full): `unium-neoforge-1.21.1-2.1.jar`
- [Wall-Jump TXF](/archive/mods-legacy/walljump.md) (full): `walljump-1.21.1-1.3.8-neoforge.jar`
- [Waystones](/archive/mods-legacy/waystones.md) (test): `waystones-neoforge-1.21.1-21.1.48.jar`
- [What Are They Up To (Watut)](/archive/mods-legacy/watut.md) (full): `watut-neoforge-1.21.0-1.2.7.jar`
- [WITS](/archive/mods-legacy/wits.md) (full): `wits-neoforge-1.3.1.jar`
- [World Preview NeoForged](/archive/mods-legacy/world_preview.md) (full): `world_preview-1.3.1.jar`
- [WorldWeaver: New Dawn](/archive/mods-legacy/wover.md) (test): `worldweaver-21.0.37.jar`
- [WunderLib: New Dawn](/archive/mods-legacy/wunderlib.md) (test): `wunderlib-21.0.12.jar`
- [Yeetus Experimentus](/archive/mods-legacy/yeetusexperimentus.md) (full): `yeetusexperimentus-neoforge-87.0.0.jar`
- [YetAnotherConfigLib](/archive/mods-legacy/yet_another_config_lib_v3.md) (test): `yet_another_config_lib_v3-3.8.2+1.21.1-neoforge.jar`
- [YUNG's API](/technical/mods/worldgen/yungsapi.md) (test): `YungsApi-1.21.1-NeoForge-5.1.9.jar`
- [YUNG's Better Caves](/archive/mods-legacy/bettercaves.md) (test): `YUNGs-Better-Caves-NeoForge-1.21.1-3.1.7.jar`
- [YUNG's Better End Island](/archive/mods-legacy/betterendisland.md) (test): `YungsBetterEndIsland-1.21.1-NeoForge-3.1.2.jar`
- [YUNG's Better Nether Fortresses](/archive/mods-legacy/betterfortresses.md) (test): `YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar`
- [YUNG's Bridges](/archive/mods-legacy/yungsbridges.md) (test): `YungsBridges-1.21.1-NeoForge-5.1.1.jar`
- [YUNG's Cave Biomes](/archive/mods-legacy/yungscavebiomes.md) (test): `YungsCaveBiomes-1.21.1-NeoForge-3.1.1.jar`
- [Zombie Awareness](/technical/mods/mobs-and-combat/zombieawareness.md) (test): `zombieawareness-neoforge-1.21.0-1.13.2.jar`
<!-- drop-lists:end -->
