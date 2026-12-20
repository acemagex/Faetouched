# The recipe graph (Fable week item 9, 2026-11-12)

One run of `tools/recipe-graph.js` on 2026-11-12 over the game's export of 2026-11-10T21:36Z (the main folder's `minecraft/local/visualizer/` and `minecraft/local/dumps/`), from branch `reserve/2026-11-18-fable`. Nothing was run in game and no pack file changed. The first half of this report says what the tool does, what it found that looks worth acting on, and what it cannot see; the second half is the tool's own output.

> **Rerun, 2026-11-17** (Fable week review, section 3d, item 4): the tool's output below was regenerated on the same export after item 13 added two world rules (concrete powder hardening, and stripping logs with an axe). They add 400 `world:stripping` and 16 `world:concrete` entries and shorten chains: depth 7 falls from 486 items to 81, depth 6 from 80 to 65, and depths 0 to 3 grow (2899, 20220, 13787, 7645). What can be reached is unchanged (47,575 of 51,334), and so are every other section and the choice pairs. In the first half, the raw-source table gains the two rules and locking `create:andesite_alloy` now loses 777 items, not 1,197 (stripped logs no longer need Create's saw); the strict reach (88.1%) and the other lock examples were rerun and still hold.

Run it again from the main folder with `node tools/recipe-graph.js report --out <file.md>` (from a worktree, which has no export, add `--data <the main folder>`). The README's "Asking questions of the recipe graph" has the other commands.

## What the tool does

It reads every recipe the game exported and turns the pack into a graph: items and fluids are the nodes, and a recipe joins the things it consumes to the things it makes. A recipe can run once every one of its inputs can be had (any one member of a tag will do) and the machine for its recipe type can be had. An item can be had once any one recipe for it can run. The tool starts from the raw sources and repeats that rule until nothing new turns up.

**Raw sources** are what makes this more than a recipe list. The tool builds them from the export:

| Kind | Where it comes from | Count |
|---|---|---|
| `source:worldgen` | a block that a configured feature places (its loot), and Dynamic Trees' tree loot | 1,633 |
| `source:mob` | the loot table of an entity type | 179 |
| `source:loot` | chests, fishing, bartering, gifts, archaeology | 419 |
| `source:seed` | `tools/recipe-graph-sources.json`: terrain no feature places, and items that come from using something (a bucket on water, a hive) | 18 items and fluids, 29 blocks |
| `source:presumed` | a block whose loot is the only origin of an item is presumed to occur in the world | 705 |
| `loot:block`, `loot:grown`, `loot:plant` | placing a block and breaking it, where it drops something else; crops | 2,281 |
| `world:bucket`, `world:weathering` | a bucket on a fluid; copper weathering, by item name | 112 |
| `world:concrete`, `world:stripping` | concrete powder in water; an axe on a log, stem or bamboo block, by item name (added by item 13) | 416 |

The presumed sources are a guess, and the tool says so: `--strict` leaves them out (88.1% of items are then reachable, against 92.7%).

**The questions it answers:**

- what cannot be reached, and which missing input stands in the way;
- orphans: inputs that nothing gives, empty tags, IDs that are not registered;
- cycles: groups of items that can be turned into one another;
- loops that give back more than they take, the exploits a rate-based market has to know about;
- how many recipes lead to each item, and how long its shortest chain is;
- which machines run which recipe types;
- what is lost when recipes, recipe types, mods or items are locked (`lock`), and whether each choice pair of the branching plotline keeps its goals (`pairs`);
- for one item, every recipe for it with what is missing, and its shortest chain (`item <id>`).

The graph is a module of its own, `visualizer/src/shared/recipe-graph.ts`, with no imports, so the later items can build on it: tools load it through `require('./recipe-graph.js').loadPack()`, and the visualizer can import the same file for the ratio planner. Chain depth per item (for ranking market goods) is in the `--json` output.

## Findings worth a look

Each is the tool's word unless it says "checked".

1. **Three of the pack's metals have no origin.** `faetouched:sidhe_silver_ingot`, `faetouched:starfall_iron_ingot` and `faetouched:argetlam_ingot` are made only from their own nuggets, and the nuggets only from the ingots. Checked with `item`: one recipe each, each waiting for the other. These six items are the only `faetouched:` items out of reach; the other 63 can be made.

2. **Create Diesel Generators' wood chips multiply.** Five loops through recipes with a single input give back more than they take:

   | Gain per round | Loop |
   |---|---|
   | 3.64 | 4 wood chips to a chip wood block, wire-cut into 4 sticks, 7 sticks into 3 ladders, ladders crushed to 8.5 chips each |
   | 1.96 | chip wood block to 2 slabs, 7 slabs to a composter, the composter crushed to 27.5 chips |
   | 1.88 | 4 chips to a chip wood block, the block crushed to 7.5 chips (it counts as planks) |
   | 1.75 | chip wood block to 2 slabs, each slab crushed to 3.5 chips |
   | 1.5 | chip wood block wire-cut into 4 sticks, each stick crushed to 1.5 chips |

   The crushing outputs are expected values (count times chance). Every loop needs only a press or crafting table, wire cutters and crushing wheels, so it runs unattended. Wood chips are a fuel input in that mod, so the loop is free fuel, and free sticks, ladders and composters for any market that buys them. Fix: remove `createdieselgenerators:crafting/chip_wood_block` or the crushing recipes for chip wood, or keep chip wood out of the planks tags. Not checked in game.

