---
type: Proposal
title: New uses for the Nether, End and Twilight Forest content
description: What to do with Better Nether, Better End and Twilight Forest content (F7). Fae mobs placed in the Nether as the Unseelie lands and the End as the Veil's edge, materials and crops fed into the pack's chains, Create and MMR hooks, goods for the merchant, nobles and market, and what to cut; grouped by effort, each checked against installed mods. Recommends the cuts first.
tags: [content, mobs, materials, economy, dimensions]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:12Z }
mods: { betternether: "21.0.35", betterend: "21.0.44", twilightforest: "4.8.3345", bclib: "21.0.35", incontrol: "1.21-10.4.0", kubejs: "2101.7.2-build.381", kubejs_create: "2101.3.1-build.18", create: "6.0.10", create_heat_js: "1.21.1-0.0.6", astages: "2.5.3-1.21.1" }
sources:
  - id: inv
    resource: ../../reference/research/2026-11-11-nether-end-twilight-inventory.md
    title: The F3 inventory (2026-11-12), mobs, materials, foods, stations, loot, structures and locks of the three mods, IDs confirmed
  - id: ic
    resource: ../../minecraft/mods/incontrol-1.21-10.3.1.jar
    title: InControl 10.3.1 jar, rule keys read with javap from RuleKeys, SpawnerRule, SpawnerConditions and SpawnerParser
  - id: tf
    resource: ../../minecraft/mods/twilightforest-1.21.1-4.8.3345-universal.jar
    title: Twilight Forest 4.8.3345 jar, recipes, restriction files, Restriction, Enforcement and ProgressionEvents read with javap
  - id: be
    resource: ../../minecraft/mods/BetterEnd-21.0.40.jar
    title: Better End 21.0.39 jar, recipe file names and biome files
  - id: bn
    resource: ../../minecraft/mods/BetterNether-21.0.31.jar
    title: Better Nether 21.0.30 jar, biome files, loot tables and biome modifications
  - id: kjs
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS jar, RecipeViewerEvents and the EMI remove-entries event
  - id: types
    resource: /apis/recipe-types.md
    title: Recipe types the pack can write from KubeJS, with Create's and MMR's
  - id: mat
    resource: /systems/materials.md
    title: Materials, the cold-iron spine, the metals in the pack and the eight backbone chains
  - id: mobs
    resource: /decisions/0011-fae-and-fantasy-mobs.md
    title: Decision 0011, the fae mob shortlist and the deferred steps (B-022)
  - id: vision
    resource: /design/vision.md
    title: The vision, stages, pillars and the open question on other dimensions (B-013)
  - id: dumps
    resource: ../../reference/dumps/item.txt
    title: Registry dumps (items, blocks, entity types, recipe types)
---

> **Engine change (2026-11-20):** where this proposal names MMR or MMR Create, read Multiblocked2: [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced them. Multiblocked2 has no built-in structure actions or experience, loot table and command outputs, which MMR had; those need scripts ([MBD2 machines](/apis/mbd2-machines.md)).

# What to decide

What the pack does with the content of Better Nether, Better End and Twilight Forest, now that the [inventory](../../reference/research/2026-11-11-nether-end-twilight-inventory.md) says what is there.[^inv] It feeds B-013 (other dimensions: keep or cut, and their place in the story) and B-022 (fae mobs). This proposal builds nothing and changes no pack content.

The frame is the vision's open idea: **the Nether as the hostile Unseelie lands, the End as the edge of the realm where the Veil is thinnest**, and Twilight Forest's dimension closed, its mobs and materials reused ([decision 0011](/decisions/0011-fae-and-fantasy-mobs.md)).[^vision][^mobs]

Every ID below is in `reference/dumps/` or, for biomes, recipes and loot tables, is a file in the mod's jar.[^dumps] The three vanilla Nether biome IDs are Minecraft's own and are not in a dump. "Checked" means the mechanism was read in an installed jar; "to test" means it has not run in game. Nothing here has run in game.

# Why now

The pack has changed little of this content: the Uncrafting Table is off (2026-11-17) and 12 Twilight biomes are remade in the overworld (B-035); Better Nether's and Better End's content is unchanged so far, and Twilight's portal still works. Several parts leak value around the planned economy: renewable metal, XP and wither skulls with no chain behind them.[^inv] Items 5, 6 and 10 of the Fable week (choices, plot, market) draw goods and rewards from this list.

# The tools that do the work

All installed, none needing a custom mod.

| Job | Tool | Status |
|---|---|---|
| Add a mob to a biome | A NeoForge biome modifier (`neoforge:add_spawns`) in `minecraft/kubejs/data/`, the way the pack already adds and removes ore features;[^mat] or an InControl `spawner.json` rule (`mob`, `persecond`, `attempts`, `amount`, `conditions` with `dimension`, `mindist`, `maxthis`, `norestrictions`, `validspawn`) | InControl keys checked in the jar;[^ic] the modifier type name is NeoForge's, not reread here; both to test |
| Stop or shape a spawn | InControl `spawn.json` (`mob`, `dimension`, `biome`, `biometags`, `structure`, `mintime`, `maxlight`, `gamestage`, `result`) | Keys checked;[^ic] `gamestage` with Astages to test (item 5 reads Astages) |
| Change a mob's drops | InControl `loot.json` (`mob`, `item`, `remove`, `removeall`), or a replacement loot table file in `minecraft/kubejs/data/<mod>/loot_table/` | Keys checked;[^ic] to test |
| Remove or replace recipes | KubeJS 7 recipe event; Create types through KubeJS Create; MMR through its schema. Every recipe added gets a `faetouched:` ID | In use in the pack now (metals);[^mat][^types] `bclib:alloying`, `bclib:smithing` and `betterend:infusion` formats not read: remove by ID or type, write new ones as data files only after reading the format |
| Hide items from EMI | KubeJS `RecipeViewerEvents` remove-entries event | Class present in the jar;[^kjs] to test |
| Turn off a mod feature | The mods' own configs | Keys read in the configs[^inv] |

# Ideas, grouped by effort

## Small: config lines and a few data files

**Cuts that close leaks** (see "What to cut" for the list): Twilight Forest's portal and uncrafting off, two magic cores to range 0, six oreberry smelting recipes removed, two loot tables replaced, four Better End alloying recipes removed. Each is one config key or one KubeJS line.

**Fae wildlife in the overworld from mobs already in the jars.** Beyond decision 0011's Twilight Forest list:
- `betterend:silk_moth` and `betterend:dragonfly` as meadow and swamp wildlife; the moth drops `betterend:silk_fiber`, a first source for the flax-to-folio chain.
- `betternether:firefly` in forests at night. To test: whether these three mobs' own spawn checks pass outside their dimensions (not read). InControl's `norestrictions` condition is the fallback.[^ic]

**Transformation powder as a gift, not loot.** `twilightforest:transformation_powder` has no recipe; with the dimension closed nobody can get it. Its data map already turns cows into `twilightforest:deer`, pigs into `twilightforest:boar`, sheep into `twilightforest:bighorn_sheep`, parrots into `twilightforest:tiny_bird`, bats into `twilightforest:raven`.[^inv] Handed out by the merchant, it gives the builder track fae livestock with no spawn rules. The data map is a file, so pairs the pack does not want (ghast to ghastguard, zombified piglin to minotaur) can be dropped.

## Medium: a script or rule file per idea

**The Nether as the Unseelie lands.** Hostile fae from decision 0011's shortlist, placed by biome:

| Mob | Where | Why |
|---|---|---|
| `twilightforest:redcap`, `twilightforest:redcap_sapper` | `minecraft:nether_wastes`, `minecraft:crimson_forest`, `betternether:nether_grasslands`, `betternether:gravel_desert` | The classic Unseelie goblin; replaces the naga's slot (below) |
| `twilightforest:wraith` | `minecraft:soul_sand_valley`, `betternether:soul_plain`, `betternether:bone_reef` | Soul biomes |
| `twilightforest:skeleton_druid` | `betternether:nether_swampland`, `betternether:old_swampland`, `betternether:gloomwood` | Swamp and dark wood, as in 0011's overworld sketch |
| `twilightforest:hostile_wolf` | `betternether:crimson_pinewood`, `betternether:wart_forest` | Pack hunters in the woods |
| `twilightforest:kobold` | stays in overworld caves (0011) | Kobold Ore is theirs |

Decide the fate of Better Nether's own mobs at the same time: `betternether:naga` and `betternether:skull` drop `minecraft:wither_skeleton_skull` in every Nether biome, and the naga is injected into vanilla biomes by `data/wover/worldgen/biome_modifications/entities.json`.[^bn] Options: replace their two loot tables, deny them with InControl, or override the modification file from `minecraft/kubejs/data/`. `betternether:jungle_skeleton` and `betternether:flying_pig` are harmless.

**The End as the Veil's edge.** Quiet and uncanny, not a second war zone: `twilightforest:mist_wolf` and `twilightforest:wraith` in `betterend:shadow_forest` beside its own `betterend:shadow_walker`; `mowziesmobs:lantern` (0011's will-o'-the-wisp) in `betterend:foggy_mushroomland` and `betterend:lantern_woods`; `twilightforest:raven` in `betterend:dragon_graveyards`. Whether Twilight Forest mobs spawn under the End's light rules is to test.

**Materials into the backbone chains.**[^mat] Candidates, not decisions:

| Material | New function | Chain |
|---|---|---|
| `twilightforest:ironwood_ingot` (raw iron, `twilightforest:liveroot`, gold nugget) | The iron the fae tolerate: a realm-born metal beside bog iron | Bloom Road |
| `twilightforest:steeleaf_ingot`, `twilightforest:knightmetal_ingot`, `twilightforest:fiery_ingot`, `twilightforest:carminite` | No source once the dimension closes: noble payments (below) | rewards |
| `betternether:nether_ruby` (`c:gems/ruby`) | Jewel bearings for clockwork | the Movement |
| `betterend:amber_gem`, `betterend:aurora_crystal`, `betterend:crystal_shards` | Lenses and fae jewellery | Scryer's Glass |
| `betterend:crystalline_sulphur` | Chemistry and powder | peat to petrol, the Muster |
| `betterend:silk_fiber`, `betternether:agave_leaf`, `twilightforest:raven_feather` | Cloth, fibre, quills | flax to folio |
| `twilightforest:tannin`, `twilightforest:tanned_leather` | Leather goods | flax to folio |
| `betternether:agave_medicine`, `betternether:herbal_medicine`, `betternether:black_apple` | Medicine the war asks for | Dian Cecht's Well |
| `betterend:gelatine`, `twilightforest:gelatinous_slime_drop` | Binder and glue | medicine, print |
| `betternether:cincinnasite_ingot` | An orichalcum ingredient | bronze and orichalcum |
| `betterend:thallasium_ingot`, `betterend:terminite_ingot`, `betterend:aeternium_ingot` | A source for the pack's sourceless rare metals (`faetouched:starfall_iron_ingot`, `faetouched:sidhe_silver_ingot`), found only at the Veil's edge | Bloom Road, late |

**Crops with a second use.** The eight Twilight Forest berries have stacking effects (`twilightforest:stingberry` Strength with Mining Fatigue, `twilightforest:duskberry` Night Vision with Blindness):[^inv] ingredients for medicine and war draughts through Farmer's Delight cooking or Create mixing, not just snacks. `twilightforest:torchberries` (Glowing) as a light and dye source. The oreberry bushes, once their smelting is cut, could stand as the "fairy gold" the materials system set aside: `twilightforest:gold_berry` as gold that is not what it seems.

**The drying rack as an early standalone machine.** The vision wants lone machines doing recipes players expect before factories take over.[^vision] The 18 drying racks craft from wood, and `twilightforest:drying` already makes twelve jerkies and `twilightforest:tanned_leather`. Keep it for stage 1; a factory drying module can take the same goods at scale later. The recipe type's KubeJS support is not confirmed: new drying recipes would be data files, format to read first.

**Create hooks.** Types in the dumps:[^types]
- `create:haunting` (soul fire) as "Unseelie corruption": overworld goods turned into their Nether forms, for example a plain berry into `twilightforest:blightberry`. `create:splashing` as the cleansing reverse.
- `create:crushing` for `betternether:cincinnasite` and Better End's ores, with by-products, like the pack's galena.
- `create:mixing` with heat for the alloys the End Stone Smelter makes now; heat tiers by stage through Create Heat JS ([API note](/apis/create-heat-js.md), untested). Twilight Forest already tags `twilightforest:fiery_block` as a passive boiler heater.[^inv]
- `create:milling` for the dye plants (`betterend:hydralux_petal`, `betternether:ink_bush`).

## Large: new systems or many recipes

**Nobles pay in what the closed dimension held.** The vision's nobles give "expensive materials the player can't find alone".[^vision] With the bosses gone, their loot has no source, which makes it exactly that: `twilightforest:steeleaf_ingot`, `twilightforest:knightmetal_ingot`, `twilightforest:fiery_ingot`, `twilightforest:carminite`, `twilightforest:naga_scale`, `twilightforest:arctic_fur`, the magic saplings (`twilightforest:sorting_sapling`), `betterend:eternal_crystal`, the smithing templates. "Knowledge" can be a station: a noble grants the `betterend:infusion_pedestal` ritual (the `twilightforest:uncrafting_table` was the other option, until the author disabled it, 2026-11-17). This is item 6's raw material for choice pairs (steeleaf or knightmetal; the Nether's ruby or the End's amber).

**Ore outposts in the other dimensions (B-012).** Create Ore Excavation veins restricted to Better Nether and Better End biomes: ruby and cincinnasite in the Unseelie lands, thallasium and amber at the Veil's edge. Whether trains can link them through portals at Create 6.0.10 was not checked; the End has no train route at all, so End goods would move by hand or by package.

**An MMR medicine or rations module** (stage 3 or 4) that takes agave, herbs, black apples and berries and gives medicine and jerky in bulk for the war. Buildable with `modular_machinery_reborn:machine_recipe`;[^types] the cost is the design, not the mechanism.

**Twilight Forest's biome locks, reused.** Restrictions are a datapack registry keyed by biome: a file names the advancements that lift it and one of five effects (`twilightforest:hunger`, `darkness`, `fire`, `frost`, `acid_rain`).[^tf] The lookup takes any biome's key, so a file for a Nether or End biome may make the Unseelie lands hurt until a contract's advancement is earned. To test: `ProgressionEvents` first calls `isProgressionEnforced`, not read, which may limit it to the Twilight dimension. If it does, a KubeJS player-tick script does the same with more work.

**Hostility that grows with the story.** InControl's `gamestage` key on spawn rules could bring Unseelie mobs into the overworld only once the war stage starts.[^ic] It rests on Astages feeding InControl, which item 5 checks.

# Goods the merchant, nobles and market could ask for

| Who | Wants | Candidates |
|---|---|---|
| Merchant (stage 2: short chains, curiosities to trade to other fae) | Things one or two steps deep | jerkies (`twilightforest:venison_jerky`), `twilightforest:berry_medley`, `twilightforest:tanned_leather`, `betterend:silk_fiber`, `betterend:amber_gem`, `betternether:stalagnate_bowl_mushroom` |
| Nobles (stage 3: bulk and complexity) | Luxuries by the crate | the jellies (`betterend:sweet_berry_jelly`, `betterend:blossom_berry_jelly`, `betterend:shadow_berry_jelly`), `betterend:umbrella_cluster_juice`, `betterend:cave_pumpkin_pie`, cut gems, music discs as rarities, lenses and clockwork made with ruby and amber |
| Rulers (stage 4: the war) | Weapons, medicine, rations | `betternether:agave_medicine`, `betternether:herbal_medicine`, jerky by the thousand, `twilightforest:meef_stroganoff`, `twilightforest:arctic_fur` gear for a winter campaign, `twilightforest:ice_bomb`, knightmetal arms |
| Market (rate-based demand) | Renewable goods with real chain depth and no loop | jerky lines (animal farm, butchery, drying), jellies (crop, sugar, cooking), tanned leather, silk, cooked `betterend:end_fish_cooked`, dried `betterend:end_lily_leaf_dried` |

Market goods must wait for item 9's loop check. Known loops to close first: oreberries, gear recycled to nuggets (the Uncrafting Table is closed: disabled, 2026-11-17).

# What to cut

| Cut | How | Why |
|---|---|---|
| Twilight Forest's dimension and bosses | `disablePortalCreation = true` and a never-granted `portalUnlockedByAdvancement` (decision 0011) | Decided; this proposal only lists what it strands |
| The Uncrafting Table, entirely (the author's call, 2026-11-17; done) | `disableUncraftingTable = true`: every use off; the same key switches off its crafting recipe (crafting tables around a `twilightforest:maze_map_focus`) and its loot entries (`hill_2`, `graveyard`). Its three uncrafting-only recipes (tipped arrow, written book, `relinquish_keepsakes`) go with it | Reverses any recipe for XP: breaks a market built on chains |
| Oreberry smelting | Remove `twilightforest:material/smelted_iron_nugget`, `smelted_gold_nugget`, `smelted_copper_nugget` and the three `blasted_` ones | Renewable iron, gold and copper beside bog iron |
| `twilightforest:essence_berry` | Hide it, or keep as a rare reward | 6 to 19 XP per berry from a bush |
| Time and mining cores | `timeCoreRange = 0`, `miningCoreRange = 0`; hide `twilightforest:ore_magnet` | Faster ticking and pulled ores undercut factories and Ore Excavation |
| Cinder Furnace | No recipe: stays out unless given | Multiplies smelting output |
| Wither skulls from `betternether:naga` and `betternether:skull` | Replace `data/betternether/loot_table/entities/naga.json` and `skull.json` | The wither for the price of a walk |
| End Stone Smelter's extra ingots | Remove `betterend:additional_copper`, `additional_gold`, `additional_iron`, `additional_netherite` | More ingots per ore than the pack's chains give |
| Better End gear to nuggets | Remove the 36 `*_nugget_smelting` and `*_nugget_blasting` recipes (thallasium and terminite gear)[^be] | A recycling loop |
| The infusion ritual's enchanted books | Remove or reprice about 38 of the 48 `betterend:infusion` recipes | Cheap top enchantments; the ritual itself is worth keeping |
| Cincinnasite Forge | Hide, or keep as decoration | A furnace beside Create |
| Three more tool and armour families per dimension | The author's call: keep (pillar 1 keeps survival gear easy) or trim to one per dimension | 12 Nether and 18 End armour pieces, 38 tools |
| Twilight Forest items with no use left | EMI hiding by script: decision 0011 counted about 290 items | Pillar 5: what EMI shows should be reachable |

Not cuts: the wood, stone and plant sets of all three mods are the builder track's gain and stay.

# Options

**A. Cuts only.** Close the leaks above and stop. About 15 config and script lines and two loot files; a session. The dimensions stay as the mods made them.

**B. Cuts, then the Unseelie Nether and the Veil's-edge End.** A, plus the mob placement, the Better Nether mob decision and the materials table worked into recipes as the chains get built. Several sessions spread over the materials work, each small. Needs the author's art for nothing; needs B-010's biome list settled for the overworld half only.

**C. Everything, including the large ideas.** B, plus noble payments, dimension outposts, the medicine module and reused locks. These depend on items 5, 6 and 10 and on B-012; they are designs to fold into those, not work to start alone.

Trade-offs: A is safe but leaves two dimensions that ignore the story. B gives the story its two places for little cost, since the mobs and biomes exist already. C is where the content pays for itself, and where most can go wrong: every reward must be checked for a loop.

# Recommendation

**Do A now, adopt B as the direction, and hand C's ideas to items 5, 6 and 10 as inputs.** The cuts are cheap, reversible and wanted whatever else is decided. Start B with one test: three InControl or biome-modifier rules putting `twilightforest:redcap` in `minecraft:nether_wastes`, `twilightforest:wraith` in `minecraft:soul_sand_valley` and `mowziesmobs:lantern` in `betterend:foggy_mushroomland`, to learn whether the mobs' own spawn checks pass before anything is designed around them.

Rough cost: A one session; B's test half a session, the rest riding on materials work; C unpriced until its parent items land.

# How it serves the pillars

- **1, two tracks:** the builder keeps every wood, stone and plant set; transformation powder and fae wildlife need no machines. No survival tool is gated.
- **2, scale without lag:** nothing here adds ticking machines; cutting the time core removes one risk. More spawn rules cost little, but the Nether's mob caps should be watched.
- **3, one backbone:** alloying, crushing and the corruption recipes move to Create; the other mods' stations become gifts, decoration or early standalone machines.
- **4, a living economy:** the cuts remove the loops a rate-based market cannot survive; the goods table gives it renewable goods with chains.
- **5, discoverable:** stranded items are hidden from EMI; every new recipe carries a `faetouched:` ID.

# Questions for the author

1. Do the cuts go ahead as listed, or does anything on that table stay (the Uncrafting Table as a noble's gift, the essence berry as a reward)? The Uncrafting Table part is settled: **Decided (the author's call, 2026-11-17): the table is disabled entirely** (`disableUncraftingTable = true` in `twilightforest-common.toml`): no use, no loot, no recipe. The branching plotline's C5 needs another side B. The BetterEnd and BetterNether machine rows are settled too: **the author's call (2026-11-18): their machines are to be disabled and hidden** (BetterEnd's infusion ritual, anvils and End Stone Smelter among them; [processing techniques](/systems/processing-techniques.md), [Better End](/mods/betterend.md)), so the infusion ritual is not kept, against the cuts table's "worth keeping". Still open: oreberry smelting, the essence berry, the time and mining cores, the naga and skull drops, the gear-to-nugget recipes, the gear families and Twilight's hiding.
2. Better Nether's naga and skull: new drops, removed, or replaced by redcaps?
3. Is the End quiet and uncanny, as sketched, or should it be dangerous too?
4. Three extra gear families per dimension: keep all, or one each?
5. Should ironwood be the realm's "tolerated iron" beside bog iron, or is that one metal too many?
6. Is the drying rack a stage 1 machine, or should drying wait for Create? **Answered (the author's call, 2026-11-18):** Twilight's drying rack stays as an early hand route only, a second way to a result, never a step in a processing technique chain ([processing techniques](/systems/processing-techniques.md)).

# Open questions

- Whether Better End's and Better Nether's mobs pass their own spawn checks in other dimensions; not read, and none tested in game (B-022). Twilight Forest's were read in source (2026-10-29 research): vanilla monster or animal rules or a light check, nothing tied to the dimension ([Twilight Forest](/mods/twilightforest.md); `reference/research/2026-10-29-twilight-forest-mobs.md`).
- Answered: Twilight Forest's restrictions act outside its dimension, by biome in any dimension while the gamerule `tfEnforcedProgression` is on (the default): the player tick calls `Enforcement.enforceBiomeProgression` after `LandmarkUtil.isProgressionEnforced`, which reads only that gamerule (read from the Twilight Forest 4.8.3345 jar, not run in game). The pack drops the swamp, dark_forest and fire_swamp locks (`minecraft/kubejs/data/twilightforest/twilight/restrictions/`; [Twilight biomes in the overworld](/archive/proposals/twilight-biomes-overworld.md)); all three are unchecked in game.
- Answered: the formats of `bclib:alloying`, `bclib:smithing`, `betterend:infusion` and `twilightforest:drying` were read in the jars (2026-11-18) and are in [Recipe types](/apis/recipe-types.md); each loads from datapack files and from KubeJS `event.custom`, no schema. With the BCLib and BetterEnd machines to be disabled, only `twilightforest:drying` (a hand route) still matters.
- Answered for player stages: InControl's `gamestage` reads a player's AStages stages through AStages' mixin `AModRuleCompatibilityLayer`, which overwrites InControl's `ModRuleCompatibilityLayer` (read in the AStages 2.5.3 and InControl 10.3.1 jars, not run in game); server-wide stages aren't shown to count.
- Trains through portals at Create 6.0.10.
- Where oreberry bushes generate, and so whether cutting the recipes is enough.

[^inv]: `reference/research/2026-11-11-nether-end-twilight-inventory.md`: spawns, drops, foods read from bytecode, stations, loot, locks and the pack's configs.
[^ic]: InControl 10.3.1 jar: `mcjty/incontrol/rules/support/RuleKeys`, `mcjty/incontrol/spawner/SpawnerRule`, `SpawnerConditions` and `SpawnerParser`, key strings read with `javap` on 2026-11-12.
[^tf]: Twilight Forest 4.8.3345 jar: `data/twilightforest/twilight/restrictions/swamp.json`; `twilightforest/util/Restriction` (`getRestrictionForBiome` looks the biome's key up in the restrictions registry), `twilightforest/util/Enforcement`, `twilightforest/events/ProgressionEvents`; `data/twilightforest/recipe/` (no recipe file for the Cinder Furnace, ore magnet, transformation powder or magic cores; the Uncrafting Table's `uncrafting_table.json` carries the `twilightforest:uncrafting_table_enabled` condition; drying racks under `recipe/wood/`).
[^be]: Better End 21.0.39 jar: `data/betterend/recipe/additional_*.json` and the `*_nugget_smelting.json` and `*_nugget_blasting.json` files (36 counted: 18 thallasium, 18 terminite); `data/betterend/worldgen/biome/`.
[^bn]: Better Nether 21.0.30 jar: `data/betternether/loot_table/entities/naga.json` and `skull.json`, `data/wover/worldgen/biome_modifications/entities.json`, `data/betternether/worldgen/biome/`.
[^kjs]: KubeJS 2101.7.2 jar: `dev/latvian/mods/kubejs/plugin/builtin/event/RecipeViewerEvents`, `integration/emi/EMIRemoveEntriesKubeEvent`.
[^types]: [Recipe types](/apis/recipe-types.md) and `reference/dumps/recipe_type.txt`.
[^mat]: [Materials](/systems/materials.md): the metals script, the NeoForge biome modifiers under `minecraft/kubejs/data/faetouched/`, the backbone chains.
[^mobs]: [Decision 0011](/decisions/0011-fae-and-fantasy-mobs.md).
[^vision]: [The vision](/design/vision.md), stages, pillars and open questions.
[^dumps]: `reference/dumps/item.txt`, `block.txt`, `entity_type.txt`, `recipe_type.txt`.