3. **The Uncrafting Table is a duplication machine in this pack, and C5's side B cannot be made safe by tuning.** *(2026-11-17: the author disabled the table entirely, `disableUncraftingTable = true`, so this finding now describes the config before that change; a rerun would report the table off.)* As configured (`twilightforest-common.toml`: uncrafting on, shaped recipes only, one recipe disabled), 19,192 crafting recipes can be reversed. For 991 items there is a cheaper way to make the item than the crafting recipe the table reverses, so making it the cheap way and uncrafting it returns more than it cost (994 recipe pairs):

   | The cheap way | Items | Example |
   |---|---|---|
   | Create's saw (`create:cutting`) | 653 | 1 plank sawn into a fence gate; uncrafting the gate returns 2 planks and 4 sticks |
   | The stonecutter | 316 | 1 stone cut into 1 stairs; uncrafting 4 stairs returns 6 stone |
   | Framed Blocks' saw | 21 | 1 framed cube into a framed bookshelf, lantern or tank; uncrafting returns 9 items |
   | Create's mixer | 2 | andesite alloy mixed from 1 andesite and 1 iron nugget (or zinc), uncrafted into 2 and 2: both double each round |
   | Diesel Generators | 2 | a minecart coupling moulded from 1 input, uncrafted into 3 |

   The alloy loop is the one that matters for a market: one nugget and one andesite become two of each, every round, so iron and zinc nuggets come from nothing. Uncrafting costs experience (`uncraftingXpCostMultiplier = 1.0`), which is the only brake. Besides the gains, 1,400 reversible recipes have a slot that takes a tag, and the table lets the player choose which member comes back: any plank becomes any other plank (4,042 kinds with the variant mods), any wool any other wool. For a market that prices goods apart, that is a free exchange between everything in a tag. Options: take side B out of C5 (the proposal already allows it), or set `disableUncrafting = true` and keep only Twilight Forest's own three uncrafting recipes, or whitelist recipes with `flipRecipeList`. The pair counts come from recipe data; the table's behaviour is from the config file's own comments and was not read in the jar.

4. **Recipes for a mod that is not installed.** 179 recipes and 4 tags are in the `feywild` namespace, and 189 of the 202 unregistered IDs the recipes mention are `feywild:` items. `feywild` is not in `reference/modlist.csv`. Some installed mod or data pack ships them; the tool does not say which. They load, and can never run.

5. **Choice pairs: C9 fails, C5 fails on the market, the rest hold on today's recipes.** See the next section.

6. **Inputs that nothing gives** (27 outside the variant namespaces). Most are items from a mob or a mechanic the export cannot show, and are gaps in the tool's sources, not in the pack: `crittersandcompanions:pearl`, `betterend:lumecorn_rod`, `mowziesmobs:captured_grottol`. Three are worth a look: `createoreexcavation:raw_redstone`, `raw_diamond` and `raw_emerald` are asked for by recipes and made by none, so the veins that should give them may be missing; `numismatics:cog` and the other five coins have no source, which is right until the market pays them out.

7. **Every machine in the table can be reached**, so requiring machines changes nothing today (`--no-machines` gives the same counts). Create Diesel Generators' two distillation recipes cannot run: crude oil has no source in the model (it is pumped from the world).

## The choice pairs (item 6)

`node tools/recipe-graph.js pairs` reads `tools/recipe-graph-pairs.json`, which holds the ten pairs of `knowledge/proposals/branching-plotline.md` with the items the proposal names for each side. For each pair it locks one side's items and asks what else is lost, then the other side. A pair **holds** when every named item can be had today and locking either side loses no goal. The goals are the pair's "Both reach" items where the proposal names any (only C9 does), and the 63 `faetouched:` items that can be made today.

**What this check can and cannot say.** The recipe sets behind each seal are not designed yet, so the check runs on today's recipes: it shows whether a side's material exists, what already depends on it, and whether the two sides are tangled. It cannot show that the future sets reach the future goals. Run it again when the sets exist, with their recipes in the lock.

| Pair | Result | What the run showed |
|---|---|---|
| C1 The Merchant's first crate | not checkable | both sides are placeholders |
| C2 Drying or jellies | holds | both goods can be made; locking either loses nothing else. Neither is used by any recipe, so they are pure trade goods |
| C3 Steeleaf or knightmetal | holds | both are raw (loot and mobs). Locking knightmetal loses 7 Twilight Forest items, locking steeleaf 2; no pack item needs either |
| C4 Amber or ruby | holds | both raw. Locking ruby loses 4 tools; locking amber loses 7 items, among them the crystalite armour and the respawn obelisk |
| C5 Infusion or unmaking | holds for goals, **fails for the market** | locking the pedestal loses 7 items (crystalite armour, enchanted petal and membrane). Locking the Uncrafting Table loses nothing, but the table itself is finding 3 above |
| C6 Silk or leather | holds | both raw. Locking tanned leather loses the 6 traveller's items; silk fibre has 1 use |
| C7 Agave or herbal medicine | holds, with a note | both medicines are made from `betternether:agave_leaf`, so the two sides share their one input: there is no second route here, only two recipes. The leaf is dropped by the agave plant in code (checked: `BlockAgave` in the BetterNether 21.0.30 jar names it), so it is in the seed list |
| C8 Winter or fire | holds | arctic fur and the ice bomb are raw; fiery ingots are 1 step deep. Locking either side loses nothing outside it |
| C9 Thallasium or terminite | **fails** | the two goals, `faetouched:starfall_iron_ingot` and `faetouched:sidhe_silver_ingot`, cannot be made on either path, or at all (finding 1). Also: `betterend:end_stone_smelter` needs thallasium, and the smelter is the only machine that alloys terminite, so with thallasium locked, terminite comes from loot only. Side B leans on side A |
| C10 The Queen or the King | not checkable | both sides are placeholders |

So: seven pairs keep every goal reachable on both paths today (C2, C3, C4, C5, C6, C7, C8), one does not (C9), two cannot be judged (C1, C10). The proposal's marks are updated to say so; nothing else in it is changed.

## Locking, in general

`lock` takes recipes (IDs, `*` as a wildcard), recipe types, mods and items, on the command line or as named stages in a file, and prints what was reachable before and is not now. Three examples from this run:

| Lock | Lost besides the locked things |
|---|---|
| `--types create:mixing` | 215 items: 68 of Create's, 43 of Diesel Generators', 36 of Create Deco's, 23 `faetouched:` items, 19 of Numismatics' |
| `--items create:andesite_alloy` | 777 items (1,197 before item 13's stripping rule, when stripped logs needed Create's saw); `faetouched:bronze_ingot` and the mechanical press among them |
| `--mods twilightforest` | 1,133 items: 985 of Every Compat's, 131 of Stone Zone's, 16 of Dramatic Doors' and 1 of Minecraft's; no `faetouched:` item |

A stage is a named lock in a JSON file (`--stage <name> --lock-file <file>`), with its own goals; the command exits with 1 when a goal is lost, so a script can use it as a check. No stage file is written yet, because the stages are not decided.

## What the tool cannot see

- **Sources the export does not hold.** Villager trades, blocks from structures and from noise settings or surface rules, mob drops and block drops decided in code, anything a quest or script hands out. The seed list and the presumed sources cover part of this. An item listed as unreachable is a question, not a verdict: 890 items outside the variant namespaces are unreachable, and many are creative-only (command blocks, spawn eggs, Easy NPC's 54 items) or come from one of these blind spots.
- **Sources that are too generous.** A block any feature places counts as found in the world, so a village's blast furnace is a raw source at depth 0. Mobs count whether or not they spawn anywhere. Depths near the bottom are therefore a little low.
- **Recipes read by the fallback adapter** (1,600 or so: Farmer's Delight cutting, Framed Blocks, Better End infusion, smithing variants; the last table lists them). Inputs and outputs are found by key name, counts may be missed, and attribute names were read as items until the tool started dropping unregistered IDs.
- **Loops with more than one consumed input.** The loop search follows recipes with a single consumed slot, and the recycling check pairs one such recipe with one several-input recipe. A loop that needs two several-input recipes is not found. One pair turned up (a stick moulded from chip wood, then crushed), which is part of finding 2.
- **Counts in loot** are the largest single roll without Fortune; drops that depend on a block state (crops, stacked layers) are left out of the loop search.
- **Chances** count as expected values, so "gain 1.88" means on average.
- **Stages.** Nothing in the export says which stage a recipe belongs to, so `lock --stage` needs a hand-written file.
- **Tested on made-up packs** (`node tools/test-recipe-graph.js`, 21 tests then, 23 on 2026-11-17) and on this one export. Not reviewed by a second reader.

---

# The tool's output

## The graph

Export of 2026-11-10T21:36:09.145Z, 31087 recipes: 144 of viewer-only types left out, 14 Chipped workbench recipes read as exchanges inside their tags, 202 unregistered IDs removed from slots. 30929 recipes in the graph, 51297 registered items and 37 fluids. 30722 recipes can run (99.3%); 47575 of 51334 items and fluids can be reached (92.7%).

Mode: presumed sources on, machines required, Uncrafting Table not in the graph.

| Source kind | Tables or entries |
|---|---|
| `loot:plant` | 1842 |
| `source:worldgen` | 1633 |
| `source:presumed` | 705 |
| `source:loot` | 419 |
| `world:stripping` | 400 |
| `loot:block` | 312 |
| `source:mob` | 179 |
| `loot:grown` | 127 |
| `world:bucket` | 62 |
| `world:weathering` | 50 |
| `source:seed` | 18 |
| `world:concrete` | 16 |

Presumed sources by namespace: everycomp 140, betterend 121, modular_machinery_reborn 86, twilightforest 70, regions_unexplored 58, betternether 53, minecraft 39, biomesoplenty 25, create 21, biomeswevegone 20, rottencreatures 18, suppsquared 16, multibeds 10, supplementaries 10, bits_n_bobs 3, ....

## Unreachable items

3759 registered items and fluids have no chain from the sources: 1009 that nothing makes or drops, and 2750 whose recipes all need something unreachable. 890 are outside the variant namespaces (everycomp, stonezone, chipped).

| Namespace | Unreachable | Of those, with a recipe that cannot run |
|---|---|---|
| everycomp | 2796 | 2715 |
| minecraft | 110 | 0 |
| twilightforest | 98 | 2 |
| supplementaries | 75 | 0 |
| stonezone | 73 | 0 |
| easy_npc | 54 | 0 |
| biomesoplenty | 47 | 4 |
| create | 41 | 1 |
| dtbwg | 30 | 0 |
| crittersandcompanions | 29 | 5 |
| mowziesmobs | 26 | 0 |
| dtru | 25 | 0 |
| mmrcreate | 25 | 0 |
| dramaticdoors | 24 | 0 |
| cosmeticarmoursmod | 23 | 3 |
| fairylights | 21 | 0 |
| endermanoverhaul | 20 | 0 |
| bits_n_bobs | 19 | 0 |
| betterend | 17 | 5 |
| creeperoverhaul | 16 | 0 |
| rottencreatures | 15 | 0 |
| dynamictrees | 13 | 0 |
| dtbetterend | 12 | 0 |
| dtbetternether | 12 | 0 |
| dtbop | 12 | 0 |

31 more namespaces: dttwilightforest 10, biomeswevegone 9, createdieselgenerators 9, longwings 9, farmersdelight 7, numismatics 7, sophisticatedbackpacks 7, betternether 6, faetouched 6, ftbquests 6, modular_machinery_reborn 6, yungscavebiomes 5, dynamictreesplus 4, variantsandventures 4, createoreexcavation 3, regions_unexplored 3, sophisticatedcore 3, waystones 3, create_jetpack 2, dtterralith 2, easy_npc_config_ui 2, extendedwrenches 2, moonlight 2, solonion 2, amendments 1, artifacts 1, ftblibrary 1, gravestone 1, icarusrewinged 1, mechanicals 1, streamsreflowing 1.

### What stands in the way

Slots that nothing reachable fills, by the number of recipes that cannot run for want of them.

| Missing | Recipes | For example |
|---|---|---|
| `unregistered feywild:elven_quartz_block` | 9 | `feywild:autumn_elven_quartz_block` |
| `unregistered feywild:autumn_tree_planks` | 8 | `feywild:autumn_tree_planks_button` |
| `unregistered feywild:spring_tree_planks` | 8 | `feywild:spring_tree_planks_button` |
| `unregistered feywild:summer_tree_planks` | 8 | `feywild:summer_tree_planks_button` |
| `unregistered feywild:winter_tree_planks` | 8 | `feywild:winter_tree_planks_button` |
| `fluid:create:potion` | 5 | `create:filling/glowstone` |
| `unregistered feywild:autumn_elven_quartz_block` | 5 | `feywild:autumn_elven_quartz_brick` |
| `unregistered feywild:fey_gem` | 5 | `feywild:fey_altar_ashen_lord` |
| `unregistered feywild:spring_elven_quartz_block` | 5 | `feywild:spring_elven_quartz_brick` |
| `unregistered feywild:summer_elven_quartz_block` | 5 | `feywild:summer_elven_quartz_brick` |
| `unregistered feywild:winter_elven_quartz_block` | 5 | `feywild:winter_elven_quartz_brick` |
| `item:betterend:lumecorn_rod` | 4 | `betterend:gold_chandelier` |
| `item:createdieselgenerators:asphalt_block` | 4 | `createdieselgenerators:crafting/asphalt_slab` |
| `item:crittersandcompanions:pearl` | 4 | `crittersandcompanions:ender_pearl_from_pearl` |
| `unregistered feywild:autumn_elven_quartz_brick` | 4 | `feywild:autumn_elven_quartz_brick_slab` |
| `unregistered feywild:fey_dust` | 4 | `feywild:elven_quartz_block` |
| `unregistered feywild:elven_quartz_brick` | 4 | `feywild:elven_quartz_brick_slab` |
| `unregistered feywild:spring_elven_quartz_brick` | 4 | `feywild:spring_elven_quartz_brick_slab` |
| `unregistered feywild:summer_elven_quartz_brick` | 4 | `feywild:summer_elven_quartz_brick_slab` |
| `unregistered feywild:winter_elven_quartz_brick` | 4 | `feywild:winter_elven_quartz_brick_slab` |
| `fluid_tag:c:crude_oil` | 3 | `createdieselgenerators:distillation/crude_oil` |
| `unregistered feywild:autumn_tree_stripped_wood` | 3 | `feywild:autumn_tree_stripped_wood_slab` |
| `unregistered feywild:autumn_tree_wood` | 3 | `feywild:autumn_tree_wood_slab` |
| `unregistered feywild:spring_tree_stripped_wood` | 3 | `feywild:spring_tree_stripped_wood_slab` |
| `unregistered feywild:spring_tree_wood` | 3 | `feywild:spring_tree_wood_slab` |

## Orphans

27 items are asked for by a recipe and given by nothing (no recipe, no loot, no source); 4 tags used as an input have no member, and 44 slots ask for an item that is not registered. 823 registered items are named by no recipe and no loot table at all. 202 IDs appear in recipes and are not registered.

| Orphan input (outside variant namespaces) | Recipes asking |
|---|---|
| `betterend:lumecorn_rod` | 4 |
| `crittersandcompanions:pearl` | 4 |
| `createoreexcavation:raw_redstone` | 2 |
| `crittersandcompanions:sea_bunny_slime_bottle` | 2 |
| `mowziesmobs:captured_grottol` | 2 |
| `twilightforest:wrought_iron_bar` | 2 |
| `betterend:silk_moth_matrix` | 1 |
| `cosmeticarmoursmod:potion_angelic_precursor` | 1 |
| `cosmeticarmoursmod:potion_corrupted_precursor` | 1 |
| `create:furnace_minecart_contraption` | 1 |
| `create:minecart_contraption` | 1 |
| `createoreexcavation:raw_diamond` | 1 |
| `createoreexcavation:raw_emerald` | 1 |
| `crittersandcompanions:acorn` | 1 |
| `crittersandcompanions:clam` | 1 |
| `crittersandcompanions:snail_slime_bottle` | 1 |
| `minecraft:filled_map` | 1 |
| `minecraft:written_book` | 1 |
| `numismatics:cog` | 1 |
| `solonion:lunchbox` | 1 |
| `supplementaries:rope_arrow` | 1 |
| `twilightforest:keepsake_casket` | 1 |
| `twilightforest:mining_log_core` | 1 |
| `twilightforest:skull_chest` | 1 |
| `twilightforest:sorting_log_core` | 1 |

| Empty tag | Recipes | For example |
|---|---|---|
| `tag:feywild:autumn_logs` | 1 | `feywild:autumn_tree_planks` |
| `tag:feywild:spring_logs` | 1 | `feywild:spring_tree_planks` |
| `tag:feywild:summer_logs` | 1 | `feywild:summer_tree_planks` |
| `tag:feywild:winter_logs` | 1 | `feywild:winter_tree_planks` |

Unregistered IDs by namespace: feywild 189, betterend 11, minecraft 2. Most asked for: `item:feywild:fey_gem` (24), `item:feywild:fey_dust` (23), `item:feywild:empty_summoning_scroll` (17), `item:feywild:elven_quartz_block` (10), `item:feywild:autumn_tree_planks` (9), `item:feywild:spring_tree_planks` (9), `item:feywild:summer_tree_planks` (9), `item:feywild:winter_tree_planks` (9).

## Cycles

490 groups of items can be turned into one another by recipes that run (6731 items in all). Sizes: 2: 315, 3-5: 61, 1: 60, 6-20: 43, 21+: 11.

| Size | Namespaces | Members (first few) |
|---|---|---|
| 4874 | everycomp 2406, biomeswevegone 387, regions_unexplored 363, minecraft 352 | `create:andesite_alloy_block`, `createdieselgenerators:chip_wood_stairs`, `createdieselgenerators:chip_wood_slab`, `createdieselgenerators:chip_wood_block` |
| 23 | create 19, bits_n_bobs 4 | `create:small_scorchia_brick_wall`, `create:small_scorchia_brick_stairs`, `create:small_scorchia_bricks`, `create:small_scorchia_brick_slab` |
| 23 | create 19, bits_n_bobs 4 | `create:small_scoria_brick_wall`, `create:small_scoria_brick_stairs`, `create:small_scoria_bricks`, `create:small_scoria_brick_slab` |
| 23 | create 19, bits_n_bobs 4 | `create:small_asurine_brick_wall`, `create:small_asurine_brick_stairs`, `create:small_asurine_bricks`, `create:small_asurine_brick_slab` |
| 23 | create 18, bits_n_bobs 4, minecraft 1 | `create:small_calcite_brick_wall`, `create:small_calcite_brick_stairs`, `create:small_calcite_bricks`, `create:small_calcite_brick_slab` |
| 23 | create 19, bits_n_bobs 4 | `create:small_crimsite_brick_wall`, `create:small_crimsite_brick_stairs`, `create:small_crimsite_bricks`, `create:small_crimsite_brick_slab` |
| 23 | create 18, bits_n_bobs 4, minecraft 1 | `create:small_dripstone_brick_wall`, `create:small_dripstone_brick_stairs`, `create:small_dripstone_bricks`, `create:small_dripstone_brick_slab` |
| 23 | create 19, bits_n_bobs 4 | `create:small_limestone_brick_wall`, `create:small_limestone_brick_stairs`, `create:small_limestone_bricks`, `create:small_limestone_brick_slab` |
| 23 | create 19, bits_n_bobs 4 | `create:small_ochrum_brick_wall`, `create:small_ochrum_brick_stairs`, `create:small_ochrum_bricks`, `create:small_ochrum_brick_slab` |
| 23 | create 18, bits_n_bobs 4, minecraft 1 | `create:tuff_pillar`, `create:small_tuff_brick_wall`, `create:small_tuff_brick_stairs`, `create:small_tuff_bricks` |
| 23 | create 19, bits_n_bobs 4 | `create:veridium_pillar`, `create:small_veridium_brick_wall`, `create:small_veridium_brick_stairs`, `create:small_veridium_bricks` |
| 19 | stonezone 14, twilightforest 5 | `twilightforest:mazestone_mosaic`, `twilightforest:mazestone_brick`, `twilightforest:mazestone_border`, `twilightforest:decorative_mazestone` |

## Loops that give back more than they take

Through recipes with one consumed input: 5 loops return more than one unit per unit put in, and 0 return the unit whole with other outputs on the side. Chances count as expected values; loot counts as its largest roll without Fortune.

| Gain | Loop | Also gives |
|---|---|---|
| 3.643 | `createdieselgenerators:wood_chip` -> `createdieselgenerators:chip_wood_block` x0.25 (`createdieselgenerators:crafting/chip_wood_block`); `createdieselgenerators:chip_wood_block` -> `minecraft:stick` x4 (`createdieselgenerators:wire_cutting/sticks`); `minecraft:stick` -> `minecraft:ladder` x0.429 (`minecraft:ladder`); `minecraft:ladder` -> `createdieselgenerators:wood_chip` x8.5 (`createdieselgenerators:crushing/wood_chip_ladders`) | - |
| 1.964 | `createdieselgenerators:wood_chip` -> `createdieselgenerators:chip_wood_block` x0.25 (`createdieselgenerators:crafting/chip_wood_block`); `createdieselgenerators:chip_wood_block` -> `createdieselgenerators:chip_wood_slab` x2 (`createdieselgenerators:crafting/chip_wood_slab`); `createdieselgenerators:chip_wood_slab` -> `minecraft:composter` x0.143 (`minecraft:composter`); `minecraft:composter` -> `createdieselgenerators:wood_chip` x27.5 (`createdieselgenerators:crushing/wood_chip_composter`) | - |
| 1.875 | `createdieselgenerators:wood_chip` -> `createdieselgenerators:chip_wood_block` x0.25 (`createdieselgenerators:crafting/chip_wood_block`); `createdieselgenerators:chip_wood_block` -> `createdieselgenerators:wood_chip` x7.5 (`createdieselgenerators:crushing/wood_chip_planks`) | - |
| 1.75 | `createdieselgenerators:chip_wood_slab` -> `createdieselgenerators:wood_chip` x3.5 (`createdieselgenerators:crushing/wood_chip_slabs`); `createdieselgenerators:wood_chip` -> `createdieselgenerators:chip_wood_block` x0.25 (`createdieselgenerators:crafting/chip_wood_block`); `createdieselgenerators:chip_wood_block` -> `createdieselgenerators:chip_wood_slab` x2 (`createdieselgenerators:crafting/chip_wood_slab`) | - |
| 1.5 | `minecraft:stick` -> `createdieselgenerators:wood_chip` x1.5 (`createdieselgenerators:crushing/wood_chip_sticks`); `createdieselgenerators:wood_chip` -> `createdieselgenerators:chip_wood_block` x0.25 (`createdieselgenerators:crafting/chip_wood_block`); `createdieselgenerators:chip_wood_block` -> `minecraft:stick` x4 (`createdieselgenerators:wire_cutting/sticks`) | - |

### Recycling

1 pairs where a one-input recipe hands back at least everything a several-input recipe took, and more.

| Item | Made by | Taken apart by | Inputs per unit | Back per unit |
|---|---|---|---|---|
| `minecraft:stick` | `createdieselgenerators:compression_molding/stick` (createdieselgenerators:compression_molding) | `createdieselgenerators:crushing/wood_chip_sticks` (create:crushing) | 1 | 1.5 |

### The Uncrafting Table

Config: uncrafting on, shapeless recipes not included, 1 recipes and 0 mods listed. 19192 crafting recipes can be reversed, 19174 of them for items that can be made today.

991 items can be made one way and uncrafted another for more than they cost (994 recipe pairs). By the type of the cheap recipe: create:cutting 653, minecraft:stonecutting 316, framedblocks:frame 21, create:mixing 2, createdieselgenerators:compression_molding 1, createdieselgenerators:wire_cutting 1. Outside the variant namespaces: 978 items.

| Item | Made by | Uncrafted by | Inputs per unit | Back per unit |
|---|---|---|---|---|
| `betternether:nether_reed_planks` | `create:cutting/runtime_generated/compat/create/tag_runtime_generated/compat/betternether/nether_reed_to_nether_reed_planks` (create:cutting) | `betternether:nether_reed_planks` (minecraft:crafting) | 0.167 | 4 |
| `framedblocks:framed_bookshelf` | `framedblocks:framing_saw/framed_bookshelf` (framedblocks:frame) | `framedblocks:framed_bookshelf` (minecraft:crafting) | 1 | 9 |
| `framedblocks:framed_item_frame` | `framedblocks:framing_saw/framed_item_frame` (framedblocks:frame) | `framedblocks:framed_item_frame` (minecraft:crafting) | 1 | 9 |
| `framedblocks:framed_lantern` | `framedblocks:framing_saw/framed_lantern` (framedblocks:frame) | `framedblocks:framed_lantern` (minecraft:crafting) | 1 | 9 |
| `framedblocks:framed_redstone_block` | `framedblocks:framing_saw/framed_redstone_block` (framedblocks:frame) | `framedblocks:framed_redstone_block` (minecraft:crafting) | 1 | 9 |
| `framedblocks:framed_soul_lantern` | `framedblocks:framing_saw/framed_soul_lantern` (framedblocks:frame) | `framedblocks:framed_soul_lantern` (minecraft:crafting) | 1 | 9 |
| `framedblocks:framed_tank` | `framedblocks:framing_saw/framed_tank` (framedblocks:frame) | `framedblocks:framed_tank` (minecraft:crafting) | 1 | 9 |
| `biomesoplenty:dead_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/dead_planks_to_dead_fence_gate` (create:cutting) | `biomesoplenty:dead_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:empyreal_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/empyreal_planks_to_empyreal_fence_gate` (create:cutting) | `biomesoplenty:empyreal_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:fir_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/fir_planks_to_fir_fence_gate` (create:cutting) | `biomesoplenty:fir_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:hellbark_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/hellbark_planks_to_hellbark_fence_gate` (create:cutting) | `biomesoplenty:hellbark_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:jacaranda_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/jacaranda_planks_to_jacaranda_fence_gate` (create:cutting) | `biomesoplenty:jacaranda_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:magic_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/magic_planks_to_magic_fence_gate` (create:cutting) | `biomesoplenty:magic_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:mahogany_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/mahogany_planks_to_mahogany_fence_gate` (create:cutting) | `biomesoplenty:mahogany_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:maple_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/maple_planks_to_maple_fence_gate` (create:cutting) | `biomesoplenty:maple_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:palm_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/palm_planks_to_palm_fence_gate` (create:cutting) | `biomesoplenty:palm_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:pine_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/pine_planks_to_pine_fence_gate` (create:cutting) | `biomesoplenty:pine_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:redwood_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/redwood_planks_to_redwood_fence_gate` (create:cutting) | `biomesoplenty:redwood_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:umbran_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/umbran_planks_to_umbran_fence_gate` (create:cutting) | `biomesoplenty:umbran_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomesoplenty:willow_fence_gate` | `create:cutting/runtime_generated/compat/biomesoplenty/willow_planks_to_willow_fence_gate` (create:cutting) | `biomesoplenty:willow_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomeswevegone:aspen_fence_gate` | `create:cutting/runtime_generated/compat/biomeswevegone/aspen_planks_to_aspen_fence_gate` (create:cutting) | `biomeswevegone:aspen_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomeswevegone:baobab_fence_gate` | `create:cutting/runtime_generated/compat/biomeswevegone/baobab_planks_to_baobab_fence_gate` (create:cutting) | `biomeswevegone:baobab_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomeswevegone:blue_enchanted_fence_gate` | `create:cutting/runtime_generated/compat/biomeswevegone/blue_enchanted_planks_to_blue_enchanted_fence_gate` (create:cutting) | `biomeswevegone:blue_enchanted_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomeswevegone:cika_fence_gate` | `create:cutting/runtime_generated/compat/biomeswevegone/cika_planks_to_cika_fence_gate` (create:cutting) | `biomeswevegone:cika_fence_gate` (minecraft:crafting) | 1 | 6 |
| `biomeswevegone:cypress_fence_gate` | `create:cutting/runtime_generated/compat/biomeswevegone/cypress_planks_to_cypress_fence_gate` (create:cutting) | `biomeswevegone:cypress_fence_gate` (minecraft:crafting) | 1 | 6 |

1400 reversible recipes have a slot with more than one obtainable member, so crafting with one member and uncrafting returns another: a free exchange inside 103 tags or slots. Widest: `tag:minecraft:planks` (4042), `tag:minecraft:leaves` (1682), `tag:minecraft:wool_carpets` (337), `tag:minecraft:wool` (336), `tag:minecraft:logs` (335), `tag:c:chests` (215), `tag:handcrafted:chests` (215), `tag:c:chests/wooden` (213).

## Routes

Recipes that make each reachable item and can run (sources and loot aside).

| Routes | Items | Outside variant namespaces |
|---|---|---|
| 0 (sources only) | 1500 | 1500 |
| 1 | 41754 | 6992 |
| 2 | 3068 | 2471 |
| 3 | 617 | 603 |
| 4 | 284 | 260 |
| 5+ | 325 | 325 |

Most routes: `farmersdelight:tree_bark` 297, `minecraft:chest` 80, `minecraft:stick` 77, `minecraft:green_dye` 74, `minecraft:pink_dye` 54, `minecraft:red_dye` 50, `minecraft:magenta_dye` 48, `minecraft:purple_dye` 47, `minecraft:white_dye` 46, `minecraft:yellow_dye` 42.

Chain depth (recipe steps on the shortest chain from the sources):

| Depth | Items and fluids |
|---|---|
| 0 | 2899 |
| 1 | 20220 |
| 2 | 13787 |
| 3 | 7645 |
| 4 | 1959 |
| 5 | 774 |
| 6 | 65 |
| 7 | 81 |
| 8 | 85 |
| 9 | 19 |
| 10 | 15 |
| 11 | 6 |
| 12 | 11 |
| 13 | 8 |
| 14 | 1 |

Deepest: `dramaticdoors:tall_create_train_door` 14, `create:controls` 13, `create:track_observer` 13, `create:track_signal` 13, `create:track_station` 13, `create:train_door` 13, `create:train_trapdoor` 13, `faetouched:electrum_block` 13, `faetouched:electrum_nugget` 13, `create:blaze_cake` 12.

## Machines and recipe types

| Recipe type | Recipes | Can run | Machine | With | Also runs in | Read by fallback |
|---|---|---|---|---|---|---|
| `minecraft:crafting` | 22325 | 22154 | `minecraft:crafting_table` | - | `create:mechanical_crafter` | 94 |
| `minecraft:stonecutting` | 4476 | 4474 | `minecraft:stonecutter` | - | - | - |
| `create:cutting` | 1253 | 1247 | `create:mechanical_saw` | - | - | - |
| `farmersdelight:cutting` | 856 | 856 | `farmersdelight:cutting_board` | - | - | 856 |
| `minecraft:smithing` | 463 | 461 | `minecraft:smithing_table` | - | - | 269 |
| `minecraft:smelting` | 219 | 207 | `minecraft:furnace` | - | - | - |
| `framedblocks:frame` | 204 | 204 | `framedblocks:framing_saw` | - | - | 204 |
| `create:milling` | 197 | 196 | `create:millstone` | - | - | - |
| `create:deploying` | 168 | 168 | `create:deployer` | - | - | - |
| `create:crushing` | 91 | 90 | `create:crushing_wheel` | - | - | - |
| `create:mixing` | 90 | 88 | `create:mechanical_mixer` | `create:basin` | - | - |
| `minecraft:blasting` | 89 | 88 | `minecraft:blast_furnace` | - | - | - |
| `create:item_application` | 57 | 57 | - | - | - | - |
| `betterend:infusion` | 48 | 48 | `betterend:infusion_pedestal` | - | - | 48 |
| `create:splashing` | 38 | 38 | `create:encased_fan` | - | - | - |
| `twilightforest:drying` | 35 | 35 | - | - | - | 35 |
| `minecraft:campfire_cooking` | 32 | 32 | `minecraft:campfire` | - | - | - |
| `feywild:fey_altar` | 31 | 31 | - | - | - | 31 |
| `create:pressing` | 30 | 30 | `create:mechanical_press` | - | - | - |
| `minecraft:smoking` | 28 | 28 | `minecraft:smoker` | - | - | - |
| `farmersdelight:cooking` | 28 | 28 | `farmersdelight:cooking_pot` | - | - | 28 |
| `create:haunting` | 22 | 22 | `create:encased_fan` | - | - | - |
| `bclib:smithing` | 21 | 21 | - | - | - | 21 |
| `create_mechanical_extruder:extruding` | 20 | 20 | `create_mechanical_extruder:mechanical_extruder` | - | - | 20 |
| `modestmagic:infusing` | 20 | 20 | - | - | - | 20 |
| `create:filling` | 15 | 12 | `create:spout` | - | - | - |
| `create:mechanical_crafting` | 13 | 13 | `create:mechanical_crafter` | - | - | - |
| `bclib:alloying` | 8 | 8 | `betterend:end_stone_smelter` | - | - | 8 |
| `create:compacting` | 8 | 8 | `create:mechanical_press` | `create:basin` | - | - |
| `createdieselgenerators:compression_molding` | 7 | 7 | `create:mechanical_press` | - | - | - |
| `createdieselgenerators:basin_fermenting` | 6 | 4 | `create:basin` | - | - | - |
| `modestmagic:summoning` | 5 | 5 | - | - | - | 5 |
| `create:sequenced_assembly` | 4 | 4 | - | - | - | - |
| `createdieselgenerators:bulk_fermenting` | 4 | 4 | `createdieselgenerators:bulk_fermenter` | - | - | - |
| `createdieselgenerators:hammering` | 4 | 4 | `createdieselgenerators:hammer` | - | - | - |
| `create:emptying` | 3 | 3 | `create:item_drain` | - | - | - |
| `twilightforest:uncrafting` | 3 | 1 | - | - | - | 3 |
| `createdieselgenerators:distillation` | 2 | 0 | `createdieselgenerators:distillation_controller` | - | - | - |
| `createdieselgenerators:wire_cutting` | 2 | 2 | `createdieselgenerators:wire_cutters` | - | - | - |
| `modestmagic:enchanting` | 2 | 2 | - | - | - | 2 |
| `create:sandpaper_polishing` | 1 | 1 | `create:sand_paper` | - | - | - |
| `createdieselgenerators:casting` | 1 | 1 | - | - | - | - |

By machine:

| Machine | Recipe types |
|---|---|
| `create:basin` | `create:mixing`, `create:compacting`, `createdieselgenerators:basin_fermenting` |
| `create:mechanical_press` | `create:pressing`, `create:compacting`, `createdieselgenerators:compression_molding` |
| `create:mechanical_crafter` | `minecraft:crafting`, `create:mechanical_crafting` |
| `create:encased_fan` | `create:splashing`, `create:haunting` |
| `minecraft:crafting_table` | `minecraft:crafting` |
| `minecraft:stonecutter` | `minecraft:stonecutting` |
| `create:mechanical_saw` | `create:cutting` |
| `farmersdelight:cutting_board` | `farmersdelight:cutting` |
| `minecraft:smithing_table` | `minecraft:smithing` |
| `minecraft:furnace` | `minecraft:smelting` |
| `framedblocks:framing_saw` | `framedblocks:frame` |
| `create:millstone` | `create:milling` |
| `create:deployer` | `create:deploying` |
| `create:crushing_wheel` | `create:crushing` |
| `create:mechanical_mixer` | `create:mixing` |
| `minecraft:blast_furnace` | `minecraft:blasting` |
| `betterend:infusion_pedestal` | `betterend:infusion` |
| `minecraft:campfire` | `minecraft:campfire_cooking` |
| `minecraft:smoker` | `minecraft:smoking` |
| `farmersdelight:cooking_pot` | `farmersdelight:cooking` |
| `create_mechanical_extruder:mechanical_extruder` | `create_mechanical_extruder:extruding` |
| `create:spout` | `create:filling` |
| `betterend:end_stone_smelter` | `bclib:alloying` |
| `createdieselgenerators:bulk_fermenter` | `createdieselgenerators:bulk_fermenting` |
| `createdieselgenerators:hammer` | `createdieselgenerators:hammering` |
| `create:item_drain` | `create:emptying` |
| `createdieselgenerators:distillation_controller` | `createdieselgenerators:distillation` |
| `createdieselgenerators:wire_cutters` | `createdieselgenerators:wire_cutting` |
| `create:sand_paper` | `create:sandpaper_polishing` |


## Choice pairs (`pairs`)

Goals checked for every pair: the pair's own, and 63 `faetouched:` items that can be reached today.

| Pair | Verdict | Side A items | Side B items | Lost when B is locked | Lost when A is locked | Goals lost |
|---|---|---|---|---|---|---|
| C1 The Merchant's first crate | not checkable | (placeholder) | (placeholder) | - | - | none |
| C2 Preserved goods for the road | holds | `twilightforest:venison_jerky` depth 0, 0 uses | `betterend:sweet_berry_jelly` depth 1, 0 uses | 0 | 0 | none |
| C3 The Rootwarden or the Huntsman | holds | `twilightforest:steeleaf_ingot` depth 0, 30 uses | `twilightforest:knightmetal_ingot` depth 0, 32 uses | 7 | 2 | none |
| C4 The Glasswright or the Countess | holds | `betterend:amber_gem` depth 0, 9 uses | `betternether:nether_ruby` depth 0, 11 uses | 4 | 7 | none |
| C5 What a noble teaches | holds | `betterend:infusion_pedestal` depth 1, 0 uses | `twilightforest:uncrafting_table` depth 0, 0 uses | 0 | 7 | none |
| C6 Cloth for the court | holds | `betterend:silk_fiber` depth 0, 1 uses | `twilightforest:tanned_leather` depth 0, 6 uses | 6 | 0 | none |
| C7 The Dowager's licence | holds | `betternether:agave_medicine` depth 2, 0 uses | `betternether:herbal_medicine` depth 2, 0 uses | 0 | 0 | none |
| C8 The season of the campaign | holds | `twilightforest:arctic_fur` depth 0, 5 uses; `twilightforest:ice_bomb` depth 0, 0 uses | `twilightforest:fiery_ingot` depth 1, 27 uses; `twilightforest:fiery_block` depth 2, 1 uses | 0 | 1 | none |
| C9 The expedition to the Veil's edge | fails | `betterend:thallasium_ingot` depth 0, 20 uses | `betterend:terminite_ingot` depth 0, 21 uses | 43 | 41 | `faetouched:starfall_iron_ingot`, `faetouched:sidhe_silver_ingot` |
| C10 The Queen or the King | not checkable | (placeholder) | (placeholder) | - | - | none |

- **C3, Knightmetal locked** loses 7: `twilightforest:block_and_chain`, `twilightforest:knightmetal_block`, `twilightforest:knightmetal_boots`, `twilightforest:knightmetal_helmet`, `twilightforest:knightmetal_leggings`, `twilightforest:knightmetal_ring`, `twilightforest:knightmetal_shield`
- **C3, Steeleaf locked** loses 2: `twilightforest:steeleaf_block`, `twilightforest:steeleaf_hoe`
- **C4, Ruby locked** loses 4: `betternether:flaming_ruby_axe`, `betternether:flaming_ruby_shovel`, `betternether:nether_ruby_axe`, `betternether:nether_ruby_shovel`
- **C4, Amber locked** loses 7: `betterend:amber_block`, `betterend:crystalite_boots`, `betterend:crystalite_chestplate`, `betterend:crystalite_helmet`, `betterend:crystalite_leggings`, `betterend:elytra_crystalite`, `betterend:respawn_obelisk`
- **C5, The infusion ritual locked** loses 7: `betterend:crystalite_boots`, `betterend:crystalite_chestplate`, `betterend:crystalite_helmet`, `betterend:crystalite_leggings`, `betterend:elytra_crystalite`, `betterend:enchanted_membrane`, `betterend:enchanted_petal`
- **C5**: `betterend:infusion_pedestal` is the machine for `betterend:infusion`
- **C6, Leather locked** loses 6: `twilightforest:travellers_belt`, `twilightforest:travellers_boots`, `twilightforest:travellers_gloves`, `twilightforest:travellers_goggles`, `twilightforest:travellers_vest`, `twilightforest:travellers_wings`
- **C8, Winter locked** loses 1: `twilightforest:arctic_fur_block`
- **C9, Terminite locked** loses 43: `betterend:aeternium_anvil`, `betterend:aeternium_sword`, `betterend:aeternium_sword_handle`, `betterend:terminite_anvil`, `betterend:terminite_axe`, `betterend:terminite_axe_head`, `betterend:terminite_bars`, `betterend:terminite_block`, `betterend:terminite_bulb_lantern`, `betterend:terminite_bulb_lantern_black`, `betterend:terminite_bulb_lantern_blue`, `betterend:terminite_bulb_lantern_brown`, ...
- **C9, Thallasium locked** loses 41: `betterend:end_stone_smelter`, `betterend:thallasium_anvil`, `betterend:thallasium_axe_head`, `betterend:thallasium_bars`, `betterend:thallasium_block`, `betterend:thallasium_boots`, `betterend:thallasium_bulb_lantern`, `betterend:thallasium_bulb_lantern_black`, `betterend:thallasium_bulb_lantern_blue`, `betterend:thallasium_bulb_lantern_brown`, `betterend:thallasium_bulb_lantern_cyan`, `betterend:thallasium_bulb_lantern_gray`, ...
